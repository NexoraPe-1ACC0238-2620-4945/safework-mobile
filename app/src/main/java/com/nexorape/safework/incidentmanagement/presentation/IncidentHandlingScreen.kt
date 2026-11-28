package com.nexorape.safework.incidentmanagement.presentation

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.nexorape.safework.core.designsystem.components.*
import com.nexorape.safework.R
import com.nexorape.safework.core.presentation.localTimestamp
import com.nexorape.safework.incidentmanagement.domain.model.*

@Composable
fun IncidentHandlingRoute(viewModel: IncidentHandlingViewModel, incident: Incident, externalBusy: Boolean, changed: () -> Unit) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    LaunchedEffect(incident) { viewModel.observe(incident) }
    DisposableEffect(viewModel) { onDispose { viewModel.hide() } }
    var confirmClose by remember(incident.id) { mutableStateOf(false) }
    var action by remember(incident.id) { mutableStateOf<String?>(null) }
    var text by remember(incident.id) { mutableStateOf("") }
    val busy = externalBusy || state.busy
    val current = state.incident ?: incident
    val enabled = !busy && state.error == null
    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        if (state.busy) SafeWorkLoading()
        state.error?.let {
            SafeWorkMessage(stringResource(incidentError(it)), error = true)
            TextButton(onClick = { viewModel.observe(incident) }, enabled = !busy) { Text(stringResource(R.string.incident_refresh)) }
        }
        if (viewModel.isEmployer && current.status in listOf(IncidentStatus.OPEN, IncidentStatus.ASSIGNED, IncidentStatus.IN_PROGRESS)) {
            SafeWorkPrimaryButton(stringResource(if (current.status == IncidentStatus.OPEN) R.string.collab_assign else R.string.collab_reassign),
                viewModel::choose, enabled, SafeWorkIcons.Person)
        }
        if (current.status == IncidentStatus.ASSIGNED && state.assignment != null) {
            SafeWorkPrimaryButton(stringResource(R.string.handling_start), { viewModel.start(changed) }, enabled)
        }
        if (current.status == IncidentStatus.IN_PROGRESS && viewModel.isAssignee(current)) {
            SafeWorkPrimaryButton(stringResource(R.string.collab_submit), { text = ""; action = "resolution" }, enabled)
        }
        if (current.status == IncidentStatus.PENDING_REVIEW && viewModel.isEmployer) {
            SafeWorkPrimaryButton(stringResource(R.string.collab_approve), { confirmClose = true }, enabled, SafeWorkIcons.Check)
            OutlinedButton(onClick = { text = ""; action = "return" }, enabled = enabled) { Text(stringResource(R.string.collab_return)) }
        }
        state.assignment?.let { assignment ->
            Text(stringResource(R.string.handling_assigned_at, localTimestamp(assignment.assignedAt)))
            assignment.completionDate?.let { Text(stringResource(R.string.handling_closed_at, localTimestamp(it))) }
        }
        if (viewModel.participant(current)) {
            Text(stringResource(R.string.collab_history), style = MaterialTheme.typography.titleLarge)
            OutlinedButton(onClick = { text = ""; action = "comment" }, enabled = enabled) { Text(stringResource(R.string.collab_comment)) }
            for (row in state.history) {
                HorizontalDivider()
                Text("${row.actorName} · ${stringResource(activityResource(row.type))}", style = MaterialTheme.typography.titleSmall)
                Text(localTimestamp(row.occurredAt), style = MaterialTheme.typography.bodySmall)
                row.relatedUserId?.let { Text(stringResource(R.string.collab_member_id, it.value)) }
                row.details?.let { Text(it) }
            }
            if (state.hasMore) TextButton(onClick = viewModel::moreHistory, enabled = enabled) { Text(stringResource(R.string.collab_more)) }
        }
    }
    if (state.choosing) AlertDialog(onDismissRequest = viewModel::cancelPicker,
        title = { Text(stringResource(R.string.collab_choose)) },
        text = { Column(Modifier.heightIn(max = 320.dp).verticalScroll(rememberScrollState())) {
            val candidates = state.members.filter { it.id != current.assigneeId }
            if (candidates.isEmpty()) Text(stringResource(R.string.collab_no_members))
            candidates.forEach { member -> TextButton(onClick = { viewModel.assign(member.id, changed) }, enabled = !busy) { Text("${member.name} (#${member.id.value})") } }
        } },
        confirmButton = { TextButton(onClick = viewModel::cancelPicker) { Text(stringResource(R.string.iam_cancel)) } })
    if (confirmClose) AlertDialog(onDismissRequest = { confirmClose = false },
        title = { Text(stringResource(R.string.collab_approve)) }, text = { Text(stringResource(R.string.handling_close_confirmation)) },
        confirmButton = { TextButton(onClick = { confirmClose = false; viewModel.close(changed) }, enabled = enabled) { Text(stringResource(R.string.collab_approve)) } },
        dismissButton = { TextButton(onClick = { confirmClose = false }) { Text(stringResource(R.string.iam_cancel)) } })
    action?.let { operation ->
        val max = if (operation == "resolution") 4000 else 2000
        AlertDialog(onDismissRequest = { action = null },
            title = { Text(stringResource(when (operation) { "resolution" -> R.string.collab_submit; "return" -> R.string.collab_return; else -> R.string.collab_comment })) },
            text = { OutlinedTextField(value = text, onValueChange = { if (it.codePointCount(0, it.length) <= max) text = it }, minLines = 3, maxLines = 6, label = { Text(stringResource(R.string.collab_details)) }) },
            confirmButton = { TextButton(onClick = {
                action = null
                when (operation) { "resolution" -> viewModel.submit(text, changed); "return" -> viewModel.returnResolution(text, changed); else -> viewModel.comment(text, changed) }
            }, enabled = enabled && text.isNotBlank()) { Text(stringResource(R.string.collab_send)) } },
            dismissButton = { TextButton(onClick = { action = null }) { Text(stringResource(R.string.iam_cancel)) } })
    }
}

private fun activityResource(type: String): Int = when (type) {
    "REPORTED" -> R.string.collab_reported
    "ASSIGNED" -> R.string.incident_assigned
    "REASSIGNED" -> R.string.collab_reassigned
    "STARTED" -> R.string.incident_in_progress
    "COMMENT" -> R.string.collab_comment
    "RESOLUTION_SUBMITTED" -> R.string.collab_submitted
    "RESOLUTION_RETURNED" -> R.string.collab_returned
    "CLOSED" -> R.string.incident_closed
    else -> R.string.collab_history
}
