package app.stow.workspace

import app.stow.model.WorkspaceFolder
import app.stow.model.WorkspaceSnapshot
import org.json.JSONArray
import org.json.JSONException
import org.json.JSONObject

object WorkspaceJsonParser {
    fun parse(json: String): WorkspaceSnapshot {
        try {
            return parseWorkspace(unwrap(JSONObject(json)))
        } catch (e: JSONException) {
            throw IllegalArgumentException("Invalid workspace JSON", e)
        }
    }

    private fun unwrap(root: JSONObject): JSONObject {
        var current = root
        repeat(4) {
            val nested = current.optJSONObject("workspace")
                ?: current.optJSONObject("result")
                ?: return current
            current = nested
        }
        return current
    }

    private fun parseWorkspace(workspace: JSONObject): WorkspaceSnapshot {
        val folders = mutableListOf<WorkspaceFolder>()
        val homePackages = mutableSetOf<String>()

        val screens = workspace.optJSONArray("screens")
        if (screens != null) {
            for (i in 0 until screens.length()) {
                collectItems(screens.optJSONObject(i)?.optJSONArray("items"), folders, homePackages)
            }
        }
        collectItems(
            workspace.optJSONObject("hotseat")?.optJSONArray("items"),
            folders,
            homePackages,
            inDock = true,
        )

        return WorkspaceSnapshot(folders, homePackages, verified = true)
    }

    private fun collectItems(
        items: JSONArray?,
        folders: MutableList<WorkspaceFolder>,
        homePackages: MutableSet<String>,
        inDock: Boolean = false,
    ) {
        if (items == null) return
        for (i in 0 until items.length()) {
            val item = items.optJSONObject(i) ?: continue
            val nested = item.optJSONArray("items")
            if (nested != null && item.has("title")) {
                val packages = collectPackages(nested)
                homePackages.addAll(packages)
                folders.add(WorkspaceFolder(item.getString("title"), packages, inDock))
            } else if (item.has("packageName") && nested == null) {
                homePackages.add(item.getString("packageName"))
            }
        }
    }

    private fun collectPackages(items: JSONArray): Set<String> {
        val packages = mutableSetOf<String>()
        for (i in 0 until items.length()) {
            val item = items.optJSONObject(i) ?: continue
            if (item.has("packageName")) {
                packages.add(item.getString("packageName"))
            }
            val nested = item.optJSONArray("items")
            if (nested != null) {
                packages.addAll(collectPackages(nested))
            }
        }
        return packages
    }
}
