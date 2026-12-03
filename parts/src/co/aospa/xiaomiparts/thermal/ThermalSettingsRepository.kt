/*
 * SPDX-FileCopyrightText: 2025 Paranoid Android
 * SPDX-License-Identifier: Apache-2.0
 */

package co.aospa.xiaomiparts.thermal

import android.content.Context
import androidx.preference.PreferenceManager
import co.aospa.xiaomiparts.utils.dlog
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

/**
 * Thermal profile settings: whether per-app profiles are on, and which profile each app uses.
 *
 * Stored in the default SharedPreferences (device-protected storage, so readable before unlock):
 * - `thermal_enabled`: boolean
 * - `thermal_profile.<package>`: [ThermalProfile.name], only for apps the user changed
 *
 * Everything is mirrored in memory, so reads are synchronous and safe from any thread; the
 * [ThermalService] uses [profileFor] on every app switch.
 */
class ThermalSettingsRepository private constructor(context: Context) {

    private val prefs = PreferenceManager.getDefaultSharedPreferences(context)
    private val defaults = ThermalDefaults(context)

    private val _enabled = MutableStateFlow(prefs.getBoolean(KEY_ENABLED, false))
    val enabled: StateFlow<Boolean> = _enabled.asStateFlow()

    private val _profiles = MutableStateFlow(readProfiles())
    /** Profiles the user picked, by package. Apps not in the map use [defaultProfileFor]. */
    val profiles: StateFlow<Map<String, ThermalProfile>> = _profiles.asStateFlow()

    fun setEnabled(enabled: Boolean) {
        if (_enabled.value == enabled) return
        dlog(TAG, "setEnabled: $enabled")
        prefs.edit().putBoolean(KEY_ENABLED, enabled).apply()
        _enabled.value = enabled
    }

    /** The profile [packageName] runs under: the user's pick, else its default. */
    fun profileFor(packageName: String): ThermalProfile =
        _profiles.value[packageName] ?: defaultProfileFor(packageName)

    /** The profile [packageName] gets without a user pick. Queries PackageManager. */
    fun defaultProfileFor(packageName: String): ThermalProfile = defaults.profileFor(packageName)

    fun setProfile(packageName: String, profile: ThermalProfile) {
        dlog(TAG, "setProfile: $packageName -> $profile")
        prefs.edit().putString(PROFILE_PREFIX + packageName, profile.name).apply()
        _profiles.update { it + (packageName to profile) }
    }

    /** Drops every user pick, so all apps go back to their default profile. */
    fun resetProfiles() {
        dlog(TAG, "resetProfiles")
        val editor = prefs.edit()
        prefs.all.keys.filter { it.startsWith(PROFILE_PREFIX) }.forEach { editor.remove(it) }
        editor.apply()
        _profiles.value = emptyMap()
    }

    private fun readProfiles(): Map<String, ThermalProfile> =
        prefs.all
            .mapNotNull { (key, value) ->
                if (!key.startsWith(PROFILE_PREFIX)) return@mapNotNull null
                val profile =
                    ThermalProfile.values().find { it.name == value } ?: return@mapNotNull null
                key.removePrefix(PROFILE_PREFIX) to profile
            }
            .toMap()

    companion object {
        private const val TAG = "ThermalSettingsRepository"
        private const val KEY_ENABLED = "thermal_enabled"
        private const val PROFILE_PREFIX = "thermal_profile."

        @Volatile private var instance: ThermalSettingsRepository? = null

        fun getInstance(context: Context): ThermalSettingsRepository =
            instance
                ?: synchronized(this) {
                    instance
                        ?: ThermalSettingsRepository(context.applicationContext).also {
                            instance = it
                        }
                }
    }
}
