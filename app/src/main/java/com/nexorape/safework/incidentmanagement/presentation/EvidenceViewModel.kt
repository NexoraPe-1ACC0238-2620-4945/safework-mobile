package com.nexorape.safework.incidentmanagement.presentation

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.nexorape.safework.iam.domain.model.UserProfile
import com.nexorape.safework.incidentmanagement.application.EvidenceUseCases
import com.nexorape.safework.incidentmanagement.domain.model.Incident
import com.nexorape.safework.incidentmanagement.domain.repositories.*
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.*

data class EvidenceState(val busy: Boolean = false, val details: EvidenceDetails? = null, val error: IncidentFailure? = null)
class EvidenceViewModel(private val useCases: EvidenceUseCases, private val incident: Incident,
    private val actor: UserProfile, private val files: EvidenceFiles) : ViewModel() {
    private val mutable = MutableStateFlow(EvidenceState())
    val state = mutable.asStateFlow()
    private var disposed = false
    init { refresh() }
    fun refresh() = perform {
        val details = useCases.details(incident, actor)
        if (!disposed) mutable.value = state.value.copy(details = details)
    }
    fun upload(source: String) = perform {
        if (state.value.details?.canEdit != true) throw IncidentException(IncidentFailure.FORBIDDEN)
        val file = files.read(source)
        if (disposed) return@perform
        val result = useCases.upload(incident, actor, file)
        if (!disposed) mutable.value = state.value.copy(details = EvidenceDetails(true, result))
    }
    fun open() = perform {
        val file = useCases.download(incident, actor)
        if (!disposed) files.open(file)
    }
    fun remove() = perform {
        if (state.value.details?.canEdit != true) throw IncidentException(IncidentFailure.FORBIDDEN)
        useCases.remove(incident, actor)
        if (!disposed) mutable.value = state.value.copy(details = EvidenceDetails(true, null))
    }
    private fun perform(action: suspend () -> Unit) {
        if (disposed || state.value.busy) return
        mutable.value = state.value.copy(busy = true, error = null)
        viewModelScope.launch {
            try { action() }
            catch (e: CancellationException) { throw e }
            catch (e: IncidentException) { if (!disposed) mutable.value = state.value.copy(error = e.reason) }
            finally { if (!disposed) mutable.value = state.value.copy(busy = false) }
        }
    }
    fun dispose() { disposed = true; viewModelScope.cancel(); files.clear() }
}
