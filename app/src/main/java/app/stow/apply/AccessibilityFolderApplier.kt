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
            var pairApps = listOf(pair.appA, pair.appB)
            val from = center(pair.nodeA) ?: return@withContext false
            val to = center(pair.nodeB) ?: return@withContext false
            dismissShade(svc)
            val labelA = nodeText(pair.nodeA) ?: nodeDesc(pair.nodeA) ?: labelOf(pair.appA)
            val labelB = nodeText(pair.nodeB) ?: nodeDesc(pair.nodeB) ?: labelOf(pair.appB)
            logActions(pair.nodeA, "workspace:$labelA")
            logActions(pair.nodeB, "workspace:$labelB")
            Log.i(TAG, "gestureFallback: pair $from -> $to focused=${focusedPackage(svc)}")
            val folded = createFolderByA11yMove(svc, pair.nodeA, labelB) ||
                createFolderByA11yMove(svc, pair.nodeB, labelA)
            if (!folded) {
                if (!drag(svc, pair.nodeA, pair.nodeB, MustangProfile.hoverDwellMs)) {
                    Log.i(TAG, "gestureFallback: drag failed, retry")
                    svc.performGlobalAction(AccessibilityService.GLOBAL_ACTION_BACK)
                    delay(250L)
                    svc.performGlobalAction(AccessibilityService.GLOBAL_ACTION_HOME)
                    delay(400L)
                    dismissShade(svc)
                    val retryPair = ensureTwoWorkspaceIcons(svc, apps) ?: return@withContext false
                    pairApps = listOf(retryPair.appA, retryPair.appB)
                    if (!drag(svc, retryPair.nodeA, retryPair.nodeB, MustangProfile.hoverDwellMs)) {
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
            if (!ensureWorkspace(svc)) return@withContext false
            // The pair may be any two plan apps (dock/park/spacing skips), so
            // "remaining" is the plan minus the pair, never apps.drop(2).
            val remaining = apps.filter { it !in pairApps }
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
            // Manage apps may have added a subset before failing; do not
            // park duplicates for apps that are already inside now.
            val inFolder = folderMemberLabels(svc, planName)
            val stillMissing = missing.filter { labelOf(it) !in inFolder }
            var added = 0
            var skipped = 0
            for (app in stillMissing) {
                if (dragAppIntoFolder(svc, planName, app)) {
                    added++
                } else {
                    skipped++
                    Log.i(TAG, "mergeInto: skip ${labelOf(app)}")
                }
            }
            Log.i(TAG, "mergeInto: added=$added skipped=$skipped")
            if (!sweepParkedIcons(svc, planName, missing)) return@withContext false
            return@withContext folderNamed(svc, planName)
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

    private data class CreatePair(
        val nodeA: AccessibilityNodeInfo,
        val nodeB: AccessibilityNodeInfo,
        val appA: ComponentRef,
        val appB: ComponentRef,
    )

    private suspend fun ensureTwoWorkspaceIcons(
        svc: AccessibilityService,
        apps: List<ComponentRef>,
    ): CreatePair? {
        val found = mutableListOf<Pair<AccessibilityNodeInfo, ComponentRef>>()
        val used = mutableSetOf<String>()
        for (app in apps) {
            if (found.size >= 2) break
            if (!ensureWorkspace(svc)) return null
            val label = labelOf(app)
            if (!used.add(label)) continue
            val h = svc.resources.displayMetrics.heightPixels
            val tree = workspaceInfos(svc)
            val existing = findWorkspaceIcon(
                tree,
                label,
                excluding = found.getOrNull(0)?.first,
                allAppsClosed = true,
                skipDock = true,
                screenHeight = h,
            )
            if (existing != null) {
                if (farFromFound(found, existing)) {
                    found += existing to app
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
                excluding = found.getOrNull(0)?.first,
                allAppsClosed = true,
                skipDock = true,
                screenHeight = h,
            )
            if (parked != null && farFromFound(found, parked)) {
                found += parked to app
            } else {
                Log.i(TAG, "ensureTwo: skip $label not on workspace after park")
            }
        }
        if (found.size < 2) {
            Log.i(TAG, "ensureTwo: only ${found.size} workspace icons")
            return null
        }
        return CreatePair(
            nodeA = found[0].first,
            nodeB = found[1].first,
            appA = found[0].second,
            appB = found[1].second,
        )
    }

    private fun farFromFound(
        found: List<Pair<AccessibilityNodeInfo, ComponentRef>>,
        candidate: AccessibilityNodeInfo,
    ): Boolean {
        val c = center(candidate) ?: return false
        return found.all { (other, _) ->
            val o = center(other) ?: return@all false
            NodeMatch.iconsFarEnough(c.first, c.second, o.first, o.second)
        }
    }

    private suspend fun parkFromDrawer(svc: AccessibilityService, app: ComponentRef): Boolean {
        val label = labelOf(app)
        dismissShade(svc)
        if (!ensureWorkspace(svc)) return false
        if (awaitIconOnWorkspace(svc, label, ALREADY_ON_HOME_POLLS)) {
            Log.i(TAG, "parkFromDrawer: $label already on workspace")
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
        // All Apps stays up after Add to home; shade can also steal focus.
        svc.performGlobalAction(AccessibilityService.GLOBAL_ACTION_HOME)
        delay(200L)
        svc.performGlobalAction(AccessibilityService.GLOBAL_ACTION_BACK)
        svc.performGlobalAction(AccessibilityService.GLOBAL_ACTION_HOME)
        val ready = withTimeoutOrNull(8_000L) { awaitHomeWithoutAllApps(svc) }
        if (ready != true) {
            Log.i(TAG, "parkFromDrawer: home not ready after add $label")
            return false
        }
        delay(WORKSPACE_SETTLE_MS)
        val onHome = awaitIconOnWorkspace(svc, label, WORKSPACE_POLLS)
        if (!onHome) logWorkspaceMiss(svc, label)
        return onHome
    }

    private suspend fun awaitHomeWithoutAllApps(svc: AccessibilityService): Boolean {
        repeat(HOME_POLLS) {
            delay(HOME_POLL_MS)
            if (launcherInFront(svc) && !drawerOpen(svc)) return true
            svc.performGlobalAction(AccessibilityService.GLOBAL_ACTION_HOME)
            if (!launcherInFront(svc)) {
                svc.performGlobalAction(AccessibilityService.GLOBAL_ACTION_BACK)
            }
        }
        return ensureWorkspace(svc)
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
        val h = svc.resources.displayMetrics.heightPixels
        val folder = findFolder(nodesOf(svc).orEmpty(), planName, h) ?: return false
        if (!click(folder)) return false
        delay(SETTLE_MS)
        return addRemaining(svc, planName, apps, allowDragFallback = false)
    }

    private suspend fun dragAppIntoFolder(
        svc: AccessibilityService,
        planName: String,
        app: ComponentRef,
    ): Boolean {
        var infos = workspaceInfos(svc)
        val h = svc.resources.displayMetrics.heightPixels
        var folder = findFolder(infos.map { it.node }, planName, h) ?: return false
        var icon = findWorkspaceIcon(infos, labelOf(app), excluding = folder, allAppsClosed = true)
        if (icon == null) {
            if (!parkFromDrawer(svc, app)) return false
            if (!ensureWorkspace(svc)) return false
            infos = workspaceInfos(svc)
            folder = findFolder(infos.map { it.node }, planName, h) ?: return false
            icon = findWorkspaceIcon(infos, labelOf(app), excluding = folder, allAppsClosed = true) ?: return false
        }
        val label = labelOf(app)
        val added = addToFolderByA11yMove(svc, icon, planName)
        delay(SETTLE_MS)
        val stillParked = iconOnWorkspace(svc, label)
        if (added && !stillParked) return true
        Log.i(TAG, "dragAppIntoFolder: a11y add=$added stillParked=$stillParked for $label")
        return false
    }

    /**
     * The a11y tree right after a CREATE drop can be stripped down to the
     * dock for a moment (Google 71 saw `now=` with only dock Tools/AI Box).
     * Poll for the new folder instead of failing on the first read, and
     * rename through an already-open sheet if Pixel auto-opened it.
     */
    private suspend fun nameCreatedFolder(
        svc: AccessibilityService,
        planName: String,
        beforeFolders: Set<String>,
        anchors: List<Pair<Float, Float>>,
    ): Boolean {
        if (folderNamed(svc, planName)) return true
        val h = svc.resources.displayMetrics.heightPixels
        var created: AccessibilityNodeInfo? = null
        var sheetOpen = false
        var attempt = 0
        while (created == null && !sheetOpen && attempt < NEW_FOLDER_POLLS) {
            delay(SETTLE_MS)
            if (folderNamed(svc, planName)) return true
            val nodes = workspaceNodes(svc)
            if (nodes.any(::isNameFieldNode)) {
                sheetOpen = true
                break
            }
            created = findNewFolder(nodes, beforeFolders, h)
                ?: anchors.firstNotNullOfOrNull { findFolderNear(nodes, it, h) }
            if (created == null) {
                Log.i(TAG, "nameCreatedFolder: no new folder attempt=$attempt now=${folderSignatures(svc)}")
            }
            attempt++
        }
        if (!sheetOpen && created == null) {
            Log.i(TAG, "nameCreatedFolder: no new folder before=$beforeFolders now=${folderSignatures(svc)}")
            return false
        }
        if (!sheetOpen) {
            val target = created ?: return false
            Log.i(TAG, "nameCreatedFolder: renaming ${nodeDesc(target) ?: nodeText(target)} to $planName")
            if (!click(target)) return false
            delay(SETTLE_MS)
        }
        if (!canGesture(svc)) return false
        var tree = nodesOf(svc) ?: return false
        if (tree.none(::isNameFieldNode)) {
            val title = findFolder(tree, planName) ?: created
            if (title != null && !isNameFieldNode(title)) click(title)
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
        var leftovers = remaining
        if (manage != null) {
            val checked = checklistApps(svc, manage, remaining)
            if (checked != null) {
                leftovers = remaining.filter { labelOf(it) !in checked }
                if (leftovers.isEmpty()) return true
                Log.i(TAG, "addRemaining: checklist missed ${leftovers.map(labelOf)}")
            }
        }
        if (!allowDragFallback) return false
        if (!ensureWorkspace(svc)) return false
        var added = 0
        var skipped = 0
        for (app in leftovers) {
            if (dragAppIntoFolder(svc, planName, app)) {
                added++
            } else {
                skipped++
                Log.i(TAG, "addRemaining: skip ${labelOf(app)}")
            }
        }
        Log.i(TAG, "addRemaining: added=$added skipped=$skipped folder=${folderNamed(svc, planName)}")
        return folderNamed(svc, planName)
    }

    /**
     * Check every findable app in the Manage apps sheet and commit with Add.
     * Apps missing from the checklist are skipped, not fatal; the caller
     * drags the leftovers in. Returns null if the sheet itself failed.
     */
    private suspend fun checklistApps(
        svc: AccessibilityService,
        manage: AccessibilityNodeInfo,
        remaining: List<ComponentRef>,
    ): Set<String>? {
        if (!click(manage)) return null
        delay(SETTLE_MS)
        val checked = mutableSetOf<String>()
        for (app in remaining) {
            val label = labelOf(app)
            val tree = nodesOf(svc) ?: return null
            val checkable = findCheckable(tree, label)
            if (checkable == null) {
                Log.i(TAG, "checklistApps: no checkable for $label")
                continue
            }
            if (checkable.isChecked || click(checkable)) {
                checked += label
            } else {
                Log.i(TAG, "checklistApps: cannot check $label")
            }
        }
        val add = nodesOf(svc)?.firstOrNull(::isAddNode) ?: return null
        if (!click(add)) return null
        delay(SETTLE_MS)
        return checked
    }

    private suspend fun sweepParkedIcons(
        svc: AccessibilityService,
        planName: String,
        apps: List<ComponentRef>,
    ): Boolean {
        if (!ensureWorkspace(svc)) return false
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

    private fun iconOnWorkspace(svc: AccessibilityService, label: String): Boolean =
        findWorkspaceIcon(
            workspaceInfos(svc),
            label,
            allAppsClosed = !drawerOpen(svc),
        ) != null

    private fun folderVisible(svc: AccessibilityService, planName: String): Boolean {
        val h = svc.resources.displayMetrics.heightPixels
        return findFolder(workspaceNodes(svc), planName, h) != null
    }

    private fun folderNamed(svc: AccessibilityService, planName: String): Boolean {
        val h = svc.resources.displayMetrics.heightPixels
        return findFolder(workspaceNodes(svc), planName, h) != null
    }

    private suspend fun folderMemberLabels(
        svc: AccessibilityService,
        planName: String,
    ): Set<String> {
        var tree = nodesOfAllWindows(svc)
        if (!isOpenFolderSheet(tree, planName)) {
            val h = svc.resources.displayMetrics.heightPixels
            val folder = findFolder(workspaceNodes(svc), planName, h) ?: return emptySet()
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
        Log.i(TAG, "mergeInto: open $planName members=$labels sheet=${isOpenFolderSheet(tree, planName)}")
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
            if (NodeMatch.isImePackage(node.packageName?.toString())) return@mapNotNull null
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
    ): Boolean =
        tree.any { NodeMatch.isFolderContent(it.viewIdResourceName) } ||
            tree.any { isSheetNameField(it, planName) }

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
        private const val WORKSPACE_SETTLE_MS = 700L
        private const val WORKSPACE_POLL_MS = 200L
        private const val WORKSPACE_POLLS = 15
        private const val ALREADY_ON_HOME_POLLS = 3
        private const val HOME_POLL_MS = 150L
        private const val HOME_POLLS = 20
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
        private const val NEW_FOLDER_POLLS = 5
        private val manageAppsLabels = listOf("Manage apps", "Add apps")
        private val allAppsLabels = listOf("All apps", "Apps")

        private fun nodesOf(svc: AccessibilityService): List<AccessibilityNodeInfo>? {
            val root = svc.rootInActiveWindow ?: return null
            return collect(root)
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
            fun addTree(root: AccessibilityNodeInfo?) {
                if (root == null) return
                if (!seen.add(System.identityHashCode(root))) return
                out += collectInfo(root)
            }
            addTree(svc.rootInActiveWindow)
            svc.windows?.forEach { addTree(it.root) }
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
            fun addTree(root: AccessibilityNodeInfo?) {
                if (root == null) return
                if (!seen.add(System.identityHashCode(root))) return
                out += collect(root)
            }
            addTree(svc.rootInActiveWindow)
            svc.windows?.forEach { addTree(it.root) }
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
            val hits = nodes.filter { isFolderNode(it, planName) && hasVisibleBounds(it) }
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

        private fun inDockBand(node: AccessibilityNodeInfo, screenHeight: Int): Boolean {
            if (screenHeight <= 0) return false
            val r = Rect()
            node.getBoundsInScreen(r)
            return NodeMatch.isDockBand(r.bottom, screenHeight)
        }

        /** Dock folders are never rename targets; a plan folder lives on the workspace. */
        private fun findNewFolder(
            nodes: List<AccessibilityNodeInfo>,
            before: Set<String>,
            screenHeight: Int = 0,
        ): AccessibilityNodeInfo? {
            val created = nodes.filter { node ->
                isGenericFolderNode(node) &&
                    hasVisibleBounds(node) &&
                    !inDockBand(node, screenHeight) &&
                    folderSignature(node) !in before
            }
            return created.minByOrNull { node ->
                val d = nodeDesc(node).orEmpty().lowercase()
                when {
                    "2 items" in d -> 0
                    "unnamed" in d -> 1
                    else -> 2
                }
            }
        }

        private fun findFolderNear(
            nodes: List<AccessibilityNodeInfo>,
            drop: Pair<Float, Float>,
            screenHeight: Int = 0,
        ): AccessibilityNodeInfo? {
            val folders = nodes.filter {
                isGenericFolderNode(it) && hasVisibleBounds(it) && !inDockBand(it, screenHeight)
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
        ): AccessibilityNodeInfo? =
            infos.firstOrNull { info ->
                val node = info.node
                if (node === excluding) return@firstOrNull false
                if (nodeText(node) != label && nodeDesc(node) != label) return@firstOrNull false
                if (!hasVisibleBounds(node)) return@firstOrNull false
                if (!NodeMatch.isParkedOnWorkspace(info.ancestorIds, allAppsClosed)) {
                    return@firstOrNull false
                }
                if (skipDock && screenHeight > 0) {
                    val r = Rect()
                    node.getBoundsInScreen(r)
                    if (NodeMatch.isDockBand(r.bottom, screenHeight)) return@firstOrNull false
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
