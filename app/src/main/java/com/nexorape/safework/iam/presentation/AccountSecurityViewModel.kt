package com.nexorape.safework.iam.presentation

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.nexorape.safework.iam.application.AccountSecurityUseCases
import com.nexorape.safework.iam.domain.repositories.*
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.*

data class AccountSecurityState(
    val busy: Boolean = false, val requested: Boolean = false, val completed: Boolean = false,
    val verification: VerificationStatus? = null, val error: IdentityFailure? = null,
)

class AccountSecurityViewModel(private val useCases: AccountSecurityUseCases, val reset: Boolean) : ViewModel() {
    private val mutable = MutableStateFlow(AccountSecurityState())
    val state = mutable.asStateFlow()
    private var disposed = false
    init { if (!reset) load() }
    fun load() = perform {
        val status = useCases.verificationStatus()
        if (!disposed) mutable.value = state.value.copy(verification = status, completed = status.verified)
    }
    fun request(email: String) = perform {
        if (reset) useCases.requestReset(email) else useCases.requestVerification()
        if (!disposed) mutable.value = state.value.copy(requested = true)
    }
    fun confirm(email: String, code: String, password: String, repeated: String) = perform {
        if (reset) {
            if (password != repeated) throw IdentityException(IdentityFailure.INVALID_INPUT)
            useCases.confirmReset(email, code, password)
        } else {
            val status = useCases.confirmVerification(code)
            if (!disposed) mutable.value = state.value.copy(verification = status)
        }
        if (!disposed) mutable.value = state.value.copy(completed = true)
    }
    private fun perform(action: suspend () -> Unit) {
        if (disposed || state.value.busy) return
        mutable.value = state.value.copy(busy = true, error = null)
        viewModelScope.launch {
            try { action() }
            catch (e: CancellationException) { throw e }
            catch (e: IdentityException) { if (!disposed) mutable.value = state.value.copy(error = e.reason) }
            finally { if (!disposed) mutable.value = state.value.copy(busy = false) }
        }
    }
    fun dispose() { disposed = true; viewModelScope.cancel() }
}
