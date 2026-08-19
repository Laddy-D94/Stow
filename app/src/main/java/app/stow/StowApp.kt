package app.stow

import android.content.Context
import androidx.activity.compose.BackHandler
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewmodel.compose.viewModel
import app.stow.persist.DataStorePlanStore
import app.stow.planner.AllowlistParser
import app.stow.planner.DeviceFacts
import app.stow.planner.TemplateMatcher
import app.stow.privilege.PrivilegeSnapshot
import app.stow.ui.EditorScreen
import app.stow.ui.HomeScreen
import app.stow.ui.ReviewScreen
import app.stow.ui.Screen
import app.stow.ui.StowTheme
import app.stow.ui.StowViewModel

@Composable
fun StowApp() {
    val context = LocalContext.current.applicationContext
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
    val privileges = PrivilegeSnapshot(
        accessibilityEnabled = false,
        shizukuReady = false,
        usageStatsGranted = false,
    )
    val matcher = TemplateMatcher(
        googleExtraPackages = rawAllowlist(context, R.raw.google_extra_allowlist),
        financePackages = rawAllowlist(context, R.raw.finance_allowlist),
        usageStatsAvailable = privileges.usageStatsGranted,
    )
    return StowViewModel(
        store = DataStorePlanStore(context),
        matcher = matcher,
        installedProvider = { emptyList() },
        snapshotProvider = { null },
        factsProvider = { DeviceFacts("", "", -1L) },
        privilegeProvider = { privileges },
    )
}

private fun rawAllowlist(context: Context, id: Int): Set<String> {
    val raw = context.resources.openRawResource(id).bufferedReader().use { it.readText() }
    return AllowlistParser.parse(raw)
}
