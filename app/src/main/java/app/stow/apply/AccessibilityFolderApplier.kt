package app.stow.apply

import android.accessibilityservice.AccessibilityService
import android.accessibilityservice.GestureDescription
import android.graphics.Path
import android.graphics.Rect
import android.os.Bundle
import android.os.PowerManager
import android.view.accessibility.AccessibilityNodeInfo
import app.stow.model.ComponentRef
import app.stow.model.WorkspaceSnapshot
import kotlin.coroutines.resume
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull

class AccessibilityFolderApplier(
    private val service: () -> AccessibilityService?,
    private val snapshot: suspend () -> WorkspaceSnapshot?,
    private val labelOf: (ComponentRef) -> String,
) : ApplyDriver {
    override suspend fun folderCreator(planName: String, apps: List<ComponentRef>): Boolean =
        withContext(Dispatchers.Main) {
            val svc = service() ?: return@withContext false
            var nodes = nodesOf(svc) ?: return@withContext false
            val formVisible = nodes.any(::isNameFieldNode) && nodes.any(::isAddNode)
            if (!formVisible) {
                val create = nodes.firstOrNull(::isCreateFolderNode) ?: return@withContext false
                if (!click(create)) return@withContext false
                delay(SETTLE_MS)
                nodes = nodesOf(svc) ?: return@withContext false
            }
            val nameField = nodes.firstOrNull(::isNameFieldNode) ?: return@withContext false
            val add = nodes.firstOrNull(::isAddNode) ?: return@withContext false
            if (!setText(nameField, planName)) return@withContext false
            for (app in apps) {
                val label = labelOf(app)
                val tree = nodesOf(svc) ?: return@withContext false
                val checkable = findCheckable(tree, label) ?: return@withContext false
                if (!checkable.isChecked && !click(checkable)) return@withContext false
            }
            val addNow = nodesOf(svc)?.firstOrNull(::isAddNode) ?: add
            return@withContext click(addNow)
        }

    override suspend fun gestureFallback(planName: String, apps: List<ComponentRef>): Boolean =
        withContext(Dispatchers.Main) {
            val svc = service() ?: return@withContext false
            if (!screenOn(svc)) return@withContext false
            if (!launcherInFront(svc)) return@withContext false
            svc.performGlobalAction(AccessibilityService.GLOBAL_ACTION_HOME)
            delay(SETTLE_MS)
            if (!canGesture(svc)) return@withContext false
            if (apps.size < 2) return@withContext false
            val nodes = nodesOf(svc) ?: return@withContext false
            val labelA = labelOf(apps[0])
            val labelB = labelOf(apps[1])
            val iconA = findIcon(nodes, labelA) ?: return@withContext false
            val iconB = findIcon(nodes, labelB, excluding = iconA) ?: return@withContext false
            val from = center(iconA) ?: return@withContext false
            val to = center(iconB) ?: return@withContext false
            if (!drag(svc, from, to, MustangProfile.hoverDwellMs)) return@withContext false
            delay(SETTLE_MS)
            if (!canGesture(svc)) return@withContext false
            if (!openAndNameFolder(svc, planName, to)) return@withContext false
            val remaining = apps.drop(2)
            if (remaining.isNotEmpty() && !addRemaining(svc, planName, remaining)) {
                return@withContext false
            }
            return@withContext sweepParkedIcons(svc, planName, apps)
        }

    override suspend fun verify(planName: String, packages: Set<String>): Boolean =
        withContext(Dispatchers.Main) {
            if (service() == null) return@withContext false
            val snap = snapshot()
            if (snap != null && snap.verified) {
                val folder = snap.folderNamed(planName) ?: return@withContext false
                return@withContext packages.all { it in folder.packages }
            }
            val root = service()?.rootInActiveWindow ?: return@withContext false
            collect(root).any { isFolderNode(it, planName) }
        }

    private suspend fun openAndNameFolder(
        svc: AccessibilityService,
        planName: String,
        drop: Pair<Float, Float>,
    ): Boolean {
        var nodes = nodesOf(svc) ?: return false
        if (nodes.none(::isNameFieldNode)) {
            val folder = nodes.firstOrNull { named(it, planName) || named(it, "Folder") }
            if (folder != null) {
                if (!click(folder)) return false
            } else if (!tap(svc, drop.first, drop.second)) {
                return false
            }
            delay(SETTLE_MS)
            if (!canGesture(svc)) return false
            nodes = nodesOf(svc) ?: return false
        }
        val nameField = nodes.firstOrNull(::isNameFieldNode) ?: return false
        return setText(nameField, planName)
    }

    private suspend fun addRemaining(
        svc: AccessibilityService,
        planName: String,
        remaining: List<ComponentRef>,
    ): Boolean {
        val open = nodesOf(svc) ?: return false
        val manage = open.firstOrNull(::isManageAppsNode)
        if (manage != null) {
            if (!click(manage)) return false
            delay(SETTLE_MS)
            for (app in remaining) {
                val tree = nodesOf(svc) ?: return false
                val checkable = findCheckable(tree, labelOf(app)) ?: return false
                if (!checkable.isChecked && !click(checkable)) return false
            }
            val add = nodesOf(svc)?.firstOrNull(::isAddNode) ?: return false
            return click(add)
        }
        svc.performGlobalAction(AccessibilityService.GLOBAL_ACTION_HOME)
        delay(SETTLE_MS)
        if (!canGesture(svc)) return false
        for (app in remaining) {
            val tree = nodesOf(svc) ?: return false
            val folder = tree.firstOrNull { isFolderNode(it, planName) } ?: return false
            val dest = center(folder) ?: return false
            val icon = findIcon(tree, labelOf(app), excluding = folder) ?: return false
            val from = center(icon) ?: return false
            if (!drag(svc, from, dest, MustangProfile.hoverDwellMs)) return false
            delay(SETTLE_MS)
            if (!canGesture(svc)) return false
        }
        return true
    }

    private suspend fun sweepParkedIcons(
        svc: AccessibilityService,
        planName: String,
        apps: List<ComponentRef>,
    ): Boolean {
        svc.performGlobalAction(AccessibilityService.GLOBAL_ACTION_HOME)
        delay(SETTLE_MS)
        if (!canGesture(svc)) return false
        for (app in apps) {
            val tree = nodesOf(svc) ?: return false
            val folder = tree.firstOrNull { isFolderNode(it, planName) } ?: return false
            val dest = center(folder) ?: return false
            val parked = findIcon(tree, labelOf(app), excluding = folder) ?: continue
            val from = center(parked) ?: return false
            if (!drag(svc, from, dest, MustangProfile.hoverDwellMs)) return false
            delay(SETTLE_MS)
            if (!canGesture(svc)) return false
            val after = nodesOf(svc) ?: return false
            val folderAfter = after.firstOrNull { isFolderNode(it, planName) } ?: return false
            if (findIcon(after, labelOf(app), excluding = folderAfter) != null) return false
        }
        return true
    }

    private fun canGesture(svc: AccessibilityService): Boolean =
        screenOn(svc) && launcherInFront(svc)

    private fun screenOn(svc: AccessibilityService): Boolean {
        val pm = svc.getSystemService(PowerManager::class.java) ?: return false
        return pm.isInteractive
    }

    private fun launcherInFront(svc: AccessibilityService): Boolean {
        val root = svc.rootInActiveWindow ?: return false
        return root.packageName?.toString() == MustangProfile.LAUNCHER
    }

    private suspend fun drag(
        svc: AccessibilityService,
        from: Pair<Float, Float>,
        to: Pair<Float, Float>,
        dwellMs: Long,
    ): Boolean {
        if (!canGesture(svc)) return false
        val pickupPath = Path().apply { moveTo(from.first, from.second) }
        val pickup = GestureDescription.StrokeDescription(pickupPath, 0, PICKUP_MS, true)
        if (!dispatch(svc, pickup)) return false
        if (!canGesture(svc)) return false
        val movePath = Path().apply {
            moveTo(from.first, from.second)
            lineTo(to.first, to.second)
        }
        val move = pickup.continueStroke(movePath, 0, MOVE_MS, true)
        if (!dispatch(svc, move)) return false
        if (!canGesture(svc)) return false
        val holdPath = Path().apply { moveTo(to.first, to.second) }
        val hold = move.continueStroke(holdPath, 0, dwellMs, false)
        return dispatch(svc, hold)
    }

    private suspend fun tap(svc: AccessibilityService, x: Float, y: Float): Boolean {
        if (!canGesture(svc)) return false
        val path = Path().apply { moveTo(x, y) }
        val stroke = GestureDescription.StrokeDescription(path, 0, TAP_MS)
        return dispatch(svc, stroke)
    }

    private suspend fun dispatch(
        svc: AccessibilityService,
        stroke: GestureDescription.StrokeDescription,
    ): Boolean {
        val gesture = GestureDescription.Builder().addStroke(stroke).build()
        return withTimeoutOrNull(GESTURE_TIMEOUT_MS) {
            suspendCancellableCoroutine { cont ->
                val ok = svc.dispatchGesture(
                    gesture,
                    object : AccessibilityService.GestureResultCallback() {
                        override fun onCompleted(gestureDescription: GestureDescription?) {
                            if (cont.isActive) cont.resume(true)
                        }

                        override fun onCancelled(gestureDescription: GestureDescription?) {
                            if (cont.isActive) cont.resume(false)
                        }
                    },
                    null,
                )
                if (!ok && cont.isActive) cont.resume(false)
            }
        } ?: false
    }

    companion object {
        private const val SETTLE_MS = 400L
        private const val PICKUP_MS = 500L
        private const val MOVE_MS = 350L
        private const val TAP_MS = 50L
        private const val GESTURE_TIMEOUT_MS = 5_000L
        private val manageAppsLabels = listOf("Manage apps", "Add apps")

        private fun nodesOf(svc: AccessibilityService): List<AccessibilityNodeInfo>? {
            val root = svc.rootInActiveWindow ?: return null
            return collect(root)
        }

        private fun collect(node: AccessibilityNodeInfo): List<AccessibilityNodeInfo> {
            val out = mutableListOf<AccessibilityNodeInfo>()
            fun walk(n: AccessibilityNodeInfo) {
                out += n
                for (i in 0 until n.childCount) {
                    walk(n.getChild(i) ?: continue)
                }
            }
            walk(node)
            return out
        }

        private fun nodeText(node: AccessibilityNodeInfo): String? =
            node.text?.toString()?.takeIf { it.isNotEmpty() }

        private fun nodeDesc(node: AccessibilityNodeInfo): String? =
            node.contentDescription?.toString()?.takeIf { it.isNotEmpty() }

        private fun isCreateFolderNode(node: AccessibilityNodeInfo): Boolean =
            NodeMatch.isCreateFolder(nodeText(node)) || NodeMatch.isCreateFolder(nodeDesc(node))

        private fun isAddNode(node: AccessibilityNodeInfo): Boolean =
            NodeMatch.isAdd(nodeText(node)) || NodeMatch.isAdd(nodeDesc(node))

        private fun isNameFieldNode(node: AccessibilityNodeInfo): Boolean =
            NodeMatch.isNameField(nodeText(node), node.hintText?.toString())

        private fun isManageAppsNode(node: AccessibilityNodeInfo): Boolean {
            val t = nodeText(node)
            val d = nodeDesc(node)
            return t in manageAppsLabels || d in manageAppsLabels
        }

        private fun named(node: AccessibilityNodeInfo, name: String): Boolean =
            nodeText(node).equals(name, ignoreCase = true) ||
                nodeDesc(node).equals(name, ignoreCase = true)

        private fun isFolderNode(node: AccessibilityNodeInfo, name: String): Boolean {
            if (!named(node, name)) return false
            if (isNameFieldNode(node)) return false
            val cls = node.className?.toString().orEmpty()
            if (cls.contains("EditText")) return false
            return true
        }

        private fun findCheckable(
            nodes: List<AccessibilityNodeInfo>,
            label: String,
        ): AccessibilityNodeInfo? =
            nodes.firstOrNull { it.isCheckable && (nodeText(it) == label || nodeDesc(it) == label) }

        private fun findIcon(
            nodes: List<AccessibilityNodeInfo>,
            label: String,
            excluding: AccessibilityNodeInfo? = null,
        ): AccessibilityNodeInfo? =
            nodes.firstOrNull { node ->
                node !== excluding &&
                    (nodeText(node) == label || nodeDesc(node) == label) &&
                    hasVisibleBounds(node)
            }

        private fun hasVisibleBounds(node: AccessibilityNodeInfo): Boolean {
            val r = Rect()
            node.getBoundsInScreen(r)
            return r.width() > 0 && r.height() > 0
        }

        private fun center(node: AccessibilityNodeInfo): Pair<Float, Float>? {
            val r = Rect()
            node.getBoundsInScreen(r)
            if (r.width() <= 0 || r.height() <= 0) return null
            return r.exactCenterX() to r.exactCenterY()
        }

        private fun click(node: AccessibilityNodeInfo): Boolean {
            if (node.isClickable) return node.performAction(AccessibilityNodeInfo.ACTION_CLICK)
            var parent = node.parent
            while (parent != null) {
                if (parent.isClickable) {
                    return parent.performAction(AccessibilityNodeInfo.ACTION_CLICK)
                }
                parent = parent.parent
            }
            return false
        }

        private fun setText(node: AccessibilityNodeInfo, value: String): Boolean {
            val args = Bundle()
            args.putCharSequence(AccessibilityNodeInfo.ACTION_ARGUMENT_SET_TEXT_CHARSEQUENCE, value)
            return node.performAction(AccessibilityNodeInfo.ACTION_SET_TEXT, args)
        }
    }
}
