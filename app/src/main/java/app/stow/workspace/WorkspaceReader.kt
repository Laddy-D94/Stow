package app.stow.workspace

import app.stow.model.WorkspaceSnapshot

interface WorkspaceReader {
    suspend fun snapshot(): WorkspaceSnapshot
}

class StaticWorkspaceReader(private val value: WorkspaceSnapshot) : WorkspaceReader {
    override suspend fun snapshot(): WorkspaceSnapshot = value
}

object WorkspaceReaderGate {
    fun fromCommandOutput(stdout: String): WorkspaceSnapshot {
        if (stdout.isEmpty() ||
            stdout.contains("AppFunctionException") ||
            stdout.contains("\"error\"")
        ) {
            return WorkspaceSnapshot.unverified()
        }
        val trimmed = stdout.trimStart()
        if (trimmed.isEmpty() || (trimmed[0] != '{' && trimmed[0] != '[')) {
            return WorkspaceSnapshot.unverified()
        }
        return try {
            WorkspaceJsonParser.parse(stdout)
        } catch (_: Exception) {
            WorkspaceSnapshot.unverified()
        }
    }
}
