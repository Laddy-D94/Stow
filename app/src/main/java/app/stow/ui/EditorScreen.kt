package app.stow.ui

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import app.stow.R
import app.stow.model.ComponentRef
import app.stow.model.MergePolicy
import app.stow.planner.AppFilter
import app.stow.planner.AppQuery

@Composable
fun EditorScreen(
    state: StowUiState,
    onBack: () -> Unit,
    onNameChange: (String) -> Unit,
    onQueryChange: (String) -> Unit,
    onFilter: (AppFilter) -> Unit,
    onToggle: (ComponentRef) -> Unit,
    onSelectAllMatches: () -> Unit,
    onMergePolicy: (MergePolicy) -> Unit,
    onSave: () -> Unit,
) {
    val editor = state.editor ?: return
    val plannedPackages = AppQuery.plannedPackages(state.plans, excludePlanId = editor.id)
    val visible = AppQuery.filter(state.catalog, state.query, state.filter, plannedPackages)

    Column(
        modifier = Modifier
            .fillMaxSize()
            .navigationBarsPadding()
            .imePadding()
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        TextButton(onClick = onBack) {
            Text(stringResource(R.string.back))
        }
        OutlinedTextField(
            value = editor.name,
            onValueChange = onNameChange,
            modifier = Modifier.fillMaxWidth(),
            label = { Text(stringResource(R.string.folder_name)) },
            isError = state.nameError,
            supportingText = if (state.nameError) {
                { Text(stringResource(R.string.name_error)) }
            } else {
                null
            },
            singleLine = true,
        )
        Row(
            modifier = Modifier.horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            FilterChip(
                selected = state.filter == AppFilter.ALL,
                onClick = { onFilter(AppFilter.ALL) },
                label = { Text(stringResource(R.string.filter_all)) },
            )
            FilterChip(
                selected = state.filter == AppFilter.NOT_IN_ANY_PLAN,
                onClick = { onFilter(AppFilter.NOT_IN_ANY_PLAN) },
                label = { Text(stringResource(R.string.filter_not_in_plan)) },
            )
            if (state.snapshotVerified) {
                FilterChip(
                    selected = state.filter == AppFilter.ON_HOME,
                    onClick = { onFilter(AppFilter.ON_HOME) },
                    label = { Text(stringResource(R.string.filter_on_home)) },
                )
            }
            FilterChip(
                selected = state.filter == AppFilter.NOT_ON_HOME,
                onClick = { onFilter(AppFilter.NOT_ON_HOME) },
                label = { Text(stringResource(R.string.filter_not_on_home)) },
            )
        }
        OutlinedTextField(
            value = state.query,
            onValueChange = onQueryChange,
            modifier = Modifier.fillMaxWidth(),
            label = { Text(stringResource(R.string.search_apps)) },
            singleLine = true,
        )
        TextButton(onClick = onSelectAllMatches) {
            Text(stringResource(R.string.select_all_matches))
        }
        LazyColumn(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth(),
        ) {
            items(visible, key = { "${it.component.packageName}/${it.component.activityName}" }) { app ->
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Checkbox(
                        checked = app.component in state.selected,
                        onCheckedChange = { onToggle(app.component) },
                    )
                    Column {
                        Text(app.label, style = MaterialTheme.typography.bodyLarge)
                        Text(app.component.packageName, style = MaterialTheme.typography.bodySmall)
                    }
                }
            }
        }
        Text(stringResource(R.string.merge_policy), style = MaterialTheme.typography.titleSmall)
        MergePolicy.entries.forEach { policy ->
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .selectable(
                        selected = editor.mergePolicy == policy,
                        onClick = { onMergePolicy(policy) },
                        role = Role.RadioButton,
                    ),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                RadioButton(
                    selected = editor.mergePolicy == policy,
                    onClick = { onMergePolicy(policy) },
                )
                Text(policyLabel(policy))
            }
        }
        Button(onClick = onSave, modifier = Modifier.fillMaxWidth()) {
            Text(stringResource(R.string.save))
        }
    }
}

@Composable
private fun policyLabel(policy: MergePolicy): String = stringResource(
    when (policy) {
        MergePolicy.MERGE -> R.string.policy_merge
        MergePolicy.SKIP -> R.string.policy_skip
        MergePolicy.REPLACE -> R.string.policy_replace
    },
)
