package com.nexorape.safework.incidentmanagement.application
import com.nexorape.safework.iam.domain.model.UserProfile
import com.nexorape.safework.incidentmanagement.domain.model.Incident
import com.nexorape.safework.incidentmanagement.domain.repositories.*

class EvidenceUseCases(private val repository: EvidenceRepository) {
    private fun access(item: Incident, actor: UserProfile) {
        if (!actor.canAccessCompany || item.companyId != actor.companyId) throw IncidentException(IncidentFailure.FORBIDDEN)
    }
    suspend fun details(item: Incident, actor: UserProfile): EvidenceDetails { access(item, actor); return repository.details(item.id) }
    suspend fun upload(item: Incident, actor: UserProfile, file: EvidenceFile): EvidenceMetadata {
        access(item, actor)
        if (file.bytes.size > EVIDENCE_MAX_BYTES) throw IncidentException(IncidentFailure.FILE_TOO_LARGE)
        if (file.bytes.isEmpty() || file.contentType !in evidenceTypes || file.filename.isBlank() ||
            file.filename.length > 120 || file.filename.any { it == '/' || it == '\\' || it.isISOControl() })
            throw IncidentException(IncidentFailure.INVALID_INPUT)
        return repository.upload(item.id, file)
    }
    suspend fun download(item: Incident, actor: UserProfile): EvidenceFile { access(item, actor); return repository.download(item.id) }
    suspend fun remove(item: Incident, actor: UserProfile) { access(item, actor); repository.remove(item.id) }
}
