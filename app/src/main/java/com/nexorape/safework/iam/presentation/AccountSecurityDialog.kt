package com.nexorape.safework.iam.presentation

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.nexorape.safework.R
import com.nexorape.safework.core.designsystem.components.*
import com.nexorape.safework.iam.application.AccountSecurityUseCases

@Composable
fun AccountSecurityDialog(useCases: AccountSecurityUseCases, reset: Boolean, dismiss: () -> Unit) {
    val model = remember(useCases, reset) { AccountSecurityViewModel(useCases, reset) }
    DisposableEffect(model) { onDispose { model.dispose() } }
    val state by model.state.collectAsStateWithLifecycle()
    var email by remember { mutableStateOf("") }
    var code by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    var repeated by remember { mutableStateOf("") }
    AlertDialog(onDismissRequest = dismiss,
        title = { Text(stringResource(if (reset) R.string.account_reset_title else R.string.account_verify_title)) },
        confirmButton = { TextButton(onClick = dismiss) { Text(stringResource(R.string.account_done)) } },
        text = {
            Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                if (state.busy) LinearProgressIndicator(Modifier.fillMaxWidth())
                state.error?.let { SafeWorkMessage(stringResource(errorResource(it)), error = true) }
                if (state.completed) {
                    Text(stringResource(if (reset) R.string.account_reset_done else R.string.account_verified))
                } else {
                    Text(stringResource(R.string.account_code_help))
                    if (!reset && state.verification?.emailDeliveryAvailable == false) Text(stringResource(R.string.account_service_unavailable))
                    if (reset) SafeWorkField(email, { email = it }, stringResource(R.string.iam_email),
                        !state.busy, SafeWorkIcons.Email, KeyboardType.Email)
                    OutlinedButton(onClick = { model.request(email) },
                        enabled = !state.busy && state.verification?.emailDeliveryAvailable != false) {
                        Text(stringResource(R.string.account_send_code))
                    }
                    if (state.requested) Text(stringResource(R.string.account_code_sent))
                    SafeWorkField(code, { code = it }, stringResource(R.string.account_code), !state.busy, SafeWorkIcons.Email)
                    if (reset) {
                        SafeWorkSecretField(password, { password = it }, stringResource(R.string.iam_password), !state.busy)
                        SafeWorkSecretField(repeated, { repeated = it }, stringResource(R.string.account_repeat_password), !state.busy)
                        Text(stringResource(R.string.iam_password_help))
                    }
                    Button(onClick = {
                        model.confirm(email, code, password, repeated)
                        password = ""; repeated = ""
                    }, enabled = !state.busy) { Text(stringResource(R.string.account_confirm)) }
                }
            }
        })
}
