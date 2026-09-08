package app.stow.apply

import android.accessibilityservice.AccessibilityService
import android.accessibilityservice.GestureDescription
import android.graphics.Path
import android.graphics.Rect
import android.os.Bundle
import android.os.PowerManager
import android.util.Log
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
    private var parkIndex = 0

    override suspend fun folderCreator(planName: String, apps: List<ComponentRef>): Boolean =
        withContext(Dispatchers.Main) {
            val svc = service() ?: return@withContext false
            if (!ensureLauncherFront(svc)) return@withContext false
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
            parkIndex = 0
            Log.i(TAG, "gestureFallback: start $planName apps=${apps.size}")
            dismissShade(svc)
            if (!ensureWorkspace(svc)) {
                Log.i(TAG, "gestureFallback: workspace not ready")
                return@withContext false
            }
            if (apps.isEmpty()) return@withContext false
            if (folderNamed(svc, planName)) {
                Log.i(TAG, "gestureFallback: $planName exists, merging")
                return@withContext mergeInto(planName, apps)
            }
            val beforeFolders = folderSignatures(svc)
            val pair = ensureTwoWorkspaceIcons(svc, apps)
            if (pair == null) {
                Log.i(TAG, "gestureFallback: missing workspace icons")
                return@withContext false
            }
            if (!canGesture(svc)) {
                Log.i(TAG, "gestureFallback: cannot gesture")
                return@withContext false
            }
            val from = center(pair.first) ?: return@withContext false
            val to = center(pair.second) ?: return@withContext false
            dismissShade(svc)
            val labelA = nodeText(pair.first) ?: nodeDesc(pair.first) ?: labelOf(apps[0])
            val labelB = nodeText(pair.second) ?: nodeDesc(pair.second)
                ?: labelOf(apps.getOrElse(1) { apps[0] })
            logActions(pair.first, "workspace:$labelA")
            logActions(pair.second, "workspace:$labelB")
            Log.i(TAG, "gestureFallback: pair $from -> $to focused=${focusedPackage(svc)}")
            val folded = createFolderByA11yMove(svc, pair.first, labelB) ||
                createFolderByA11yMove(svc, pair.second, labelA)
            if (!folded) {
                if (!drag(svc, pair.first, pair.second, MustangProfile.hoverDwellMs)) {
                    Log.i(TAG, "gestureFallback: drag failed, retry")
                    svc.performGlobalAction(AccessibilityService.GLOBAL_ACTION_BACK)
                    delay(250L)
                    svc.performGlobalAction(AccessibilityService.GLOBAL_ACTION_HOME)
                    delay(400L)
                    dismissShade(svc)
                    val retryPair = ensureTwoWorkspaceIcons(svc, apps) ?: return@withContext false
                    if (!drag(svc, retryPair.first, retryPair.second, MustangProfile.hoverDwellMs)) {
                        Log.i(TAG, "gestureFallback: drag failed")
                        return@withContext false
                    }
                }
            }
            delay(FOLDER_SETTLE_MS)
            if (!launcherFocused(svc)) {
                svc.performGlobalAction(AccessibilityService.GLOBAL_ACTION_HOME)
                delay(SETTLE_MS)
            }
            if (!nameCreatedFolder(svc, planName, beforeFolders, listOf(from, to))) {
                Log.i(TAG, "gestureFallback: created folder not named $planName")
                return@withContext false
            }
            if (!stayOnWorkspace(svc)) return@withContext false
            val remaining = apps.drop(2)
            if (remaining.isNotEmpty() && !addRemaining(svc, planName, remaining)) {
                return@withContext false
            }
            return@withContext sweepParkedIcons(svc, planName, apps)
        }

    suspend fun readNamedFolder(planName: String): Set<String> =
        withContext(Dispatchers.Main) {
            val svc = service() ?: return@withContext emptySet()
            if (!screenOn(svc)) return@withContext emptySet()
            if (!ensureWorkspace(svc)) return@withContext emptySet()
            folderMemberLabels(svc, planName)
        }

    override suspend fun mergeInto(planName: String, apps: List<ComponentRef>): Boolean =
        withContext(Dispatchers.Main) {
            val svc = service() ?: return@withContext false
            if (!screenOn(svc)) return@withContext false
            parkIndex = 0
            if (!ensureWorkspace(svc)) return@withContext false
            if (apps.isEmpty()) return@withContext true
            dismissShade(svc)
            val already = folderMemberLabels(svc, planName)
            val missing = apps.filter { labelOf(it) !in already }
            Log.i(TAG, "mergeInto: $planName already=$already missing=${missing.map(labelOf)}")
            if (missing.isEmpty()) return@withContext true
            if (addViaManageApps(svc, planName, missing)) return@withContext true
            if (!ensureWorkspace(svc)) return@withContext false
            var added = 0
            var skipped = 0
            for (app in missing) {
                if (dragAppIntoFolder(svc, planName, app)) {
                    added++
                } else {
                    skipped++
                    Log.i(TAG, "mergeInto: skip ${labelOf(app)}")
                }
            }
            val folderFound = findFolderOnWorkspace(svc, planName, "mergeInto result") != null
            Log.i(TAG, "mergeInto: added=$added skipped=$skipped folder=$folderFound")
            if (!MergeApply.succeeded(added, missing.size, folderFound)) {
                Log.i(TAG, "mergeInto: fail-closed added=$added missing=${missing.size}")
                return@withContext false
            }
            if (!sweepParkedIcons(svc, planName, missing)) return@withContext false
            return@withContext findFolderOnWorkspace(svc, planName, "mergeInto verify") != null
        }

    override suspend fun verify(planName: String, packages: Set<String>): Boolean =
        withContext(Dispatchers.Main) {
            if (service() == null) return@withContext false
            val snap = snapshot()
            if (snap != null && snap.verified) {
                val folder = snap.folderNamed(planName) ?: return@withContext false
                return@withContext packages.all { it in folder.packages }
            }
            val svc = service() ?: return@withContext false
            workspaceNodes(svc).any { isFolderNode(it, planName) }
        }

    private suspend fun ensureLauncherFront(svc: AccessibilityService): Boolean {
        if (!screenOn(svc)) return false
        svc.performGlobalAction(AccessibilityService.GLOBAL_ACTION_HOME)
        repeat(LAUNCHER_WAIT_POLLS) {
            delay(LAUNCHER_POLL_MS)
            if (launcherFocused(svc) && screenOn(svc)) return true
            if (systemUiFocused(svc)) {
                svc.performGlobalAction(AccessibilityService.GLOBAL_ACTION_BACK)
                delay(LAUNCHER_POLL_MS)
                svc.performGlobalAction(AccessibilityService.GLOBAL_ACTION_HOME)
            }
        }
        return launcherInFront(svc) && screenOn(svc)
    }

    private suspend fun ensureWorkspace(svc: AccessibilityService): Boolean {
        if (!ensureLauncherFront(svc)) return false
        if (!drawerOpen(svc)) return true
        svc.performGlobalAction(AccessibilityService.GLOBAL_ACTION_BACK)
        delay(SETTLE_MS)
        if (launcherInFront(svc) && !drawerOpen(svc)) return true
        svc.performGlobalAction(AccessibilityService.GLOBAL_ACTION_HOME)
        delay(SETTLE_MS)
        if (launcherInFront(svc) && !drawerOpen(svc)) return true
        val dm = svc.resources.displayMetrics
        val x = dm.widthPixels / 2f
        swipe(svc, x to dm.heightPixels * 0.30f, x to dm.heightPixels * 0.90f)
        delay(SETTLE_MS)
        val ok = launcherInFront(svc) && !drawerOpen(svc)
        if (!ok) Log.i(TAG, "ensureWorkspace: still in All Apps")
        return ok
    }

    /** Already on the workspace: do not HOME (HOME jumps back to page 1). */
    private suspend fun stayOnWorkspace(svc: AccessibilityService): Boolean {
        if (!screenOn(svc)) return false
        if (launcherInFront(svc) && !drawerOpen(svc)) return true
        return ensureWorkspace(svc)
    }

    /**
     * Swipe later (then earlier) workspace pages until [hit] succeeds.
     * Stays on the page where it hits. Never Back. HOME only to reset
     * to the default page before scanning the other direction.
     */
    private suspend fun <T> scanWorkspacePages(
        svc: AccessibilityService,
        hit: () -> T?,
    ): T? {
        hit()?.let { return it }
        if (drawerOpen(svc) || !launcherInFront(svc)) return null
        scanPagesOneWay(svc, next = true, hit = hit)?.let { return it }
        svc.performGlobalAction(AccessibilityService.GLOBAL_ACTION_HOME)
        delay(SETTLE_MS)
        hit()?.let { return it }
        return scanPagesOneWay(svc, next = false, hit = hit)
    }

    private suspend fun <T> scanPagesOneWay(
        svc: AccessibilityService,
        next: Boolean,
        hit: () -> T?,
    ): T? {
        var fp = workspaceFingerprint(svc)
        repeat(MAX_WORKSPACE_PAGES) {
            if (!swipeWorkspacePage(svc, next)) return null
            delay(SETTLE_MS)
            if (!stillOnWorkspacePage(svc)) {
                swipeWorkspacePage(svc, next = !next)
                delay(SETTLE_MS)
                return null
            }
            val nextFp = workspaceFingerprint(svc)
            if (!WorkspacePark.pageChanged(fp, nextFp)) return null
            hit()?.let { return it }
            fp = nextFp
        }
        return null
    }

    private suspend fun swipeWorkspacePage(svc: AccessibilityService, next: Boolean): Boolean {
        val dm = svc.resources.displayMetrics
        val y = dm.heightPixels * 0.45f
        val startX = if (next) dm.widthPixels * 0.85f else dm.widthPixels * 0.15f
        val endX = if (next) dm.widthPixels * 0.15f else dm.widthPixels * 0.85f
        return swipe(svc, startX to y, endX to y)
    }

    private fun workspaceFingerprint(svc: AccessibilityService): String {
        val parts = visibleParkedNodes(svc).map { node ->
            "${node.label}@${node.x},${node.y},${node.bottom}"
        }
        return WorkspacePark.pageFingerprint(parts)
    }

    private fun stillOnWorkspacePage(svc: AccessibilityService): Boolean {
        val nodes = nodesOf(svc).orEmpty()
        return WorkspacePark.stillWorkspace(
            launcherInFront = launcherInFront(svc),
            drawerOpen = drawerOpen(svc),
            hasWorkspaceContainer = nodes.any { NodeMatch.isWorkspaceContainer(it.viewIdResourceName) },
            focusedPackage = focusedPackage(svc),
            hasParkedIcons = visibleParkedNodes(svc).isNotEmpty(),
        )
    }

    private fun visibleParkedNodes(svc: AccessibilityService): List<WorkspacePark.SeenNode> {
        val dm = svc.resources.displayMetrics
        return workspaceInfos(svc).mapNotNull { info ->
            val node = info.node
            val label = nodeText(node) ?: nodeDesc(node) ?: return@mapNotNull null
            val r = Rect()
            node.getBoundsInScreen(r)
            val seen = WorkspacePark.SeenNode(
                label = label,
                width = r.width(),
                height = r.height(),
                bottom = r.bottom,
                x = r.exactCenterX(),
                y = r.exactCenterY(),
                ancestorIds = info.ancestorIds,
                resourceId = node.viewIdResourceName,
                className = node.className?.toString(),
                text = nodeText(node),
                desc = nodeDesc(node),
            )
            if (!WorkspacePark.isParkedApp(seen, dm.widthPixels, dm.heightPixels)) return@mapNotNull null
            seen
        }
    }

    private suspend fun landOnPageWithCreatePair(
        svc: AccessibilityService,
        apps: List<ComponentRef>,
    ): Boolean {
        val wanted = apps.map(labelOf).distinct()
        val dm = svc.resources.displayMetrics
        fun pairHere(): Boolean =
            WorkspacePark.createPair(
                wanted,
                listOf(visibleParkedNodes(svc)),
                dm.widthPixels,
                dm.heightPixels,
            ) != null
        if (pairHere()) return true
        return scanWorkspacePages(svc) { if (pairHere()) true else null } == true
    }

    /**
     * MERGE: empty tree after a bad BACK is not fatal. Shade + HOME
     * then ensureWorkspace so park / page-scan can see StowTest.
     */
    private suspend fun restoreWorkspaceForMerge(
        svc: AccessibilityService,
        why: String,
    ): Boolean {
        if (stayOnWorkspace(svc)) return true
        Log.i(TAG, "restoreWorkspace: $why HOME")
        dismissShade(svc)
        svc.performGlobalAction(AccessibilityService.GLOBAL_ACTION_HOME)
        delay(SETTLE_MS)
        if (stayOnWorkspace(svc)) return true
        val ok = ensureWorkspace(svc)
        Log.i(TAG, "restoreWorkspace: $why ensure=$ok")
        return ok
    }

    private suspend fun findParkedWorkspaceIcon(
        svc: AccessibilityService,
        label: String,
        folder: AccessibilityNodeInfo?,
    ): AccessibilityNodeInfo? {
        val dm = svc.resources.displayMetrics
        val onPage = findWorkspaceIcon(
            workspaceInfos(svc),
            label,
            excluding = folder,
            allAppsClosed = true,
            skipDock = true,
            screenHeight = dm.heightPixels,
            screenWidth = dm.widthPixels,
        )
        if (onPage != null) return onPage
        return findWorkspaceIconAcrossPages(svc, label, excluding = folder, skipDock = true)
    }

    private suspend fun findWorkspaceIconAcrossPages(
        svc: AccessibilityService,
        label: String,
        excluding: AccessibilityNodeInfo? = null,
        skipDock: Boolean = true,
    ): AccessibilityNodeInfo? {
        val dm = svc.resources.displayMetrics
        return scanWorkspacePages(svc) {
            findWorkspaceIcon(
                workspaceInfos(svc),
                label,
                excluding = excluding,
                allAppsClosed = !drawerOpen(svc),
                skipDock = skipDock,
                screenHeight = dm.heightPixels,
                screenWidth = dm.widthPixels,
            )
        }
    }

    private suspend fun ensureTwoWorkspaceIcons(
        svc: AccessibilityService,
        apps: List<ComponentRef>,
    ): Pair<AccessibilityNodeInfo, AccessibilityNodeInfo>? {
        val found = mutableListOf<AccessibilityNodeInfo>()
        val used = mutableSetOf<String>()
        if (!ensureWorkspace(svc)) return null
        landOnPageWithCreatePair(svc, apps)
        for (app in apps) {
            if (found.size >= 2) break
            if (!stayOnWorkspace(svc)) return null
            val label = labelOf(app)
            if (!used.add(label)) continue
            val dm = svc.resources.displayMetrics
            val existing = findWorkspaceIcon(
                workspaceInfos(svc),
                label,
                excluding = found.getOrNull(0),
                allAppsClosed = true,
                skipDock = true,
                screenHeight = dm.heightPixels,
                screenWidth = dm.widthPixels,
            ) ?: if (found.isEmpty()) {
                findWorkspaceIconAcrossPages(svc, label, found.getOrNull(0), skipDock = true)
            } else {
                null
            }
            if (existing != null) {
                if (farFromFound(found, existing)) {
                    found += existing
                    Log.i(TAG, "ensureTwo: $label already on workspace")
                } else {
                    Log.i(TAG, "ensureTwo: skip $label too close to pair")
                }
                continue
            }
            if (!parkFromDrawer(svc, app)) {
                Log.i(TAG, "ensureTwo: skip $label park failed")
                used.remove(label)
                continue
            }
            val parked = findWorkspaceIcon(
                workspaceInfos(svc),
                label,
                excluding = found.getOrNull(0),
                allAppsClosed = true,
                skipDock = true,
                screenHeight = dm.heightPixels,
                screenWidth = dm.widthPixels,
            ) ?: findWorkspaceIconAcrossPages(svc, label, found.getOrNull(0), skipDock = true)
            if (parked != null && farFromFound(found, parked)) {
                found += parked
            } else {
                Log.i(TAG, "ensureTwo: skip $label not on workspace after park")
            }
        }
        if (found.size < 2) {
            Log.i(TAG, "ensureTwo: only ${found.size} workspace icons")
            return null
        }
        return found[0] to found[1]
    }

    private fun farFromFound(
        found: List<AccessibilityNodeInfo>,
        candidate: AccessibilityNodeInfo,
    ): Boolean {
        val c = center(candidate) ?: return false
        return found.all { other ->
            val o = center(other) ?: return@all false
            NodeMatch.iconsFarEnough(c.first, c.second, o.first, o.second)
        }
    }

    private suspend fun parkFromDrawer(svc: AccessibilityService, app: ComponentRef): Boolean {
        val label = labelOf(app)
        dismissShade(svc)
        if (!restoreWorkspaceForMerge(svc, "parkFromDrawer $label")) {
            Log.i(TAG, "parkFromDrawer: stayOnWorkspace false for $label")
            return false
        }
        if (awaitIconOnWorkspace(svc, label, ALREADY_ON_HOME_POLLS)) {
            Log.i(TAG, "parkFromDrawer: $label already on workspace")
            return true
        }
        if (findWorkspaceIconAcrossPages(svc, label) != null) {
            Log.i(TAG, "parkFromDrawer: $label already on another workspace page")
            return true
        }
        if (!openAppDrawer(svc)) return false
        var tree = nodesOf(svc) ?: return false
        var icon = findIcon(tree, label)
        if (icon == null) {
            searchDrawer(svc, label)
            tree = nodesOf(svc) ?: return false
            icon = findIcon(tree, label)
        }
        if (icon == null) {
            Log.i(TAG, "parkFromDrawer: $label not in All Apps")
            return false
        }
        logActions(icon, label)
        var parked = performAddToWorkspace(icon)
        if (parked) {
            Log.i(TAG, "parkFromDrawer: a11y Add to home for $label")
        } else {
            parked = addToHomeViaShortcutMenu(svc, icon, label)
        }
        if (!parked) {
            Log.i(TAG, "parkFromDrawer: menu add failed for $label")
            return false
        }
        delay(PARK_SETTLE_MS)
        val onHome = awaitParkedOnWorkspace(svc, label)
        if (!onHome) logWorkspaceMiss(svc, label)
        return onHome
    }

    /**
     * After Add to home, Pixel often keeps All Apps up or strips the
     * a11y tree (dock only). Poll until the icon is actually on the
     * workspace. HOME refreshes the tree -- never Back (Back can undo
     * the add). Same class of wait as nameCreatedFolder.
     */
    private suspend fun awaitParkedOnWorkspace(
        svc: AccessibilityService,
        label: String,
    ): Boolean {
        val h = svc.resources.displayMetrics.heightPixels
        repeat(PARK_VERIFY_POLLS) { attempt ->
            if (!drawerOpen(svc) && iconOnWorkspace(svc, label)) {
                Log.i(TAG, "parkFromDrawer: $label on workspace attempt=$attempt")
                return true
            }
            val stripped = workspaceTreeStripped(svc, h)
            Log.i(
                TAG,
                "parkFromDrawer: waiting $label attempt=$attempt drawer=${drawerOpen(svc)} stripped=$stripped",
            )
            svc.performGlobalAction(AccessibilityService.GLOBAL_ACTION_HOME)
            if (stripped || drawerOpen(svc) || !launcherInFront(svc)) {
                delay(SETTLE_MS)
            } else {
                delay(PARK_VERIFY_POLL_MS)
            }
        }
        if (!drawerOpen(svc) && iconOnWorkspace(svc, label)) return true
        val other = findWorkspaceIconAcrossPages(svc, label)
        if (other != null) {
            Log.i(TAG, "parkFromDrawer: $label on other workspace page after park")
            return true
        }
        return false
    }

    private fun workspaceTreeStripped(svc: AccessibilityService, screenHeight: Int): Boolean {
        val bottoms = workspaceNodes(svc)
            .filter { isGenericFolderNode(it) && hasVisibleBounds(it) }
            .map { node ->
                val r = Rect()
                node.getBoundsInScreen(r)
                r.bottom
            }
        return !NodeMatch.workspaceFolderVisible(bottoms, screenHeight)
    }

    private suspend fun awaitIconOnWorkspace(
        svc: AccessibilityService,
        label: String,
        polls: Int,
    ): Boolean {
        repeat(polls) {
            if (iconOnWorkspace(svc, label)) return true
            delay(WORKSPACE_POLL_MS)
        }
        return iconOnWorkspace(svc, label)
    }

    private fun logWorkspaceMiss(svc: AccessibilityService, label: String) {
        val named = workspaceInfos(svc).filter { nodeText(it.node) == label || nodeDesc(it.node) == label }
        val details = named.map { info ->
            val r = Rect()
            info.node.getBoundsInScreen(r)
            "bounds=$r ids=${info.ancestorIds}"
        }
        Log.i(
            TAG,
            "parkFromDrawer: $label not on workspace after park drawer=${drawerOpen(svc)} named=$details",
        )
    }

    /**
     * Pixel 17 All Apps is fullscreen. A still ~500ms press opens the shortcut
     * menu; "Add to home screen" is a menu row, not an action on the icon.
     */
    private suspend fun addToHomeViaShortcutMenu(
        svc: AccessibilityService,
        icon: AccessibilityNodeInfo,
        label: String,
    ): Boolean {
        val from = center(icon) ?: return false
        dismissShade(svc)
        val opened = longPress(svc, from) || longClickNode(icon)
        Log.i(TAG, "parkFromDrawer: long-press $label from=$from -> $opened pkg=${svc.rootInActiveWindow?.packageName}")
        if (!opened) return false
        if (systemUiFocused(svc)) {
            dismissShade(svc)
            return false
        }
        val addHome = awaitAddToHome(svc)
        if (addHome == null) {
            logVisibleMenu(svc, label)
            return false
        }
        val clicked = click(addHome)
        Log.i(TAG, "parkFromDrawer: Add to home click for $label -> $clicked")
        return clicked
    }

    private suspend fun awaitAddToHome(svc: AccessibilityService): AccessibilityNodeInfo? {
        repeat(MENU_POLLS) {
            delay(MENU_POLL_MS)
            val item = findAddToHomeMenuItem(nodesOfAllWindows(svc))
            if (item != null) return item
        }
        return null
    }

    private suspend fun openAppDrawer(svc: AccessibilityService): Boolean {
        if (!ensureWorkspace(svc)) return false
        if (drawerOpen(svc)) return true
        val allApps = nodesOf(svc)?.firstOrNull(::isAllAppsNode)
        if (allApps != null && click(allApps)) {
            delay(DRAWER_SETTLE_MS)
            if (drawerOpen(svc)) return true
        }
        val dm = svc.resources.displayMetrics
        val x = dm.widthPixels / 2f
        if (!swipe(svc, x to dm.heightPixels * 0.90f, x to dm.heightPixels * 0.30f)) {
            Log.i(TAG, "openAppDrawer: swipe failed")
            return false
        }
        delay(DRAWER_SETTLE_MS)
        val open = drawerOpen(svc)
        if (!open) Log.i(TAG, "openAppDrawer: All Apps not open after swipe")
        return open
    }

    private suspend fun searchDrawer(svc: AccessibilityService, label: String) {
        val field = nodesOf(svc)?.firstOrNull(::isDrawerSearchNode) ?: return
        setText(field, label)
        delay(SETTLE_MS)
    }

    private suspend fun addViaManageApps(
        svc: AccessibilityService,
        planName: String,
        apps: List<ComponentRef>,
    ): Boolean {
        Log.i(TAG, "addViaManageApps: enter $planName apps=${apps.map(labelOf)}")
        val folder = findFolderOnWorkspace(svc, planName, "addViaManageApps")
        if (folder == null) {
            Log.i(TAG, "addViaManageApps: exit $planName fail=findFolder")
            return false
        }
        if (!click(folder)) {
            Log.i(TAG, "addViaManageApps: exit $planName fail=clickFolder")
            return false
        }
        delay(SETTLE_MS)
        val ok = addRemaining(svc, planName, apps, allowDragFallback = false)
        if (!ok) {
            // Sheet is still open. BACK would leave the page / strip the
            // closed-folder icon; close via scrim so findFolder can see it.
            ensureFolderClosed(svc)
        }
        Log.i(TAG, "addViaManageApps: exit $planName ok=$ok")
        return ok
    }

    private suspend fun dragAppIntoFolder(
        svc: AccessibilityService,
        planName: String,
        app: ComponentRef,
    ): Boolean {
        val label = labelOf(app)
        if (!restoreWorkspaceForMerge(svc, "dragAppIntoFolder $label")) {
            Log.i(TAG, "dragAppIntoFolder: no workspace for $label")
            return false
        }
        var folder = findFolderOnWorkspace(svc, planName, "dragAppIntoFolder before park")
            ?: return false
        var icon = findParkedWorkspaceIcon(svc, label, folder)
        if (icon == null) {
            if (!restoreWorkspaceForMerge(svc, "rescan parked $label")) return false
            folder = findFolderOnWorkspace(svc, planName, "dragAppIntoFolder rescan")
                ?: return false
            icon = findParkedWorkspaceIcon(svc, label, folder)
        }
        if (icon == null) {
            if (!parkFromDrawer(svc, app)) return false
            // parkFromDrawer already waited after a true Add-to-home.
            // HOME here would leave an other-page park.
            if (!iconOnWorkspace(svc, label)) {
                if (!awaitParkedOnWorkspace(svc, label)) {
                    icon = findParkedWorkspaceIcon(svc, label, folder = null)
                    if (icon == null) return false
                }
            }
            if (!restoreWorkspaceForMerge(svc, "after park $label")) return false
            folder = findFolderOnWorkspace(svc, planName, "dragAppIntoFolder after park")
                ?: return false
            icon = findParkedWorkspaceIcon(svc, label, folder)
        }
        if (icon == null) {
            Log.i(TAG, "dragAppIntoFolder: skip Move item, $label not on workspace")
            return false
        }
        val added = addToFolderByA11yMove(svc, icon, planName)
        delay(SETTLE_MS)
        val stillParked = iconOnWorkspace(svc, label)
        if (added && !stillParked) return true
        Log.i(TAG, "dragAppIntoFolder: a11y add=$added stillParked=$stillParked for $label")
        return false
    }

    private suspend fun openAndNameFolder(
        svc: AccessibilityService,
        planName: String,
        drop: Pair<Float, Float>,
    ): Boolean {
        val h = svc.resources.displayMetrics.heightPixels
        var nodes = workspaceNodes(svc)
        if (nodes.none(::isNameFieldNode)) {
            val folder = findFolder(nodes, planName, h) ?: findFolderNear(nodes, drop, h)
            if (folder == null) {
                Log.i(TAG, "openAndNameFolder: no folder near drop=$drop")
                return false
            }
            if (!click(folder)) return false
            delay(SETTLE_MS)
            if (!canGesture(svc)) return false
            nodes = nodesOf(svc) ?: return false
        }
        if (nodes.none(::isNameFieldNode)) {
            val title = findFolder(nodes, planName, h) ?: findFolderNear(nodes, drop, h)
            if (title != null && !isNameFieldNode(title)) click(title)
            delay(SETTLE_MS)
            nodes = nodesOf(svc) ?: return false
        }
        val nameField = nodes.firstOrNull(::isNameFieldNode) ?: return false
        if (!nameField.isFocused) {
            click(nameField)
            delay(SETTLE_MS)
        }
        val named = setText(nameField, planName)
        if (!named) Log.i(TAG, "openAndNameFolder: SET_TEXT failed for $planName")
        if (!named) return false
        return commitFolderRename(svc, planName, nameField)
    }

    private suspend fun nameCreatedFolder(
        svc: AccessibilityService,
        planName: String,
        beforeFolders: Set<String>,
        anchors: List<Pair<Float, Float>>,
    ): Boolean {
        val created = awaitCreatedWorkspaceFolder(svc, planName, beforeFolders, anchors)
        if (created == null) {
            Log.i(TAG, "nameCreatedFolder: no new folder before=$beforeFolders now=${folderSignatures(svc)}")
            return false
        }
        if (folderNamed(svc, planName)) return true
        Log.i(TAG, "nameCreatedFolder: renaming ${nodeDesc(created) ?: nodeText(created)} to $planName")
        if (!click(created)) return false
        delay(SETTLE_MS)
        if (!canGesture(svc)) return false
        var tree = nodesOf(svc) ?: return false
        if (tree.none(::isNameFieldNode)) {
            val title = findFolder(tree, planName) ?: created
            if (!isNameFieldNode(title)) click(title)
            delay(SETTLE_MS)
            tree = nodesOf(svc) ?: return false
        }
        val nameField = tree.firstOrNull(::isNameFieldNode) ?: return false
        if (!nameField.isFocused) {
            click(nameField)
            delay(SETTLE_MS)
        }
        val named = setText(nameField, planName)
        Log.i(TAG, "nameCreatedFolder: SET_TEXT $planName -> $named")
        if (!named) return false
        return commitFolderRename(svc, planName, nameField)
    }

    /**
     * After CREATE, Pixel often exposes a stripped a11y tree (dock only).
     * Poll until a workspace (non-dock) folder appears. HOME refreshes
     * the tree; never Back — Back cancels rename.
     */
    private suspend fun awaitCreatedWorkspaceFolder(
        svc: AccessibilityService,
        planName: String,
        beforeFolders: Set<String>,
        anchors: List<Pair<Float, Float>>,
    ): AccessibilityNodeInfo? {
        val h = svc.resources.displayMetrics.heightPixels
        repeat(CREATED_FOLDER_POLLS) { attempt ->
            if (folderNamed(svc, planName)) {
                return findFolder(workspaceNodes(svc), planName, h)
            }
            val nodes = workspaceNodes(svc)
            val created = findNewFolder(nodes, beforeFolders, h)
                ?: anchors.firstNotNullOfOrNull { findFolderNear(nodes, it, h) }
            if (created != null) return created
            val bottoms = nodes.filter { isGenericFolderNode(it) && hasVisibleBounds(it) }.map { node ->
                val r = Rect()
                node.getBoundsInScreen(r)
                r.bottom
            }
            val stripped = !NodeMatch.workspaceFolderVisible(bottoms, h)
            Log.i(
                TAG,
                "nameCreatedFolder: waiting attempt=$attempt stripped=$stripped now=${folderSignatures(svc)}",
            )
            if (stripped && attempt > 0) {
                svc.performGlobalAction(AccessibilityService.GLOBAL_ACTION_HOME)
                delay(SETTLE_MS)
            } else {
                delay(CREATED_FOLDER_POLL_MS)
            }
        }
        return null
    }

    /**
     * Pixel commits the folder title on IME Done (Gboard `key_pos_ime_action`).
     * SET_TEXT alone only mutates the EditText; CLEAR_FOCUS / Back / HOME /
     * a scrim tap before Done leaves the closed icon as "Tools". After Done,
     * tap outside to close the sheet.
     */
    private suspend fun commitFolderRename(
        svc: AccessibilityService,
        planName: String,
        nameField: AccessibilityNodeInfo,
    ): Boolean {
        dismissShade(svc)
        if (!nameField.isFocused) {
            click(nameField)
            delay(SETTLE_MS)
        }
        val imeDone = awaitImeDone(svc)
        var finished = false
        if (imeDone != null) {
            finished = click(imeDone)
            Log.i(TAG, "commitFolderRename: IME Done -> $finished")
        }
        if (!finished) {
            finished = nameField.performAction(
                AccessibilityNodeInfo.AccessibilityAction.ACTION_IME_ENTER.id,
            )
            Log.i(TAG, "commitFolderRename: ACTION_IME_ENTER -> $finished")
        }
        delay(FOLDER_SETTLE_MS)
        if (folderClosedAndNamed(svc, planName)) return true
        val tree = nodesOfAllWindows(svc)
        val field = Rect()
        nameField.getBoundsInScreen(field)
        val sheet = folderSheetBounds(tree, field)
        val dm = svc.resources.displayMetrics
        val outside = NodeMatch.scrimTapOutsideSheet(
            sheetLeft = sheet.left,
            sheetTop = sheet.top,
            sheetRight = sheet.right,
            sheetBottom = sheet.bottom,
            screenWidth = dm.widthPixels,
            screenHeight = dm.heightPixels,
        )
        Log.i(TAG, "commitFolderRename: after Done field=$field sheet=$sheet close=$outside")
        tap(svc, outside.first.toFloat(), outside.second.toFloat())
        delay(FOLDER_SETTLE_MS)
        if (folderClosedAndNamed(svc, planName)) return true
        svc.performGlobalAction(AccessibilityService.GLOBAL_ACTION_HOME)
        delay(SETTLE_MS)
        val ok = folderClosedAndNamed(svc, planName)
        Log.i(TAG, "commitFolderRename: after HOME named=$ok")
        return ok
    }

    private suspend fun awaitImeDone(svc: AccessibilityService): AccessibilityNodeInfo? {
        repeat(MENU_POLLS) {
            delay(MENU_POLL_MS)
            val node = nodesOfAllWindows(svc).firstOrNull { candidate ->
                NodeMatch.isImeDone(
                    candidate.viewIdResourceName,
                    nodeDesc(candidate),
                    candidate.packageName?.toString(),
                )
            }
            if (node != null) return node
        }
        return null
    }

    private fun folderSheetBounds(tree: List<AccessibilityNodeInfo>, nameField: Rect): Rect {
        val sheet = Rect(nameField)
        for (node in tree) {
            val id = node.viewIdResourceName
            if (!NodeMatch.isFolderContent(id) &&
                !NodeMatch.isFolderFooter(id) &&
                !NodeMatch.isFolderNameField(id)
            ) continue
            val r = Rect()
            node.getBoundsInScreen(r)
            if (r.width() > 0 && r.height() > 0) sheet.union(r)
        }
        return sheet
    }

    private fun folderClosedAndNamed(svc: AccessibilityService, planName: String): Boolean {
        val nodes = workspaceNodes(svc)
        if (nodes.any(::isNameFieldNode)) return false
        return nodes.any { NodeMatch.isNamedFolder(nodeDesc(it), planName) }
    }

    private suspend fun addRemaining(
        svc: AccessibilityService,
        planName: String,
        remaining: List<ComponentRef>,
        allowDragFallback: Boolean = true,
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
        if (!allowDragFallback) {
            Log.i(TAG, "addViaManageApps: no Manage apps for $planName")
            return false
        }
        if (!stayOnWorkspace(svc)) return false
        var added = 0
        var skipped = 0
        for (app in remaining) {
            if (dragAppIntoFolder(svc, planName, app)) {
                added++
            } else {
                skipped++
                Log.i(TAG, "addRemaining: skip ${labelOf(app)}")
            }
        }
        val folderFound = folderNamed(svc, planName)
        Log.i(TAG, "addRemaining: added=$added skipped=$skipped folder=$folderFound")
        if (!MergeApply.succeeded(added, remaining.size, folderFound)) return false
        return folderFound
    }

    private suspend fun sweepParkedIcons(
        svc: AccessibilityService,
        planName: String,
        apps: List<ComponentRef>,
    ): Boolean {
        if (!stayOnWorkspace(svc)) return false
        val h = svc.resources.displayMetrics.heightPixels
        if (findFolder(workspaceNodes(svc), planName, h) == null) return false
        for (app in apps) {
            repeat(6) {
                val infos = workspaceInfos(svc)
                val folder = findFolder(infos.map { it.node }, planName, h) ?: return false
                val parked = findWorkspaceIcon(
                    infos,
                    labelOf(app),
                    excluding = folder,
                    allAppsClosed = true,
                ) ?: return@repeat
                if (!addToFolderByA11yMove(svc, parked, planName) &&
                    !drag(svc, parked, folder, MustangProfile.hoverDwellMs)
                ) return false
                delay(SETTLE_MS)
                if (!canGesture(svc)) return false
            }
        }
        return findFolder(workspaceNodes(svc), planName, h) != null
    }

    private fun canGesture(svc: AccessibilityService): Boolean =
        screenOn(svc) && launcherInFront(svc)

    private fun screenOn(svc: AccessibilityService): Boolean {
        val pm = svc.getSystemService(PowerManager::class.java) ?: return false
        return pm.isInteractive
    }

    private fun focusedPackage(svc: AccessibilityService): String? =
        svc.rootInActiveWindow?.packageName?.toString()

    private fun launcherFocused(svc: AccessibilityService): Boolean =
        focusedPackage(svc) == MustangProfile.LAUNCHER

    private fun systemUiFocused(svc: AccessibilityService): Boolean =
        focusedPackage(svc) == "com.android.systemui"

    private fun launcherWindowPresent(svc: AccessibilityService): Boolean {
        if (launcherFocused(svc)) return true
        return svc.windows?.any {
            it.root?.packageName?.toString() == MustangProfile.LAUNCHER
        } == true
    }

    private fun launcherInFront(svc: AccessibilityService): Boolean {
        if (launcherFocused(svc)) return true
        // Heads-up / shade from the apply notification is still System UI.
        return systemUiFocused(svc) && launcherWindowPresent(svc)
    }

    private fun drawerOpen(svc: AccessibilityService): Boolean {
        val nodes = nodesOf(svc) ?: return false
        if (nodes.any { NodeMatch.isAllAppsContainer(it.viewIdResourceName) && hasVisibleBounds(it) }) {
            return true
        }
        val search = nodes.firstOrNull(::isDrawerSearchNode) ?: return false
        val bounds = Rect()
        search.getBoundsInScreen(bounds)
        val nearTop = bounds.top < svc.resources.displayMetrics.heightPixels * 0.30f
        val hasAz = nodes.any(::isAzIndexNode)
        return NodeMatch.isAllAppsDrawer(
            hasSearch = true,
            searchNearTop = nearTop,
            hasAzIndex = hasAz,
        )
    }

    private fun iconOnWorkspace(svc: AccessibilityService, label: String): Boolean {
        val dm = svc.resources.displayMetrics
        return findWorkspaceIcon(
            workspaceInfos(svc),
            label,
            allAppsClosed = !drawerOpen(svc),
            skipDock = true,
            screenHeight = dm.heightPixels,
            screenWidth = dm.widthPixels,
        ) != null
    }

    private fun folderVisible(svc: AccessibilityService, planName: String): Boolean {
        val h = svc.resources.displayMetrics.heightPixels
        return findFolder(workspaceNodes(svc), planName, h) != null
    }

    private fun folderNamed(svc: AccessibilityService, planName: String): Boolean {
        val h = svc.resources.displayMetrics.heightPixels
        return findFolder(workspaceNodes(svc), planName, h) != null
    }

    /**
     * MERGE folder lookup for the *closed* workspace icon.
     * An open sheet hides that icon (name is an EditText). After
     * Manage-apps failure the sheet is still open — close it, then
     * wait out Pixel's stripped (dock-only) tree. MERGE never BACKs
     * for Magnification — Hands Mag=0 still had leftover tutorial
     * strings in the tree. Shade/scrim only; log matches.
     */
    private suspend fun findFolderOnWorkspace(
        svc: AccessibilityService,
        planName: String,
        reason: String,
    ): AccessibilityNodeInfo? {
        val h = svc.resources.displayMetrics.heightPixels
        if (isOpenFolderSheet(nodesOfAllWindows(svc), planName)) {
            Log.i(TAG, "findFolder: $planName sheet open ($reason); closing")
            ensureFolderClosed(svc)
        }
        findFolder(workspaceNodes(svc), planName, h)?.let { return it }
        logTutorialLikeNodes(svc, reason)
        if (!stayOnWorkspace(svc)) {
            restoreWorkspaceForMerge(svc, "findFolder $reason")
            findFolder(workspaceNodes(svc), planName, h)?.let { return it }
        }
        val bottoms = workspaceNodes(svc)
            .filter { isGenericFolderNode(it) && hasVisibleBounds(it) }
            .map { node ->
                val r = Rect()
                node.getBoundsInScreen(r)
                r.bottom
            }
        val stripped = !NodeMatch.workspaceFolderVisible(bottoms, h)
        if (stripped) {
            repeat(CREATED_FOLDER_POLLS) { attempt ->
                findFolder(workspaceNodes(svc), planName, h)?.let { return it }
                Log.i(TAG, "findFolder: waiting $planName ($reason) attempt=$attempt stripped=true")
                if (attempt > 0) {
                    svc.performGlobalAction(AccessibilityService.GLOBAL_ACTION_HOME)
                    delay(SETTLE_MS)
                } else {
                    delay(CREATED_FOLDER_POLL_MS)
                }
            }
            findFolder(workspaceNodes(svc), planName, h)?.let { return it }
        }
        findFolderAcrossPages(svc, planName, reason)?.let { return it }
        Log.i(
            TAG,
            "findFolder: miss $planName ($reason) sheet=${isOpenFolderSheet(nodesOfAllWindows(svc), planName)} " +
                "sigs=${folderSignatures(svc)}",
        )
        return null
    }

    /** StowTest may be on another page after a false BACK or park HOME. */
    private suspend fun findFolderAcrossPages(
        svc: AccessibilityService,
        planName: String,
        reason: String,
    ): AccessibilityNodeInfo? {
        val h = svc.resources.displayMetrics.heightPixels
        val found = scanWorkspacePages(svc) {
            findFolder(workspaceNodes(svc), planName, h)
        }
        if (found != null) {
            Log.i(TAG, "findFolder: $planName on other workspace page ($reason)")
        }
        return found
    }

    /**
     * Hands Mag=0 still had "tap a feature…" in the tree. Log the
     * exact node; never BACK (that leaves the StowTest page).
     */
    private fun logTutorialLikeNodes(svc: AccessibilityService, reason: String) {
        val hits = nodesOfAllWindows(svc).mapNotNull { node ->
            val text = nodeText(node)
            val desc = nodeDesc(node)
            val pkg = node.packageName?.toString()
            val actionable = NodeMatch.isActionableMagnificationTutorial(text, desc, pkg)
            val leftover = NodeMatch.isMagnificationOverlayLabel(text) ||
                NodeMatch.isMagnificationOverlayLabel(desc)
            if (!leftover && !actionable) return@mapNotNull null
            "pkg=$pkg text=$text desc=$desc actionable=$actionable"
        }
        if (hits.isNotEmpty()) {
            Log.i(TAG, "findFolder: tutorial-like leftover ($reason) $hits (no BACK)")
        }
    }

    private suspend fun folderMemberLabels(
        svc: AccessibilityService,
        planName: String,
    ): Set<String> {
        var tree = nodesOfAllWindows(svc)
        if (!isOpenFolderSheet(tree, planName)) {
            val folder = findFolderOnWorkspace(svc, planName, "folderMemberLabels")
                ?: return emptySet()
            dismissShade(svc)
            val opened = click(folder)
            if (!opened || !isOpenFolderSheet(nodesOfAllWindows(svc), planName)) {
                val at = center(folder)
                if (at != null) tap(svc, at.first, at.second)
            }
            delay(SETTLE_MS)
            tree = nodesOfAllWindows(svc)
        }
        val labels = memberLabelsFromOpenSheet(tree, planName)
        val dumpPkgs = tree.mapNotNull { it.packageName?.toString() }.distinct()
        Log.i(
            TAG,
            "mergeInto: open $planName members=$labels sheet=${isOpenFolderSheet(tree, planName)} " +
                "dumpPkgs=$dumpPkgs",
        )
        ensureFolderClosed(svc)
        return labels
    }

    private fun memberLabelsFromOpenSheet(
        tree: List<AccessibilityNodeInfo>,
        planName: String,
    ): Set<String> {
        val content = tree.firstOrNull { NodeMatch.isFolderContent(it.viewIdResourceName) }
        val contentBounds = Rect()
        content?.getBoundsInScreen(contentBounds)
        val field = tree.firstOrNull { isSheetNameField(it, planName) }
        val fieldBounds = Rect()
        field?.getBoundsInScreen(fieldBounds)
        return tree.mapNotNull { node ->
            if (isNameFieldNode(node)) return@mapNotNull null
            val pkg = node.packageName?.toString()
            if (NodeMatch.isImePackage(pkg)) return@mapNotNull null
            if (NodeMatch.isOverlayChromePackage(pkg)) return@mapNotNull null
            if (pkg != null && !NodeMatch.isLauncherPackage(pkg)) return@mapNotNull null
            val r = Rect()
            node.getBoundsInScreen(r)
            val inContent = contentBounds.width() > 0 &&
                contentBounds.contains(r.centerX(), r.centerY())
            val nearName = fieldBounds.height() > 0 &&
                r.centerY() < fieldBounds.top &&
                r.centerY() > fieldBounds.top - 500 &&
                r.centerX() in (fieldBounds.left - 80)..(fieldBounds.right + 80)
            if (!inContent && !nearName) return@mapNotNull null
            NodeMatch.folderContentLabel(nodeText(node), nodeDesc(node), planName)
        }.toSet()
    }

    private fun isSheetNameField(node: AccessibilityNodeInfo, planName: String): Boolean =
        isNameFieldNode(node) ||
            NodeMatch.isFolderNameEdit(
                className = node.className?.toString(),
                resourceId = node.viewIdResourceName,
                text = nodeText(node),
                hint = node.hintText?.toString(),
                editable = node.isEditable,
                planName = planName,
            )

    private fun isOpenFolderSheet(
        tree: List<AccessibilityNodeInfo>,
        planName: String,
    ): Boolean {
        val launcherPresent = tree.any { NodeMatch.isLauncherPackage(it.packageName?.toString()) }
        return tree.any { node ->
            val pkg = node.packageName?.toString()
            if (!NodeMatch.keepDumpWindowForLauncherRead(pkg, launcherPresent)) return@any false
            NodeMatch.isFolderContent(node.viewIdResourceName) || isSheetNameField(node, planName)
        }
    }

    private suspend fun ensureFolderClosed(svc: AccessibilityService) {
        repeat(4) {
            val tree = nodesOfAllWindows(svc)
            if (tree.none { NodeMatch.isFolderContent(it.viewIdResourceName) } &&
                tree.none(::isNameFieldNode)
            ) return
            closeOpenFolder(svc, tree)
            delay(SETTLE_MS)
        }
        if (nodesOfAllWindows(svc).any { NodeMatch.isFolderContent(it.viewIdResourceName) } ||
            nodesOfAllWindows(svc).any(::isNameFieldNode)
        ) {
            svc.performGlobalAction(AccessibilityService.GLOBAL_ACTION_HOME)
            delay(SETTLE_MS)
        }
    }

    private suspend fun closeOpenFolder(
        svc: AccessibilityService,
        tree: List<AccessibilityNodeInfo>,
    ) {
        val field = tree.firstOrNull(::isNameFieldNode)
            ?: tree.firstOrNull { NodeMatch.isFolderContent(it.viewIdResourceName) }
            ?: return
        val rect = Rect()
        field.getBoundsInScreen(rect)
        val sheet = folderSheetBounds(tree, rect)
        val dm = svc.resources.displayMetrics
        val outside = NodeMatch.scrimTapOutsideSheet(
            sheetLeft = sheet.left,
            sheetTop = sheet.top,
            sheetRight = sheet.right,
            sheetBottom = sheet.bottom,
            screenWidth = dm.widthPixels,
            screenHeight = dm.heightPixels,
        )
        tap(svc, outside.first.toFloat(), outside.second.toFloat())
    }

    private fun drawerDropSpot(svc: AccessibilityService): Pair<Float, Float> {
        val dm = svc.resources.displayMetrics
        val spots = listOf(
            0.13f to 0.07f,
            0.28f to 0.07f,
            0.13f to 0.20f,
            0.28f to 0.20f,
        )
        val (nx, ny) = spots[parkIndex % spots.size]
        parkIndex++
        return dm.widthPixels * nx to dm.heightPixels * ny
    }

    /**
     * Pixel All Apps treats a still long-press as the shortcut menu, not a
     * workspace drag. Short pickup, then one upward drag off the sheet.
     */
    private suspend fun dragFromDrawer(
        svc: AccessibilityService,
        from: Pair<Float, Float>,
    ): Boolean {
        if (!canGesture(svc)) return false
        val dest = drawerDropSpot(svc)
        val pickupPath = Path().apply { moveTo(from.first, from.second) }
        val pickup = GestureDescription.StrokeDescription(pickupPath, 0, 150L, true)
        if (!dispatch(svc, pickup)) {
            Log.i(TAG, "dragFromDrawer: pickup failed from=$from")
            return false
        }
        if (!canGesture(svc)) return false
        val movePath = Path().apply {
            moveTo(from.first, from.second)
            lineTo(dest.first, dest.second)
        }
        val move = pickup.continueStroke(movePath, 0, 700L, true)
        if (!dispatch(svc, move)) {
            Log.i(TAG, "dragFromDrawer: move failed dest=$dest")
            return false
        }
        if (!canGesture(svc)) return false
        val dropPath = Path().apply { moveTo(dest.first, dest.second) }
        val drop = move.continueStroke(dropPath, 0, DROP_MS, false)
        val ok = dispatch(svc, drop)
        Log.i(TAG, "dragFromDrawer: from=$from dest=$dest -> $ok")
        return ok
    }

    private suspend fun dismissShade(svc: AccessibilityService) {
        svc.performGlobalAction(AccessibilityService.GLOBAL_ACTION_DISMISS_NOTIFICATION_SHADE)
        delay(150L)
        if (systemUiFocused(svc)) {
            svc.performGlobalAction(AccessibilityService.GLOBAL_ACTION_BACK)
            delay(150L)
            svc.performGlobalAction(AccessibilityService.GLOBAL_ACTION_HOME)
            delay(250L)
        }
    }

    private suspend fun createFolderByA11yMove(
        svc: AccessibilityService,
        from: AccessibilityNodeInfo,
        otherLabel: String,
    ): Boolean {
        val move = findLabeledAction(from, NodeMatch::isMoveItem)
        if (move == null) {
            Log.i(TAG, "a11yMove: no Move item for $otherLabel")
            return false
        }
        if (!from.performAction(move.id)) {
            Log.i(TAG, "a11yMove: Move item failed")
            return false
        }
        delay(SETTLE_MS)
        val drop = awaitMatchingNode(svc) { node ->
            NodeMatch.isCreateFolderWith(nodeText(node), otherLabel) ||
                NodeMatch.isCreateFolderWith(nodeDesc(node), otherLabel)
        }
        if (drop == null) {
            Log.i(TAG, "a11yMove: no Create folder with $otherLabel")
            svc.performGlobalAction(AccessibilityService.GLOBAL_ACTION_BACK)
            delay(200L)
            return false
        }
        val ok = click(drop) || drop.performAction(AccessibilityNodeInfo.ACTION_CLICK)
        Log.i(TAG, "a11yMove: Create folder with $otherLabel -> $ok")
        return ok
    }

    private suspend fun addToFolderByA11yMove(
        svc: AccessibilityService,
        from: AccessibilityNodeInfo,
        folderName: String,
    ): Boolean {
        val move = findLabeledAction(from, NodeMatch::isMoveItem)
        if (move == null) {
            Log.i(TAG, "addToFolder: no Move item for $folderName")
            return false
        }
        if (!from.performAction(move.id)) {
            Log.i(TAG, "addToFolder: Move item failed for $folderName")
            return false
        }
        delay(SETTLE_MS)
        val drop = awaitMatchingNode(svc) { node ->
            !isNameFieldNode(node) &&
                NodeMatch.isAddToFolderDrop(
                    nodeText(node),
                    nodeDesc(node),
                    folderName,
                    node.viewIdResourceName,
                )
        }
        if (drop == null) {
            val labeled = nodesOfAllWindows(svc).mapNotNull { node ->
                nodeText(node) ?: nodeDesc(node)
            }.distinct().take(24)
            Log.i(TAG, "addToFolder: no drop for $folderName items=$labeled")
            svc.performGlobalAction(AccessibilityService.GLOBAL_ACTION_BACK)
            delay(200L)
            return false
        }
        val ok = click(drop) || drop.performAction(AccessibilityNodeInfo.ACTION_CLICK)
        Log.i(TAG, "addToFolder: drop $folderName -> $ok")
        return ok
    }

    private suspend fun awaitMatchingNode(
        svc: AccessibilityService,
        pred: (AccessibilityNodeInfo) -> Boolean,
    ): AccessibilityNodeInfo? {
        repeat(MENU_POLLS) {
            delay(MENU_POLL_MS)
            val hit = nodesOfAllWindows(svc).firstOrNull { pred(it) && hasVisibleBounds(it) }
            if (hit != null) return hit
        }
        return nodesOfAllWindows(svc).firstOrNull { pred(it) && hasVisibleBounds(it) }
    }

    private suspend fun drag(
        svc: AccessibilityService,
        fromNode: AccessibilityNodeInfo,
        toNode: AccessibilityNodeInfo,
        dwellMs: Long,
    ): Boolean {
        if (!screenOn(svc)) return false
        dismissShade(svc)
        if (dragByA11yActions(fromNode, toNode)) return true
        val from = center(fromNode) ?: return false
        val to = center(toNode) ?: return false
        if (ShellInput.dragAndDrop(from.first, from.second, to.first, to.second, dwellMs + 600L)) {
            return true
        }
        return dragStroke(svc, from, to, dwellMs)
    }

    private suspend fun dragByA11yActions(
        fromNode: AccessibilityNodeInfo,
        toNode: AccessibilityNodeInfo,
    ): Boolean {
        val start = AccessibilityNodeInfo.AccessibilityAction.ACTION_DRAG_START
        val drop = AccessibilityNodeInfo.AccessibilityAction.ACTION_DRAG_DROP
        val cancel = AccessibilityNodeInfo.AccessibilityAction.ACTION_DRAG_CANCEL
        if (!fromNode.performAction(start.id)) return false
        delay(300L)
        val dropped = toNode.performAction(drop.id)
        if (!dropped) {
            fromNode.performAction(cancel.id)
        }
        Log.i(TAG, "drag: ACTION_DRAG_START/DROP -> $dropped")
        return dropped
    }

    /**
     * One continuous stroke. Pixel workspace icons ignore this (returns true
     * without pickup); kept as last resort. startDelay is not a hold.
     */
    private suspend fun dragStroke(
        svc: AccessibilityService,
        from: Pair<Float, Float>,
        to: Pair<Float, Float>,
        dwellMs: Long,
    ): Boolean {
        if (!screenOn(svc)) return false
        val path = Path().apply {
            moveTo(from.first, from.second)
            lineTo(to.first, to.second)
        }
        val duration = (600L + dwellMs).coerceAtLeast(1_000L)
        val stroke = GestureDescription.StrokeDescription(path, 0L, duration)
        val ok = dispatch(svc, stroke)
        Log.i(TAG, "drag: stroke from=$from dest=$to dwell=$dwellMs -> $ok")
        return ok
    }

    private suspend fun tap(svc: AccessibilityService, x: Float, y: Float): Boolean {
        if (!canGesture(svc)) return false
        val path = Path().apply { moveTo(x, y) }
        val stroke = GestureDescription.StrokeDescription(path, 0, TAP_MS)
        return dispatch(svc, stroke)
    }

    private suspend fun longPress(svc: AccessibilityService, at: Pair<Float, Float>): Boolean {
        if (!canGesture(svc)) return false
        val path = Path().apply { moveTo(at.first, at.second) }
        val stroke = GestureDescription.StrokeDescription(path, 0, PICKUP_MS)
        return dispatch(svc, stroke)
    }

    private suspend fun swipe(
        svc: AccessibilityService,
        from: Pair<Float, Float>,
        to: Pair<Float, Float>,
    ): Boolean {
        if (!canGesture(svc)) return false
        val path = Path().apply {
            moveTo(from.first, from.second)
            lineTo(to.first, to.second)
        }
        val stroke = GestureDescription.StrokeDescription(path, 0, SWIPE_MS)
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
        private const val TAG = "StowApply"
        private const val SETTLE_MS = 400L
        private const val DRAWER_SETTLE_MS = 500L
        private const val PARK_SETTLE_MS = 800L
        private const val WORKSPACE_POLL_MS = 200L
        private const val WORKSPACE_POLLS = 15
        private const val ALREADY_ON_HOME_POLLS = 3
        private const val PARK_VERIFY_POLL_MS = 350L
        private const val PARK_VERIFY_POLLS = 24
        private const val PICKUP_MS = 500L
        private const val MOVE_MS = 350L
        private const val DROP_MS = 80L
        private const val TAP_MS = 50L
        private const val SWIPE_MS = 350L
        private const val GESTURE_TIMEOUT_MS = 5_000L
        private const val LAUNCHER_POLL_MS = 150L
        private const val LAUNCHER_WAIT_POLLS = 20
        private const val MENU_POLL_MS = 150L
        private const val MENU_POLLS = 8
        private const val FOLDER_NEAR_PX = 320f
        private const val FOLDER_SETTLE_MS = 800L
        private const val CREATED_FOLDER_POLL_MS = 350L
        private const val CREATED_FOLDER_POLLS = 10
        private const val MAX_WORKSPACE_PAGES = 6
        private val manageAppsLabels = listOf("Manage apps", "Add apps")
        private val allAppsLabels = listOf("All apps", "Apps")

        private fun nodesOf(svc: AccessibilityService): List<AccessibilityNodeInfo>? {
            val roots = dumpRoots(svc)
            val root = roots.firstOrNull {
                NodeMatch.isLauncherPackage(it.packageName?.toString())
            } ?: roots.firstOrNull() ?: return null
            return collect(root)
        }

        /**
         * Prefer Pixel Launcher (and IME) windows. Stow Confirm
         * over an open folder sheet is window-blind if we dump
         * `rootInActiveWindow` only.
         */
        private fun dumpRoots(svc: AccessibilityService): List<AccessibilityNodeInfo> {
            val seen = HashSet<Int>()
            val offered = mutableListOf<AccessibilityNodeInfo>()
            fun offer(root: AccessibilityNodeInfo?) {
                if (root == null) return
                if (!seen.add(System.identityHashCode(root))) return
                offered += root
            }
            offer(svc.rootInActiveWindow)
            svc.windows?.forEach { offer(it.root) }
            val hasLauncher = offered.any {
                NodeMatch.isLauncherPackage(it.packageName?.toString())
            }
            return offered.filter {
                NodeMatch.keepDumpWindowForLauncherRead(
                    it.packageName?.toString(),
                    hasLauncher,
                )
            }
        }

        private fun workspaceNodes(svc: AccessibilityService): List<AccessibilityNodeInfo> =
            workspaceInfos(svc).map { it.node }

        private data class NodeInfo(
            val node: AccessibilityNodeInfo,
            val ancestorIds: List<String>,
        )

        /**
         * Walk from the root so workspace/hotseat ids are on the path.
         * `parent.viewIdResourceName` is empty on Pixel 17.
         */
        private fun collectInfo(node: AccessibilityNodeInfo): List<NodeInfo> {
            val out = mutableListOf<NodeInfo>()
            fun walk(n: AccessibilityNodeInfo, ids: List<String>) {
                val id = n.viewIdResourceName
                val next = if (id.isNullOrEmpty()) ids else ids + id
                out += NodeInfo(n, next)
                for (i in 0 until n.childCount) {
                    walk(n.getChild(i) ?: continue, next)
                }
            }
            walk(node, emptyList())
            return out
        }

        private fun collect(node: AccessibilityNodeInfo): List<AccessibilityNodeInfo> =
            collectInfo(node).map { it.node }

        private fun workspaceInfos(svc: AccessibilityService): List<NodeInfo> {
            val out = mutableListOf<NodeInfo>()
            val seen = HashSet<Int>()
            for (root in dumpRoots(svc)) {
                if (!seen.add(System.identityHashCode(root))) continue
                out += collectInfo(root)
            }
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
            NodeMatch.isFolderNameField(node.viewIdResourceName) ||
                NodeMatch.isNameField(nodeText(node), node.hintText?.toString())

        private fun isManageAppsNode(node: AccessibilityNodeInfo): Boolean {
            val t = nodeText(node)
            val d = nodeDesc(node)
            return t in manageAppsLabels || d in manageAppsLabels
        }

        private fun isAllAppsNode(node: AccessibilityNodeInfo): Boolean {
            val t = nodeText(node)
            val d = nodeDesc(node)
            return t in allAppsLabels || d in allAppsLabels
        }

        private fun isDrawerSearchNode(node: AccessibilityNodeInfo): Boolean {
            val id = node.viewIdResourceName.orEmpty()
            val editable = node.isEditable ||
                node.className?.toString().orEmpty().contains("EditText")
            if (editable && id.endsWith(":id/input")) return true
            if (!editable) return false
            return NodeMatch.isDrawerSearch(
                nodeText(node),
                nodeDesc(node),
                node.hintText?.toString(),
            )
        }

        private fun isAzIndexNode(node: AccessibilityNodeInfo): Boolean =
            NodeMatch.isAzIndex(nodeText(node))

        private fun isAddToHomeNode(node: AccessibilityNodeInfo): Boolean =
            NodeMatch.isAddToHome(nodeText(node), nodeDesc(node))

        private fun findAddToHomeMenuItem(
            nodes: List<AccessibilityNodeInfo>,
        ): AccessibilityNodeInfo? {
            val matches = nodes.filter { node ->
                isAddToHomeMenuItem(node) && hasVisibleBounds(node)
            }
            if (matches.isEmpty()) return null
            return matches.firstOrNull { node ->
                NodeMatch.isSystemShortcut(node.viewIdResourceName) ||
                    ancestorIds(node).any(NodeMatch::isSystemShortcut)
            } ?: matches.firstOrNull()
        }

        private fun isAddToHomeMenuItem(node: AccessibilityNodeInfo): Boolean {
            if (NodeMatch.isDeepShortcutPin(node.viewIdResourceName)) return false
            return isAddToHomeNode(node)
        }

        private fun nodesOfAllWindows(svc: AccessibilityService): List<AccessibilityNodeInfo> {
            val out = mutableListOf<AccessibilityNodeInfo>()
            val seen = HashSet<Int>()
            for (root in dumpRoots(svc)) {
                if (!seen.add(System.identityHashCode(root))) continue
                out += collect(root)
            }
            return out
        }

        private fun logVisibleMenu(svc: AccessibilityService, label: String) {
            val nodes = nodesOfAllWindows(svc)
            val popup = nodes.any { NodeMatch.isPopupContainer(it.viewIdResourceName) }
            val labeled = nodes.mapNotNull { node ->
                val t = nodeText(node) ?: nodeDesc(node) ?: return@mapNotNull null
                t.takeIf { it.isNotBlank() }
            }.distinct()
            Log.i(TAG, "parkFromDrawer: no Add to home for $label popup=$popup items=$labeled")
        }

        private fun named(node: AccessibilityNodeInfo, name: String): Boolean =
            nodeText(node).equals(name, ignoreCase = true) ||
                nodeDesc(node).equals(name, ignoreCase = true)

        private fun isFolderNode(node: AccessibilityNodeInfo, name: String): Boolean {
            if (isNameFieldNode(node)) return false
            val cls = node.className?.toString().orEmpty()
            if (cls.contains("EditText")) return false
            return named(node, name) || NodeMatch.isNamedFolder(nodeDesc(node), name)
        }

        private fun isGenericFolderNode(node: AccessibilityNodeInfo): Boolean {
            if (isNameFieldNode(node)) return false
            val cls = node.className?.toString().orEmpty()
            if (cls.contains("EditText")) return false
            return NodeMatch.isGenericFolder(nodeText(node), nodeDesc(node))
        }

        private fun findFolder(
            nodes: List<AccessibilityNodeInfo>,
            planName: String,
            screenHeight: Int = 0,
        ): AccessibilityNodeInfo? {
            val hits = nodes.filter { node ->
                isFolderNode(node, planName) &&
                    hasVisibleBounds(node) &&
                    !NodeMatch.isIgnoredLauncherReadPackage(node.packageName?.toString())
            }
            if (hits.isEmpty()) return null
            if (screenHeight <= 0) return hits.firstOrNull()
            return hits.firstOrNull { node ->
                val r = Rect()
                node.getBoundsInScreen(r)
                !NodeMatch.isDockBand(r.bottom, screenHeight)
            }
        }

        private fun folderSignature(node: AccessibilityNodeInfo): String {
            val r = Rect()
            node.getBoundsInScreen(r)
            return "${nodeDesc(node).orEmpty()}|${nodeText(node).orEmpty()}|$r"
        }

        private fun folderSignatures(svc: AccessibilityService): Set<String> =
            workspaceNodes(svc).filter { isGenericFolderNode(it) && hasVisibleBounds(it) }
                .map(::folderSignature)
                .toSet()

        private fun findNewFolder(
            nodes: List<AccessibilityNodeInfo>,
            before: Set<String>,
            screenHeight: Int,
        ): AccessibilityNodeInfo? {
            return nodes.mapNotNull { node ->
                if (!isGenericFolderNode(node) || !hasVisibleBounds(node)) return@mapNotNull null
                if (folderSignature(node) in before) return@mapNotNull null
                val r = Rect()
                node.getBoundsInScreen(r)
                val rank = NodeMatch.createdWorkspaceFolderRank(
                    desc = nodeDesc(node),
                    text = nodeText(node),
                    bottom = r.bottom,
                    screenHeight = screenHeight,
                ) ?: return@mapNotNull null
                node to rank
            }.minByOrNull { it.second }?.first
        }

        private fun findFolderNear(
            nodes: List<AccessibilityNodeInfo>,
            drop: Pair<Float, Float>,
            screenHeight: Int = 0,
        ): AccessibilityNodeInfo? {
            val folders = nodes.filter { node ->
                if (!isGenericFolderNode(node) || !hasVisibleBounds(node)) return@filter false
                if (screenHeight <= 0) return@filter true
                val r = Rect()
                node.getBoundsInScreen(r)
                !NodeMatch.isDockBand(r.bottom, screenHeight)
            }
            return folders.minByOrNull { node ->
                val c = center(node) ?: return@minByOrNull Float.MAX_VALUE
                val dx = c.first - drop.first
                val dy = c.second - drop.second
                dx * dx + dy * dy
            }?.takeIf { node ->
                val c = center(node) ?: return@takeIf false
                val dx = c.first - drop.first
                val dy = c.second - drop.second
                dx * dx + dy * dy < FOLDER_NEAR_PX * FOLDER_NEAR_PX
            }
        }

        private fun findCheckable(
            nodes: List<AccessibilityNodeInfo>,
            label: String,
        ): AccessibilityNodeInfo? =
            nodes.firstOrNull { it.isCheckable && (nodeText(it) == label || nodeDesc(it) == label) }

        private fun isDrawerResultIcon(node: AccessibilityNodeInfo): Boolean {
            if (!hasVisibleBounds(node)) return false
            if (node.isEditable) return false
            val cls = node.className?.toString().orEmpty()
            if (cls.contains("EditText")) return false
            if (isDrawerSearchNode(node)) return false
            if (isNameFieldNode(node)) return false
            return true
        }

        private fun findIcon(
            nodes: List<AccessibilityNodeInfo>,
            label: String,
            excluding: AccessibilityNodeInfo? = null,
        ): AccessibilityNodeInfo? =
            nodes.firstOrNull { node ->
                node !== excluding &&
                    (nodeText(node) == label || nodeDesc(node) == label) &&
                    isDrawerResultIcon(node)
            }

        private fun findWorkspaceIcon(
            infos: List<NodeInfo>,
            label: String,
            excluding: AccessibilityNodeInfo? = null,
            allAppsClosed: Boolean = false,
            skipDock: Boolean = false,
            screenHeight: Int = 0,
            screenWidth: Int = 0,
        ): AccessibilityNodeInfo? =
            infos.firstOrNull { info ->
                val node = info.node
                if (node === excluding) return@firstOrNull false
                if (nodeText(node) != label && nodeDesc(node) != label) return@firstOrNull false
                if (!hasVisibleBounds(node)) return@firstOrNull false
                if (!NodeMatch.isParkedOnWorkspace(info.ancestorIds, allAppsClosed)) {
                    return@firstOrNull false
                }
                val r = Rect()
                node.getBoundsInScreen(r)
                if (skipDock && screenHeight > 0 && NodeMatch.isDockBand(r.bottom, screenHeight)) {
                    return@firstOrNull false
                }
                if (!NodeMatch.isWorkspaceAppIcon(
                        width = r.width(),
                        height = r.height(),
                        screenWidth = screenWidth,
                        screenHeight = screenHeight,
                        ancestorIds = info.ancestorIds,
                        resourceId = node.viewIdResourceName,
                        className = node.className?.toString(),
                        text = nodeText(node),
                        desc = nodeDesc(node),
                    )
                ) {
                    return@firstOrNull false
                }
                true
            }?.node

        private fun ancestorIds(node: AccessibilityNodeInfo): List<String> {
            val ids = mutableListOf<String>()
            var n: AccessibilityNodeInfo? = node
            while (n != null) {
                n.viewIdResourceName?.let { ids += it }
                n = n.parent
            }
            return ids
        }

        private fun performAddToWorkspace(node: AccessibilityNodeInfo): Boolean {
            var n: AccessibilityNodeInfo? = node
            var depth = 0
            while (n != null && depth < 4) {
                val action = n.actionList.firstOrNull { action ->
                    NodeMatch.isAddToHome(action.label?.toString(), null)
                }
                if (action != null) {
                    return n.performAction(action.id)
                }
                n = n.parent
                depth++
            }
            return false
        }

        private fun longClickNode(node: AccessibilityNodeInfo): Boolean {
            if (node.performAction(AccessibilityNodeInfo.ACTION_LONG_CLICK)) return true
            var parent = node.parent
            while (parent != null) {
                if (parent.performAction(AccessibilityNodeInfo.ACTION_LONG_CLICK)) return true
                parent = parent.parent
            }
            return false
        }

        private fun findLabeledAction(
            node: AccessibilityNodeInfo,
            pred: (String?) -> Boolean,
        ): AccessibilityNodeInfo.AccessibilityAction? {
            var n: AccessibilityNodeInfo? = node
            var depth = 0
            while (n != null && depth < 4) {
                val action = n.actionList.firstOrNull { pred(it.label?.toString()) }
                if (action != null) return action
                n = n.parent
                depth++
            }
            return null
        }

        private fun logActions(node: AccessibilityNodeInfo, label: String) {
            var n: AccessibilityNodeInfo? = node
            var depth = 0
            while (n != null && depth < 4) {
                val actions = n.actionList.joinToString { "${it.id}:${it.label}" }
                Log.i(TAG, "actions[$depth] $label $actions")
                n = n.parent
                depth++
            }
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
