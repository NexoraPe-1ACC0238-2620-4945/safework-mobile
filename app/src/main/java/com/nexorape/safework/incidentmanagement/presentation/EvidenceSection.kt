package com.nexorape.safework.incidentmanagement.presentation

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.nexorape.safework.R
import com.nexorape.safework.core.designsystem.components.*
import com.nexorape.safework.iam.domain.model.UserProfile
import com.nexorape.safework.incidentmanagement.application.EvidenceUseCases
import com.nexorape.safework.incidentmanagement.domain.model.Incident
import com.nexorape.safework.incidentmanagement.infrastructure.files.DeviceEvidenceFiles

@Composable
fun EvidenceSection(useCases: EvidenceUseCases, incident: Incident, actor: UserProfile) {
    val context = LocalContext.current
    val model = remember(useCases, incident.id, actor.id) {
        EvidenceViewModel(useCases, incident, actor, DeviceEvidenceFiles(context.applicationContext))
    }
    DisposableEffect(model) { onDispose { model.dispose() } }
    val state by model.state.collectAsStateWithLifecycle()
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri -> uri?.let { model.upload(it.toString()) } }
    var confirm by remember { mutableStateOf<String?>(null) }
    fun choose() { picker.launch(arrayOf("image/jpeg", "image/png", "application/pdf")) }
    SafeWorkCard {
        Text(stringResource(R.string.evidence_title), style = MaterialTheme.typography.titleLarge)
        Text(stringResource(R.string.evidence_limits))
        if (state.busy) LinearProgressIndicator()
        state.error?.let { SafeWorkMessage(stringResource(incidentError(it)), error = true) }
        val file = state.details?.file
        if (file != null) {
            Text(file.filename)
            Text(stringResource(R.string.evidence_size, (file.size + 1023) / 1024))
            OutlinedButton(onClick = model::open, enabled = !state.busy) { Text(stringResource(R.string.evidence_open)) }
        } else if (state.details != null) Text(stringResource(R.string.evidence_empty))
        if (state.details?.canEdit == true) {
            Button(onClick = { if (file == null) choose() else confirm = "replace" }, enabled = !state.busy) {
                Text(stringResource(R.string.evidence_choose))
            }
            if (file != null) TextButton(onClick = { confirm = "remove" }, enabled = !state.busy) { Text(stringResource(R.string.evidence_remove)) }
        }
        if (state.error != null) TextButton(onClick = model::refresh, enabled = !state.busy) { Text(stringResource(R.string.incident_refresh)) }
    }
    confirm?.let { action ->
        AlertDialog(onDismissRequest = { confirm = null },
            title = { Text(stringResource(if (action == "remove") R.string.evidence_remove else R.string.evidence_replace)) },
            text = { Text(stringResource(R.string.evidence_change_help)) },
            confirmButton = { TextButton(onClick = { confirm = null; if (action == "remove") model.remove() else choose() }) { Text(stringResource(R.string.account_confirm)) } },
            dismissButton = { TextButton(onClick = { confirm = null }) { Text(stringResource(R.string.iam_cancel)) } })
    }
}
