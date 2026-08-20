package app.stow.apply

import android.content.pm.PackageManager
import android.util.Log
import rikka.shizuku.Shizuku
import java.util.concurrent.TimeUnit

/** Privileged `input draganddrop` via Shizuku. dispatchGesture does not pick up Pixel workspace icons. */
object ShellInput {
    private const val TAG = "StowApply"
    private const val TIMEOUT_MS = 8_000L

    fun dragAndDrop(
        x1: Float,
        y1: Float,
        x2: Float,
        y2: Float,
        durationMs: Long,
    ): Boolean {
        if (!ready()) return false
        val duration = durationMs.coerceAtLeast(400L).toString()
        val cmd = arrayOf(
            "input",
            "touchscreen",
            "draganddrop",
            x1.toInt().toString(),
            y1.toInt().toString(),
            x2.toInt().toString(),
            y2.toInt().toString(),
            duration,
        )
        return run(cmd)
    }

    private fun ready(): Boolean {
        return try {
            Shizuku.pingBinder() &&
                Shizuku.checkSelfPermission() == PackageManager.PERMISSION_GRANTED
        } catch (_: Throwable) {
            false
        }
    }

    private fun run(cmd: Array<String>): Boolean {
        var process: Process? = null
        return try {
            val method = Shizuku::class.java.getDeclaredMethod(
                "newProcess",
                Array<String>::class.java,
                Array<String>::class.java,
                String::class.java,
            )
            method.isAccessible = true
            val proc = method.invoke(null, cmd, null, null) as Process
            process = proc
            val finished = proc.waitFor(TIMEOUT_MS, TimeUnit.MILLISECONDS)
            if (!finished) {
                proc.destroy()
                Log.i(TAG, "shellDrag: timeout ${cmd.joinToString(" ")}")
                return false
            }
            val ok = proc.exitValue() == 0
            Log.i(TAG, "shellDrag: ${cmd.joinToString(" ")} -> $ok")
            ok
        } catch (t: Throwable) {
            Log.i(TAG, "shellDrag: failed ${t.message}")
            false
        } finally {
            process?.destroy()
        }
    }
}
