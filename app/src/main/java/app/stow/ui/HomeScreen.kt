package app.stow.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Button
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SuggestionChip
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import app.stow.R
import app.stow.model.FolderPlan
import app.stow.model.TemplateId

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun HomeScreen(
    state: StowUiState,
    onNewPlan: () -> Unit,
    onOpenTemplate: (TemplateId) -> Unit,
    onOpenPlan: (String) -> Unit,
    onAddToQueue: (String) -> Unit,
    onApplyThis: (String) -> Unit,
    onReview: () -> Unit,
) {
    Scaffold(
        floatingActionButton = {
            FloatingActionButton(onClick = onNewPlan) {
                Text(stringResource(R.string.new_folder), modifier = Modifier.padding(horizontal = 12.dp))
            }
        },
    ) { padding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            item {
                SetupStrip(
                    accessibilityEnabled = state.privileges.accessibilityEnabled,
                    shizukuReady = state.privileges.shizukuReady,
                    applyTarget = state.applyTarget,
                    usageStatsGranted = state.privileges.usageStatsGranted,
                    shizukuBinderAlive = state.privileges.shizukuBinderAlive,
                )
            }
            item {
                Text(
                    text = stringResource(R.string.templates),
                    style = MaterialTheme.typography.titleMedium,
                )
            }
            item {
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    state.templates.forEach { template ->
                        SuggestionChip(
                            onClick = { onOpenTemplate(template.id) },
                            label = { Text(template.suggestedName) },
                        )
                    }
                }
            }
            item {
                Text(
                    text = stringResource(R.string.saved_plans),
                    style = MaterialTheme.typography.titleMedium,
                    modifier = Modifier.padding(top = 8.dp),
                )
            }
            if (state.plans.isEmpty()) {
                item { Text(stringResource(R.string.no_plans)) }
            }
            items(state.plans, key = { it.id }) { plan ->
                PlanRow(
                    plan = plan,
                    queued = plan.id in state.queueIds,
                    onOpen = { onOpenPlan(plan.id) },
                    onAddToQueue = { onAddToQueue(plan.id) },
                    onApplyThis = { onApplyThis(plan.id) },
                )
            }
            if (state.queueIds.isNotEmpty()) {
                item {
                    Button(
                        onClick = onReview,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Text(stringResource(R.string.review_queue))
                    }
                }
            }
        }
    }
}

@Composable
private fun PlanRow(
    plan: FolderPlan,
    queued: Boolean,
    onOpen: () -> Unit,
    onAddToQueue: () -> Unit,
    onApplyThis: () -> Unit,
) {
    Column(modifier = Modifier.fillMaxWidth().clickable(onClick = onOpen)) {
        if (queued) {
            Text(
                text = stringResource(R.string.queued),
                style = MaterialTheme.typography.labelMedium,
            )
        }
        Text(text = plan.name, style = MaterialTheme.typography.titleSmall)
        Text(
            text = stringResource(R.string.plan_app_count, plan.apps.size),
            style = MaterialTheme.typography.bodySmall,
        )
        Row {
            TextButton(onClick = onAddToQueue) {
                Text(stringResource(R.string.add_to_queue))
            }
            TextButton(onClick = onApplyThis) {
                Text(stringResource(R.string.apply_this))
            }
        }
    }
}
