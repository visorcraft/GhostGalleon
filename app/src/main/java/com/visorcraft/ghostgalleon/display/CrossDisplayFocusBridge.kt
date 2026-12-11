package com.visorcraft.ghostgalleon.display

import android.content.Context
import android.net.Uri
import android.util.Log
import java.util.concurrent.Executors

/**
 * Optional, best-effort IPC bridge to Sugar 1 Toolbox's scoped display-focus
 * provider (`content://com.visorcraft.sugar1toolbox.displayfocus`).
 *
 * Dispatches off the main thread so a slow or absent helper never stalls UI
 * input. No-ops quietly on devices without Sugar 1 Toolbox installed.
 */
object CrossDisplayFocusBridge {
    private const val TAG = "GGFocusBridge"
    private val AUTHORITY_URI: Uri =
        Uri.parse("content://com.visorcraft.sugar1toolbox.displayfocus")
    private const val METHOD_FOCUS_DISPLAY = "focus_display"

    private val executor = Executors.newSingleThreadExecutor { r ->
        Thread(r, "gg-cross-display-focus").apply { isDaemon = true }
    }

    fun requestFocusOnDisplay(context: Context, targetDisplayId: Int) {
        val appContext = context.applicationContext
        executor.execute {
            runCatching {
                appContext.contentResolver.call(
                    AUTHORITY_URI,
                    METHOD_FOCUS_DISPLAY,
                    targetDisplayId.toString(),
                    null,
                )
            }.onFailure { err ->
                Log.d(TAG, "cross-display focus bridge unavailable: ${err.message}")
            }
        }
    }
}
