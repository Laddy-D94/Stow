package app.stow.ui

import android.content.Context
import android.content.Intent
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import app.stow.MainActivity
import app.stow.a11y.StowApplyService
import app.stow.apply.AccessibilityFolderApplier
import app.stow.apply.ApplyCopy
import app.stow.apply.ApplyNotification
import app.stow.apply.ApplyQueue
import app.stow.apply.ApplySession
import app.stow.apply.QueueResult
import app.stow.model.ComponentRef
import app.stow.model.FolderPlan
import app.stow.model.LaunchableApp
import app.stow.model.MergePolicy
import app.stow.model.TemplateId
import app.stow.model.WorkspaceFolder
import app.stow.model.WorkspaceSnapshot
import app.stow.workspace.LabelPackages
import app.stow.persist.PlanStore
import app.stow.planner.AppFilter
import app.stow.planner.AppQuery
import app.stow.planner.DeviceFacts
import app.stow.planner.DeviceProfile
import app.stow.planner.EditorReducer
import app.stow.planner.ReviewModel
import app.stow.planner.ReviewPrep
import app.stow.planner.TemplateDefinition
import app.stow.planner.TemplateMatcher
import app.stow.planner.Templates
import app.stow.planner.PlanValidator
import app.stow.privilege.PrivilegeSnapshot
import java.util.UUID
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

enum class Screen { Home, Editor, Review }

data class StowUiState(
    val screen: Screen = Screen.Home,
    val plans: List<FolderPlan> = emptyList(),
    val catalog: List<LaunchableApp> = emptyList(),
    val editor: FolderPlan? = null,
    val query: String = "",
    val filter: AppFilter = AppFilter.ALL,
    val selected: Set<ComponentRef> = emptySet(),
    val queueIds: List<String> = emptyList(),
    val review: ReviewModel? = null,
    val privileges: PrivilegeSnapshot = PrivilegeSnapshot(false, false, false),
    val canApply: Boolean = false,
    val nameError: Boolean = false,
    val templates: List<TemplateDefinition> = emptyList(),
    val snapshotVerified: Boolean = false,
    val applyTarget: Boolean = false,
    val pendingApply: Boolean = false,
    val overlayText: String? = null,
    val applyResult: QueueResult? = null,
)

class StowViewModel(
    private val store: PlanStore,
    private val matcher: TemplateMatcher,
    private val installedProvider: (Set<String>) -> List<LaunchableApp>,
    private val snapshotProvider: suspend () -> WorkspaceSnapshot?,
    private val factsProvider: () -> DeviceFacts,
    private val privilegeProvider: () -> PrivilegeSnapshot,
    private val appContext: Context,
) : ViewModel() {
    private val _ui = MutableStateFlow(StowUiState())
    val ui: StateFlow<StowUiState> = _ui.asStateFlow()

    private var snapshot: WorkspaceSnapshot? = null
    private var pendingPlanId: String? = null
    private var applyQueue: ApplyQueue? = null

    init {
        viewModelScope.launch {
            val plans = store.load()
            val privileges = privilegeProvider()
            val facts = factsProvider()
            snapshot = withContext(Dispatchers.IO) { snapshotProvider() }
            val catalog = installedProvider(snapshot?.homePackages.orEmpty())
            val applyTarget = DeviceProfile.canApply(facts)
            _ui.update {
                it.copy(
                    plans = plans,
                    catalog = catalog,
                    privileges = privileges,
                    canApply = applyTarget && privileges.accessibilityEnabled,
                    templates = templatesFor(privileges),
                    snapshotVerified = snapshot?.verified == true,
                    applyTarget = applyTarget,
                )
            }
            pendingPlanId?.let { openPlan(it) }
        }
    }

    fun reloadFromProviders() {
        viewModelScope.launch {
            val privileges = privilegeProvider()
            val facts = factsProvider()
            val applyTarget = DeviceProfile.canApply(facts)
            if (privileges.shizukuReady) {
                snapshot = withContext(Dispatchers.IO) { snapshotProvider() }
            }
            val catalog = installedProvider(snapshot?.homePackages.orEmpty())
            _ui.update {
                it.copy(
                    catalog = catalog,
                    privileges = privileges,
                    canApply = applyTarget && privileges.accessibilityEnabled,
                    templates = templatesFor(privileges),
                    applyTarget = applyTarget,
                    snapshotVerified = snapshot?.verified == true,
                )
            }
        }
    }

    fun newPlan() {
        openEditor(
            FolderPlan(
                id = UUID.randomUUID().toString(),
                name = "",
                apps = emptyList(),
            ),
        )
    }

    fun openTemplate(id: TemplateId) {
        val catalog = _ui.value.catalog
        val matched = matcher.match(id, catalog)
        val name = Templates.all.first { it.id == id }.suggestedName
        openEditor(
            FolderPlan(
                id = UUID.randomUUID().toString(),
                name = name,
                apps = matched.map { it.component },
                templateId = id,
            ),
        )
    }

    fun openPlan(id: String) {
        val plan = _ui.value.plans.find { it.id == id }
        if (plan == null) {
            pendingPlanId = id
            return
        }
        pendingPlanId = null
        openEditor(plan)
    }

    fun setName(name: String) {
        _ui.update { state ->
            val editor = state.editor ?: return@update state
            state.copy(
                editor = editor.copy(name = name),
                nameError = state.nameError && PlanValidator.normalizeName(name) == null,
            )
        }
    }

    fun setQuery(query: String) {
        _ui.update { it.copy(query = query) }
    }

    fun setFilter(filter: AppFilter) {
        _ui.update { it.copy(filter = filter) }
    }

    fun toggleApp(ref: ComponentRef) {
        _ui.update { it.copy(selected = EditorReducer.toggle(it.selected, ref)) }
    }

    fun selectAllMatches() {
        _ui.update { state ->
            val plannedPackages = AppQuery.plannedPackages(state.plans, excludePlanId = state.editor?.id)
            state.copy(
                selected = AppQuery.selectAllMatches(
                    apps = state.catalog,
                    query = state.query,
                    filter = state.filter,
                    plannedPackages = plannedPackages,
                    currentSelection = state.selected,
                ),
            )
        }
    }

    fun setMergePolicy(policy: MergePolicy) {
        _ui.update { state ->
            val editor = state.editor ?: return@update state
            state.copy(editor = editor.copy(mergePolicy = policy))
        }
    }

    fun saveEditor() {
        val state = _ui.value
        val editor = state.editor ?: return
        val saved = EditorReducer.save(
            id = editor.id,
            name = editor.name,
            selected = state.selected,
            catalog = state.catalog,
            templateId = editor.templateId,
            policy = editor.mergePolicy,
        )
        if (saved == null) {
            _ui.update { it.copy(nameError = true) }
            return
        }
        val plans = if (state.plans.any { it.id == saved.id }) {
            state.plans.map { if (it.id == saved.id) saved else it }
        } else {
            state.plans + saved
        }
        _ui.update {
            it.copy(
                screen = Screen.Home,
                plans = plans,
                editor = null,
                query = "",
                filter = AppFilter.ALL,
                selected = emptySet(),
                nameError = false,
            )
        }
        viewModelScope.launch { store.save(plans) }
    }

    fun addToQueue(id: String) {
        _ui.update { state ->
            if (id in state.queueIds) state
            else state.copy(queueIds = state.queueIds + id)
        }
    }

    fun applyThis(id: String) {
        _ui.update { it.copy(queueIds = listOf(id)) }
        prepareReview()
    }

    fun prepareReview() {
        viewModelScope.launch {
            val state = _ui.value
            val queued = state.queueIds.mapNotNull { id -> state.plans.find { it.id == id } }
            snapshot = withContext(Dispatchers.IO) { snapshotProvider() }
            if (snapshot?.verified != true) {
                snapshot = a11ySnapshot(queued, state.catalog)
            }
            bringStowFront()
            delay(300L)
            val installed = state.catalog.map { it.component }.toSet()
            val review = ReviewPrep.prepare(queued, installed, snapshot)
            _ui.update {
                it.copy(
                    screen = Screen.Review,
                    review = review,
                    snapshotVerified = snapshot?.verified == true,
                    pendingApply = false,
                    overlayText = null,
                    applyResult = null,
                )
            }
        }
    }

    private suspend fun a11ySnapshot(
        queued: List<FolderPlan>,
        catalog: List<LaunchableApp>,
    ): WorkspaceSnapshot {
        if (StowApplyService.instance == null) return WorkspaceSnapshot.unverified()
        val small = queued.filter { it.apps.isNotEmpty() && it.apps.size <= 20 }
        if (small.isEmpty()) return WorkspaceSnapshot.unverified()
        val driver = AccessibilityFolderApplier(
            service = { StowApplyService.instance },
            snapshot = snapshotProvider,
            labelOf = { ref -> catalog.find { it.component == ref }?.label ?: ref.packageName },
        )
        val folders = small.mapNotNull { plan ->
            val labels = driver.readNamedFolder(plan.name)
            val packages = LabelPackages.packagesFor(labels, catalog)
            if (packages.isEmpty()) null else WorkspaceFolder(plan.name, packages)
        }
        if (folders.isEmpty()) return WorkspaceSnapshot.unverified()
        return WorkspaceSnapshot(
            folders = folders,
            homePackages = folders.flatMap { it.packages }.toSet(),
            verified = true,
        )
    }

    private fun bringStowFront() {
        val intent = Intent(appContext, MainActivity::class.java).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_REORDER_TO_FRONT)
        }
        appContext.startActivity(intent)
    }

    fun confirmApply() {
        val state = _ui.value
        if (!state.canApply || state.pendingApply) return
        val review = state.review ?: return
        val catalog = state.catalog
        val driver = AccessibilityFolderApplier(
            service = { StowApplyService.instance },
            snapshot = snapshotProvider,
            labelOf = { ref -> catalog.find { it.component == ref }?.label ?: ref.packageName },
        )
        val queue = ApplyQueue(driver, review.verified)
        queue.onStartItem = { name, index, total ->
            _ui.update { it.copy(overlayText = ApplyCopy.overlay(name, index, total)) }
        }
        applyQueue = queue
        StowApplyService.session = ApplySession()
        StowApplyService.queue = queue
        val first = review.items.firstOrNull()
        val overlay = first?.let { ApplyCopy.overlay(it.plan.name, 1, review.items.size) }
        _ui.update {
            it.copy(pendingApply = true, overlayText = overlay, applyResult = null)
        }
        ApplyNotification.show(appContext)
        viewModelScope.launch(Dispatchers.Main) {
            var result: QueueResult? = null
            try {
                result = queue.run(review.items)
            } finally {
                applyQueue = null
                queue.onStartItem = null
                StowApplyService.session = null
                StowApplyService.queue = null
                ApplyNotification.dismiss(appContext)
                _ui.update {
                    it.copy(pendingApply = false, overlayText = null, applyResult = result)
                }
            }
        }
    }

    fun cancelApply() {
        applyQueue?.cancelled = true
    }

    fun goHome() {
        if (_ui.value.pendingApply) return
        _ui.update {
            it.copy(
                screen = Screen.Home,
                editor = null,
                query = "",
                filter = AppFilter.ALL,
                selected = emptySet(),
                nameError = false,
                review = null,
                pendingApply = false,
                overlayText = null,
                applyResult = null,
            )
        }
    }

    private fun openEditor(plan: FolderPlan) {
        _ui.update {
            it.copy(
                screen = Screen.Editor,
                editor = plan,
                query = "",
                filter = AppFilter.ALL,
                selected = plan.apps.toSet(),
                nameError = false,
            )
        }
    }

    private fun templatesFor(privileges: PrivilegeSnapshot): List<TemplateDefinition> =
        if (privileges.usageStatsGranted) matcher.visibleTemplates()
        else matcher.visibleTemplates().filter { it.id != TemplateId.MOST_USED }
}
