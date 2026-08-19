package app.stow.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import app.stow.R
import app.stow.planner.PreparedPlan
import app.stow.planner.ReviewAction

@Composable
fun ReviewScreen(
    state: StowUiState,
    onBack: () -> Unit,
    onConfirm: () -> Unit,
) {
    val review = state.review ?: return
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        TextButton(onClick = onBack) {
            Text(stringResource(R.string.back))
        }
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
            onClick = onConfirm,
            enabled = state.canApply,
            modifier = Modifier.fillMaxWidth(),
        ) {
            Text(stringResource(R.string.confirm_apply))
        }
    }
}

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
