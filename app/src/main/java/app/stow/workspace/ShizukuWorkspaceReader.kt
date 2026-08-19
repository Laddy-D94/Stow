package app.stow.workspace

import android.content.pm.PackageManager
import app.stow.model.WorkspaceSnapshot
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.withContext
import rikka.shizuku.Shizuku

class ShizukuWorkspaceReader : WorkspaceReader {
    fun isReady(): Boolean {
        return try {
            Shizuku.pingBinder() &&
                Shizuku.checkSelfPermission() == PackageManager.PERMISSION_GRANTED
        } catch (_: Throwable) {
            false
        }
    }

    override suspend fun snapshot(): WorkspaceSnapshot {
        if (!isReady()) return WorkspaceSnapshot.unverified()
        return withContext(Dispatchers.IO) {
            var process: Process? = null
            try {
                coroutineScope {
                    val proc = newProcess(arrayOf("sh", "-c", COMMAND), null, null)
                    process = proc
                    val stdout = async {
                        proc.inputStream.bufferedReader().use { it.readText() }
                    }
                    val finished = proc.waitFor(SNAPSHOT_TIMEOUT_MS, TimeUnit.MILLISECONDS)
                    if (!finished) {
                        proc.destroy()
                        stdout.cancel()
                        return@coroutineScope WorkspaceSnapshot.unverified()
                    }
                    WorkspaceReaderGate.fromCommandOutput(stdout.await())
                }
            } catch (_: Exception) {
                WorkspaceSnapshot.unverified()
            } finally {
                process?.destroy()
            }
        }
    }

    // Shizuku 13.1.5 keeps newProcess private.
    private fun newProcess(cmd: Array<String>, env: Array<String>?, dir: String?): Process {
        val method = Shizuku::class.java.getDeclaredMethod(
            "newProcess",
            Array<String>::class.java,
            Array<String>::class.java,
            String::class.java,
        )
        method.isAccessible = true
        return method.invoke(null, cmd, env, dir) as Process
    }

    companion object {
        private const val SNAPSHOT_TIMEOUT_MS = 10_000L
        private const val COMMAND =
            "cmd app_function execute-app-function --package com.google.android.apps.nexuslauncher --function com.android.launcher3.appfunctions.workspace.WorkspaceAppFunctions#getCurrentWorkspace --parameters {}"
    }
}
