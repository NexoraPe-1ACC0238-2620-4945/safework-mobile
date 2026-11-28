package com.nexorape.safework.notificationmanagement.presentation

import android.Manifest
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.res.stringResource
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.nexorape.safework.R
import com.nexorape.safework.core.designsystem.components.*
import com.nexorape.safework.iam.domain.model.UserProfile
import com.nexorape.safework.notificationmanagement.application.PushUseCases
import com.nexorape.safework.notificationmanagement.domain.repositories.*
import kotlinx.coroutines.*

@Composable
fun PushSettings(useCases: PushUseCases, actor: UserProfile, refresh: () -> Unit) {
    if (!useCases.configured) return
    val model = remember(useCases, actor.id) { PushSettingsViewModel(useCases, actor) }
    DisposableEffect(model) { onDispose { model.dispose() } }
    val state by model.state.collectAsStateWithLifecycle()
    DisposableEffect(useCases) {
        val subscription = useCases.listen(refresh)
        onDispose { subscription.close() }
    }
    val permission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        if (granted) model.configure(true) else model.denied()
    }
    SafeWorkCard {
        Text(stringResource(R.string.push_title), style = MaterialTheme.typography.titleMedium)
        Text(stringResource(R.string.push_help))
        if (state.enabled == true) Text(stringResource(R.string.push_enabled))
        state.error?.let { SafeWorkMessage(stringResource(notificationError(it)), error = true) }
        OutlinedButton(onClick = {
            if (Build.VERSION.SDK_INT >= 33) permission.launch(Manifest.permission.POST_NOTIFICATIONS) else model.configure(true)
        }, enabled = !state.busy) { Text(stringResource(R.string.push_enable)) }
        TextButton(onClick = { model.configure(false) }, enabled = !state.busy) { Text(stringResource(R.string.push_disable)) }
    }
}
