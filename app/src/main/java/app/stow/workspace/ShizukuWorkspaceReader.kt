package app.stow.workspace

import android.content.pm.PackageManager
import app.stow.model.WorkspaceSnapshot
import kotlinx.coroutines.Dispatchers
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
        return try {
            withContext(Dispatchers.IO) {
                val process = newProcess(arrayOf("sh", "-c", COMMAND), null, null)
                val stdout = process.inputStream.bufferedReader().use { it.readText() }
                process.waitFor()
                WorkspaceReaderGate.fromCommandOutput(stdout)
            }
        } catch (_: Exception) {
            WorkspaceSnapshot.unverified()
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
        private const val COMMAND =
            "cmd app_function execute-app-function --package com.google.android.apps.nexuslauncher --function com.android.launcher3.appfunctions.workspace.WorkspaceAppFunctions#getCurrentWorkspace --parameters {}"
    }
}
