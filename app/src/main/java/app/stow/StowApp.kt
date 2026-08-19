package app.stow

import android.app.usage.UsageStatsManager
import android.content.Context
import androidx.activity.compose.BackHandler
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewmodel.compose.viewModel
import app.stow.catalog.AppCatalog
import app.stow.persist.DataStorePlanStore
import app.stow.planner.AllowlistParser
import app.stow.planner.TemplateMatcher
import app.stow.privilege.PrivilegeStatus
import app.stow.ui.EditorScreen
import app.stow.ui.HomeScreen
import app.stow.ui.ReviewScreen
import app.stow.ui.Screen
import app.stow.ui.StowTheme
import app.stow.ui.StowViewModel
import app.stow.workspace.ShizukuWorkspaceReader

@Composable
fun StowApp() {
    val activity = LocalContext.current
    val context = activity.applicationContext
    val vm: StowViewModel = viewModel(
        factory = remember {
            object : ViewModelProvider.Factory {
                @Suppress("UNCHECKED_CAST")
                override fun <T : ViewModel> create(modelClass: Class<T>): T {
                    return createStowViewModel(context) as T
                }
            }
        },
    )
    DisposableEffect(activity, vm) {
        val owner = activity as LifecycleOwner
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                vm.reloadFromProviders()
            }
        }
        owner.lifecycle.addObserver(observer)
        onDispose { owner.lifecycle.removeObserver(observer) }
    }
    val state by vm.ui.collectAsState()
    BackHandler(enabled = state.screen != Screen.Home) {
        vm.goHome()
    }
    StowTheme {
        when (state.screen) {
            Screen.Home -> HomeScreen(
                state = state,
                onNewPlan = vm::newPlan,
                onOpenTemplate = vm::openTemplate,
                onOpenPlan = vm::openPlan,
                onAddToQueue = vm::addToQueue,
                onApplyThis = vm::applyThis,
                onReview = vm::prepareReview,
            )
            Screen.Editor -> EditorScreen(
                state = state,
                onBack = vm::goHome,
                onNameChange = vm::setName,
                onQueryChange = vm::setQuery,
                onFilter = vm::setFilter,
                onToggle = vm::toggleApp,
                onSelectAllMatches = vm::selectAllMatches,
                onMergePolicy = vm::setMergePolicy,
                onSave = vm::saveEditor,
            )
            Screen.Review -> ReviewScreen(
                state = state,
                onBack = vm::goHome,
                onConfirm = vm::confirmApply,
            )
        }
    }
}

internal fun createStowViewModel(context: Context): StowViewModel {
    val reader = ShizukuWorkspaceReader()
    return StowViewModel(
        store = DataStorePlanStore(context),
        matcher = TemplateMatcher(
            googleExtraPackages = rawAllowlist(context, R.raw.google_extra_allowlist),
            financePackages = rawAllowlist(context, R.raw.finance_allowlist),
            usageStatsAvailable = true,
        ),
        installedProvider = {
            val usage = if (PrivilegeStatus.snapshot(context).usageStatsGranted) {
                usageByPackage(context)
            } else {
                emptyMap()
            }
            AppCatalog.load(context.packageManager, usage)
        },
        snapshotProvider = { reader.snapshot() },
        factsProvider = { PrivilegeStatus.readFacts(context) },
        privilegeProvider = { PrivilegeStatus.snapshot(context) },
    )
}

private fun usageByPackage(context: Context): Map<String, Long> {
    val usm = context.getSystemService(UsageStatsManager::class.java) ?: return emptyMap()
    val end = System.currentTimeMillis()
    val start = end - 14L * 24 * 60 * 60 * 1000
    return usm.queryAndAggregateUsageStats(start, end).mapValues { (_, stats) ->
        stats.totalTimeInForeground
    }
}

private fun rawAllowlist(context: Context, id: Int): Set<String> {
    val raw = context.resources.openRawResource(id).bufferedReader().use { it.readText() }
    return AllowlistParser.parse(raw)
}
