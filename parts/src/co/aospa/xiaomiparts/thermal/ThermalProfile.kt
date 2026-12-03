/*
 * SPDX-FileCopyrightText: 2020 The LineageOS Project
 * SPDX-FileCopyrightText: 2025 Paranoid Android
 * SPDX-License-Identifier: Apache-2.0
 */

package co.aospa.xiaomiparts.thermal

import androidx.annotation.StringRes
import co.aospa.xiaomiparts.R

/**
 * A thermal profile an app can run under.
 *
 * Profiles are stored by [name], so renaming an entry drops saved choices for it; reordering or
 * adding entries is safe. Declaration order is the order shown in the UI.
 *
 * @property config value written to the thermal sconfig node to select the profile.
 */
enum class ThermalProfile(val config: String, @StringRes val label: Int) {
    BENCHMARK("10", R.string.thermal_benchmark), // thermal-nolimits.conf
    BROWSER("11", R.string.thermal_browser), // thermal-class0.conf
    CAMERA("12", R.string.thermal_camera), // thermal-camera.conf
    DIALER("8", R.string.thermal_dialer), // thermal-phone.conf
    GAMING("13", R.string.thermal_gaming), // thermal-tgame.conf
    NAVIGATION("19", R.string.thermal_navigation), // thermal-navigation.conf
    VIDEOCALL("4", R.string.thermal_streaming), // thermal-videochat.conf
    VIDEO("21", R.string.thermal_video), // thermal-video.conf
    DEFAULT("0", R.string.thermal_default), // thermal-normal.conf
}
