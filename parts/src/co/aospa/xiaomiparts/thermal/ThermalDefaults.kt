/*
 * SPDX-FileCopyrightText: 2020 The LineageOS Project
 * SPDX-FileCopyrightText: 2025 Paranoid Android
 * SPDX-License-Identifier: Apache-2.0
 */

package co.aospa.xiaomiparts.thermal

import android.content.Context
import android.content.Intent
import android.content.pm.ApplicationInfo
import android.content.pm.PackageManager
import android.os.UserHandle
import android.provider.MediaStore
import android.telecom.TelecomManager
import com.android.settingslib.applications.AppUtils.isBrowserApp

/**
 * Works out the profile an app gets when the user hasn't picked one, from its app category, the
 * default dialer, whether it handles web or camera intents, or known package lists.
 */
class ThermalDefaults(private val context: Context) {

    private val packageManager = context.packageManager
    private val telecomManager = context.getSystemService(TelecomManager::class.java)

    /** Default profile for [packageName]. Queries PackageManager on every call. */
    fun profileFor(packageName: String): ThermalProfile {
        val appInfo =
            runCatching { packageManager.getApplicationInfo(packageName, 0) }.getOrNull()
                ?: return ThermalProfile.DEFAULT

        when (appInfo.category) {
            ApplicationInfo.CATEGORY_GAME -> return ThermalProfile.GAMING
            ApplicationInfo.CATEGORY_VIDEO -> return ThermalProfile.VIDEO
            ApplicationInfo.CATEGORY_MAPS -> return ThermalProfile.NAVIGATION
        }

        return when {
            packageName in NAVIGATION_PACKAGES -> ThermalProfile.NAVIGATION
            packageName in VIDEO_CALL_PACKAGES -> ThermalProfile.VIDEOCALL
            packageName in BENCHMARKING_APPS -> ThermalProfile.BENCHMARK
            telecomManager?.defaultDialerPackage == packageName -> ThermalProfile.DIALER
            isBrowserApp(context, packageName, UserHandle.myUserId()) -> ThermalProfile.BROWSER
            isCameraApp(packageName) -> ThermalProfile.CAMERA
            else -> ThermalProfile.DEFAULT
        }
    }

    private fun isCameraApp(packageName: String): Boolean {
        val cameraIntent =
            Intent(MediaStore.INTENT_ACTION_STILL_IMAGE_CAMERA).setPackage(packageName)
        return packageManager
            .queryIntentActivitiesAsUser(
                cameraIntent,
                PackageManager.MATCH_ALL,
                UserHandle.myUserId(),
            )
            .any { it.activityInfo != null }
    }

    companion object {
        private val NAVIGATION_PACKAGES =
            setOf(
                "com.google.android.apps.maps",
                "com.google.android.apps.mapslite",
                "com.waze",
            )
        private val VIDEO_CALL_PACKAGES =
            setOf(
                "com.google.android.apps.tachyon",
                "us.zoom.videomeetings",
                "com.microsoft.teams",
                "com.skype.raider",
            )
        private val BENCHMARKING_APPS =
            setOf(
                "com.primatelabs.geekbench5",
                "com.primatelabs.geekbench6",
                "com.antutu.ABenchMark",
                "com.futuremark.dmandroid.application",
                "com.futuremark.pcmark.android.benchmark",
                "com.glbenchmark.glbenchmark27",
                "com.texts.throttlebench",
                "skynet.cputhrottlingtest",
            )
    }
}
