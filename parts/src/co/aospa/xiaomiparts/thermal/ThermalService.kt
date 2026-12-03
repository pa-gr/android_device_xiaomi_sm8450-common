/*
 * SPDX-FileCopyrightText: 2020 The LineageOS Project
 * SPDX-FileCopyrightText: 2025 Paranoid Android
 * SPDX-License-Identifier: Apache-2.0
 */

package co.aospa.xiaomiparts.thermal

import android.app.ActivityTaskManager
import android.app.Service
import android.app.TaskStackListener
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.IBinder
import android.os.UserHandle
import co.aospa.xiaomiparts.utils.dlog
import co.aospa.xiaomiparts.utils.writeLine

/**
 * Monitors the top (foreground) app and writes its thermal profile to the sconfig node. While the
 * screen is off, and once the service stops, the off config is written instead.
 */
class ThermalService : Service() {

    private lateinit var repository: ThermalSettingsRepository

    private var currentApp = ""
        set(value) {
            if (field == value) return
            field = value
            dlog(TAG, "Top app changed: $value")
            applyProfile()
        }

    private var screenOn = true
        set(value) {
            if (field == value) return
            field = value
            dlog(TAG, "Screen state changed: $value")
            applyProfile()
        }

    private val taskListener =
        object : TaskStackListener() {
            override fun onTaskStackChanged() {
                runCatching {
                    val focusedTask = ActivityTaskManager.getService().focusedRootTaskInfo
                    focusedTask?.topActivity?.let { currentApp = it.packageName }
                }
            }
        }

    private val intentReceiver =
        object : BroadcastReceiver() {
            override fun onReceive(context: Context, intent: Intent) {
                when (intent.action) {
                    Intent.ACTION_SCREEN_OFF -> screenOn = false
                    Intent.ACTION_SCREEN_ON -> screenOn = true
                }
            }
        }

    override fun onCreate() {
        dlog(TAG, "Creating service")
        super.onCreate()
        repository = ThermalSettingsRepository.getInstance(this)
        // Registered once per instance: onStartCommand runs again on every startService() call.
        runCatching { ActivityTaskManager.getService().registerTaskStackListener(taskListener) }
        registerReceiver(
            intentReceiver,
            IntentFilter().apply {
                addAction(Intent.ACTION_SCREEN_OFF)
                addAction(Intent.ACTION_SCREEN_ON)
            },
        )
    }

    override fun onDestroy() {
        dlog(TAG, "Destroying service")
        unregisterReceiver(intentReceiver)
        runCatching { ActivityTaskManager.getService().unregisterTaskStackListener(taskListener) }
        writeConfig(CONFIG_OFF)
        super.onDestroy()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        dlog(TAG, "Starting service")
        return START_STICKY
    }

    override fun onBind(intent: Intent?): IBinder? = null

    private fun applyProfile() {
        if (!screenOn) {
            writeConfig(CONFIG_OFF)
            return
        }
        if (currentApp.isEmpty()) {
            dlog(TAG, "applyProfile: no top app yet")
            return
        }
        val profile = repository.profileFor(currentApp)
        dlog(TAG, "applyProfile: $currentApp -> $profile")
        writeConfig(profile.config)
    }

    private fun writeConfig(config: String) {
        writeLine(THERMAL_SCONFIG, config)
    }

    companion object {
        private const val TAG = "ThermalService"
        private const val THERMAL_SCONFIG = "/sys/class/thermal/thermal_message/sconfig"
        private const val CONFIG_OFF = "20" // thermal-mgame.conf

        fun startService(context: Context) {
            context.startServiceAsUser(
                Intent(context, ThermalService::class.java),
                UserHandle.CURRENT,
            )
        }

        fun stopService(context: Context) {
            context.stopService(Intent(context, ThermalService::class.java))
        }
    }
}
