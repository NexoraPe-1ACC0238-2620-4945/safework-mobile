package com.nexorape.safework.incidentmanagement.domain.repositories
import com.nexorape.safework.incidentmanagement.domain.model.IncidentId
import java.time.Instant

const val EVIDENCE_MAX_BYTES = 5 * 1024 * 1024
val evidenceTypes = setOf("image/jpeg", "image/png", "application/pdf")
data class EvidenceMetadata(val filename: String, val contentType: String, val size: Int, val uploadedAt: Instant)
data class EvidenceDetails(val canEdit: Boolean, val file: EvidenceMetadata?)
class EvidenceFile(val filename: String, val contentType: String, val bytes: ByteArray)
interface EvidenceRepository {
    suspend fun details(id: IncidentId): EvidenceDetails
    suspend fun upload(id: IncidentId, file: EvidenceFile): EvidenceMetadata
    suspend fun download(id: IncidentId): EvidenceFile
    suspend fun remove(id: IncidentId)
}
interface EvidenceFiles {
    suspend fun read(source: String): EvidenceFile
    suspend fun open(file: EvidenceFile)
    fun clear()
}
