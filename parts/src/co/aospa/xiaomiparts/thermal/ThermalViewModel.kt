/*
 * SPDX-FileCopyrightText: 2020 The LineageOS Project
 * SPDX-FileCopyrightText: 2025 Paranoid Android
 * SPDX-License-Identifier: Apache-2.0
 */

package co.aospa.xiaomiparts.thermal

import android.app.Application
import android.content.pm.LauncherActivityInfo
import android.content.pm.LauncherApps
import android.graphics.drawable.Drawable
import android.os.Handler
import android.os.Looper
import android.os.Process
import android.os.UserHandle
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import co.aospa.xiaomiparts.utils.dlog
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** Holds the launcher app list and per-app thermal profiles for [ThermalSettingsPage]. */
class ThermalViewModel(application: Application) : AndroidViewModel(application) {

    /** One row of the page: an app and the profile it currently runs under. */
    data class AppEntry(
        val packageName: String,
        val label: String,
        val icon: Drawable,
        val profile: ThermalProfile,
    )

    /** A loaded launcher app. Its default profile is resolved off the main thread at load time. */
    private data class LauncherApp(
        val packageName: String,
        val label: String,
        val icon: Drawable,
        val defaultProfile: ThermalProfile,
    )

    private val repository = ThermalSettingsRepository.getInstance(application)
    private val launcherApps = application.getSystemService(LauncherApps::class.java)!!
    private val user = Process.myUserHandle()

    val enabled: StateFlow<Boolean> = repository.enabled

    private val loadedApps = MutableStateFlow<List<LauncherApp>?>(null)

    /** Launcher apps sorted by label with their effective profile, or null while loading. */
    val apps: StateFlow<List<AppEntry>?> =
        combine(loadedApps, repository.profiles) { list, profiles ->
                list?.map {
                    AppEntry(
                        packageName = it.packageName,
                        label = it.label,
                        icon = it.icon,
                        profile = profiles[it.packageName] ?: it.defaultProfile,
                    )
                }
            }
            .stateIn(viewModelScope, SharingStarted.Eagerly, null)

    private val launcherAppsCallback =
        object : LauncherApps.Callback() {
            override fun onPackageRemoved(packageName: String, user: UserHandle) {
                if (user != this@ThermalViewModel.user) return
                dlog(TAG, "onPackageRemoved: $packageName")
                loadedApps.update { list -> list?.filterNot { it.packageName == packageName } }
            }

            override fun onPackageAdded(packageName: String, user: UserHandle) {
                if (user != this@ThermalViewModel.user) return
                viewModelScope.launch {
                    val app =
                        withContext(Dispatchers.Default) {
                            launcherApps.getActivityList(packageName, user).firstOrNull()
                                ?.toLauncherApp()
                        } ?: return@launch
                    dlog(TAG, "onPackageAdded: $packageName")
                    loadedApps.update { list ->
                        list?.filterNot { it.packageName == packageName }
                            ?.plus(app)
                            ?.sortedWith(LABEL_COMPARATOR)
                    }
                }
            }

            override fun onPackageChanged(packageName: String, user: UserHandle) {}

            override fun onPackagesAvailable(
                packageNames: Array<String>,
                user: UserHandle,
                replacing: Boolean
            ) {}

            override fun onPackagesUnavailable(
                packageNames: Array<String>,
                user: UserHandle,
                replacing: Boolean
            ) {}
        }

    init {
        viewModelScope.launch {
            val list =
                withContext(Dispatchers.Default) {
                    launcherApps
                        .getActivityList(null, user)
                        .distinctBy { it.componentName.packageName }
                        .map { it.toLauncherApp() }
                        .sortedWith(LABEL_COMPARATOR)
                }
            dlog(TAG, "loaded ${list.size} apps")
            loadedApps.value = list
            launcherApps.registerCallback(launcherAppsCallback, Handler(Looper.getMainLooper()))
        }
    }

    override fun onCleared() {
        launcherApps.unregisterCallback(launcherAppsCallback)
    }

    fun setEnabled(enabled: Boolean) {
        if (repository.enabled.value == enabled) return
        repository.setEnabled(enabled)
        val context = getApplication<Application>()
        if (enabled) {
            ThermalService.startService(context)
        } else {
            ThermalService.stopService(context)
        }
    }

    fun setProfile(packageName: String, profile: ThermalProfile) {
        repository.setProfile(packageName, profile)
    }

    fun resetProfiles() {
        repository.resetProfiles()
        // Defaults are resolved at load time; resolve them again so the rows reflect the current
        // state (e.g. a different default dialer), as reopening the page would.
        viewModelScope.launch { refreshDefaults() }
    }

    private suspend fun refreshDefaults() {
        val current = loadedApps.value ?: return
        val defaults =
            withContext(Dispatchers.Default) {
                current.associate { it.packageName to repository.defaultProfileFor(it.packageName) }
            }
        loadedApps.update { list ->
            list?.map { app ->
                defaults[app.packageName]?.let { app.copy(defaultProfile = it) } ?: app
            }
        }
    }

    private fun LauncherActivityInfo.toLauncherApp() =
        LauncherApp(
            packageName = componentName.packageName,
            label = label.toString(),
            icon = getIcon(0),
            defaultProfile = repository.defaultProfileFor(componentName.packageName),
        )

    companion object {
        private const val TAG = "ThermalViewModel"
        private val LABEL_COMPARATOR =
            compareBy<LauncherApp, String>(String.CASE_INSENSITIVE_ORDER) { it.label }
    }
}
