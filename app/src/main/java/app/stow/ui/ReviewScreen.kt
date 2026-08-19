package app.stow.ui

import android.Manifest
import android.content.pm.PackageManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import app.stow.R
import app.stow.apply.PlanOutcome
import app.stow.apply.QueueResult
import app.stow.apply.StowShortcut
import app.stow.model.FolderPlan
import app.stow.planner.PreparedPlan
import app.stow.planner.ReviewAction

@Composable
fun ReviewScreen(
    state: StowUiState,
    onBack: () -> Unit,
    onConfirm: () -> Unit,
) {
    val review = state.review ?: return
    val result = state.applyResult
    val context = LocalContext.current
    val notifyPermission = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission(),
    ) { onConfirm() }
    Column(
        modifier = Modifier
            .fillMaxSize()
            .navigationBarsPadding()
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        TextButton(onClick = onBack, enabled = !state.pendingApply) {
            Text(stringResource(R.string.back))
        }
        if (result != null) {
            ResultList(
                state = state,
                result = result,
                modifier = Modifier.weight(1f),
            )
        } else {
            if (!review.verified) {
                Text(
                    text = stringResource(R.string.unverified_layout),
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.error,
                )
            }
            if (review.dropped.isNotEmpty()) {
                Text(
                    text = stringResource(R.string.dropped_apps_warning),
                    style = MaterialTheme.typography.bodyMedium,
                )
            }
            LazyColumn(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                items(review.items, key = { it.plan.id }) { item ->
                    Text(preparedLine(item), style = MaterialTheme.typography.bodyLarge)
                }
            }
            Button(
                onClick = {
                    val granted = context.checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) ==
                        PackageManager.PERMISSION_GRANTED
                    if (granted) onConfirm()
                    else notifyPermission.launch(Manifest.permission.POST_NOTIFICATIONS)
                },
                enabled = state.canApply && !state.pendingApply,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text(stringResource(R.string.confirm_apply))
            }
        }
    }
}

@Composable
private fun ResultList(
    state: StowUiState,
    result: QueueResult,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    LazyColumn(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        if (result.cancelled) {
            item {
                Text(
                    text = stringResource(R.string.apply_cancelled),
                    style = MaterialTheme.typography.titleMedium,
                )
            }
        }
        itemsIndexed(result.outcomes) { _, outcome ->
            when (outcome) {
                is PlanOutcome.Created -> Text(
                    text = stringResource(R.string.apply_created, outcome.name),
                    style = MaterialTheme.typography.bodyLarge,
                )
                is PlanOutcome.Merged -> Text(
                    text = stringResource(R.string.apply_merged, outcome.name, outcome.added),
                    style = MaterialTheme.typography.bodyLarge,
                )
                is PlanOutcome.Skipped -> Text(
                    text = stringResource(R.string.apply_skipped, outcome.name),
                    style = MaterialTheme.typography.bodyLarge,
                )
                is PlanOutcome.Failed -> {
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(
                            text = stringResource(R.string.apply_failed, outcome.name),
                            style = MaterialTheme.typography.bodyLarge,
                        )
                        Button(
                            onClick = {
                                val plan = planFor(state, outcome.planId)
                                if (plan != null) StowShortcut.requestPin(context, plan)
                            },
                        ) {
                            Text(stringResource(R.string.pin_shortcut))
                        }
                    }
                }
            }
        }
    }
}

private fun planFor(state: StowUiState, planId: String): FolderPlan? =
    state.review?.items?.find { it.plan.id == planId }?.plan
        ?: state.plans.find { it.id == planId }

@Composable
private fun preparedLine(item: PreparedPlan): String = when (item.action) {
    ReviewAction.MERGE -> stringResource(
        R.string.review_merge,
        item.plan.name,
        item.appsToAdd.size,
        item.existingCount,
    )
    ReviewAction.CREATE -> stringResource(
        R.string.review_create,
        item.plan.name,
        item.appsToAdd.size,
    )
    ReviewAction.SKIP -> stringResource(R.string.review_skip, item.plan.name)
}
