package com.nexorape.safework.notificationmanagement.presentation

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.nexorape.safework.iam.domain.model.UserProfile
import com.nexorape.safework.notificationmanagement.application.PushUseCases
import com.nexorape.safework.notificationmanagement.domain.repositories.*
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.*

data class PushState(val busy: Boolean = false, val enabled: Boolean? = null, val error: NotificationFailure? = null)
class PushSettingsViewModel(private val useCases: PushUseCases, private val actor: UserProfile) : ViewModel() {
    private val mutable = MutableStateFlow(PushState())
    val state = mutable.asStateFlow()
    private var disposed = false
    fun denied() { mutable.value = state.value.copy(error = NotificationFailure.PERMISSION_DENIED) }
    fun configure(value: Boolean) {
        if (disposed || state.value.busy) return
        mutable.value = state.value.copy(busy = true, error = null)
        viewModelScope.launch {
            try {
                if (value) useCases.enable(actor) else useCases.disable()
                if (!disposed) mutable.value = state.value.copy(enabled = value)
            } catch (e: CancellationException) { throw e }
            catch (e: NotificationException) { if (!disposed) mutable.value = state.value.copy(error = e.reason) }
            finally { if (!disposed) mutable.value = state.value.copy(busy = false) }
        }
    }
    fun dispose() { disposed = true; viewModelScope.cancel() }
}
