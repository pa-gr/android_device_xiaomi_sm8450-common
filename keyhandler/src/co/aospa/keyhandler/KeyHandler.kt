/*
 * SPDX-FileCopyrightText: Paranoid Android
 * SPDX-License-Identifier: Apache-2.0
 */

package co.aospa.keyhandler

import android.content.Context
import android.view.KeyEvent
import android.util.Log

import com.android.internal.os.DeviceKeyHandler

class KeyHandler(
    private val context: Context
) : DeviceKeyHandler {

    private val hasSideFps = context.resources.getBoolean(
            com.android.internal.R.bool.config_is_powerbutton_fps)
    private val fpDoubleTapHandler = if (hasSideFps) FpDoubleTapHandler(context) else null

    override fun handleKeyEvent(event: KeyEvent): KeyEvent? {
        return when {
            isFpDoubleTap(event) -> {
                fpDoubleTapHandler?.handleEvent(event)
                dlog("handled fp double tap event: $event")
                null
            }
            else -> event
        }
    }

    private fun isFpDoubleTap(event: KeyEvent) =
        FP_DOUBLE_TAP_SCANCODES[event.device?.name] == event.scanCode

    companion object {
        private const val TAG = "XiaomiKeyHandler"
        private val FP_DOUBLE_TAP_SCANCODES = mapOf(
            "uinput-fpc" to 106,
            "uinput-goodix" to 306,
        )

        fun dlog(msg: String) {
            if (Log.isLoggable(TAG, Log.DEBUG)) {
                Log.d(TAG, msg)
            }
        }
    }

}
