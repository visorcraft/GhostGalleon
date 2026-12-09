package com.visorcraft.ghostgalleon.display

import android.os.IBinder
import java.util.concurrent.TimeUnit

/**
 * Lock one display to a rotation. On this GSI a secondary panel ignores
 * [android.content.pm.ActivityInfo.SCREEN_ORIENTATION_REVERSE_LANDSCAPE]
 * and only moves when its user rotation is locked. The lock is the same
 * command `wm user-rotation -d <id> lock <rotation>` runs.
 */
internal object DisplayUserRotation {

    fun lock(displayId: Int, rotation: Int): String {
        if (rotation !in 0..3) return "bad-rotation"
        val binder = runCatching { freeze(displayId, rotation) }.getOrElse { err ->
            "binder ${err.javaClass.simpleName}: ${err.message}"
        }
        if (binder == "ok") return binder
        val wm = runCatching { execWm(displayId, rotation) }.getOrElse { err ->
            "wm ${err.javaClass.simpleName}: ${err.message}"
        }
        val published = runCatching { publish(rotation) }.getOrElse { err ->
            "file ${err.javaClass.simpleName}: ${err.message}"
        }
        return "$binder; $wm; $published"
    }

    /** Shell helper reads this. The app cannot lock the panel itself on this GSI. */
    private fun publish(rotation: Int): String {
        val file = java.io.File("/data/local/tmp/gg-panel-rotation")
        file.writeText("$rotation\n")
        return "file-ok"
    }

    private fun freeze(displayId: Int, rotation: Int): String {
        val sm = Class.forName("android.os.ServiceManager")
        val binder = sm.getMethod("getService", String::class.java)
            .invoke(null, "window") as? IBinder
            ?: return "no-window"
        val stub = Class.forName("android.view.IWindowManager\$Stub")
        val wm = stub.getMethod("asInterface", IBinder::class.java).invoke(null, binder)
            ?: return "no-wm"
        val methods = wm.javaClass.methods.filter { it.name == "freezeDisplayRotation" }
        if (methods.isEmpty()) {
            return "no-method " + wm.javaClass.methods
                .map { it.name }
                .filter { it.contains("otation", ignoreCase = true) }
                .take(8)
                .joinToString(",")
        }
        for (method in methods) {
            val params = method.parameterTypes
            val intType = Int::class.javaPrimitiveType
            if (params.size == 2 && params[0] == intType && params[1] == intType) {
                method.invoke(wm, displayId, rotation)
                return "ok"
            }
            if (params.size == 3 && params[0] == intType && params[1] == intType &&
                params[2] == String::class.java
            ) {
                method.invoke(wm, displayId, rotation, "GhostGalleon")
                return "ok"
            }
        }
        return "no-method"
    }

    private fun execWm(displayId: Int, rotation: Int): String {
        val process = ProcessBuilder(
            "/system/bin/wm",
            "user-rotation",
            "-d",
            displayId.toString(),
            "lock",
            rotation.toString(),
        ).redirectErrorStream(true).start()
        val finished = process.waitFor(2, TimeUnit.SECONDS)
        if (!finished) {
            process.destroy()
            return "wm-timeout"
        }
        val out = process.inputStream.bufferedReader().use { it.readText() }.trim()
        return "wm-exit=${process.exitValue()} $out".trim()
    }
}
