package com.nexorape.safework.incidentmanagement.infrastructure.http
import com.google.gson.*
import com.nexorape.safework.core.network.*
import com.nexorape.safework.incidentmanagement.domain.model.IncidentId
import com.nexorape.safework.incidentmanagement.domain.repositories.*
import kotlinx.coroutines.*
import java.time.OffsetDateTime
import java.util.Base64

class HttpEvidenceRepository(private val api: ApiClient) : EvidenceRepository {
    private fun path(id: IncidentId) = "api/v1/incidents/${id.value}/evidence"
    override suspend fun details(id: IncidentId): EvidenceDetails = request {
        val json = api.request("GET", path(id))!!.asJsonObject
        val editable = json["canEdit"].also { require(it.isJsonPrimitive && it.asJsonPrimitive.isBoolean) }.asBoolean
        EvidenceDetails(editable, json["file"]?.takeUnless { it.isJsonNull }?.let(::metadata))
    }
    override suspend fun upload(id: IncidentId, file: EvidenceFile): EvidenceMetadata = request {
        val body = JsonObject().apply {
            addProperty("filename", file.filename); addProperty("contentType", file.contentType)
            addProperty("data", Base64.getEncoder().encodeToString(file.bytes))
        }
        metadata(api.request("POST", path(id), body.toString(), expected = 201)!!)
    }
    override suspend fun download(id: IncidentId): EvidenceFile = request {
        val json = api.request("GET", path(id) + "/content")!!.asJsonObject
        val meta = metadata(json["metadata"])
        val bytes = Base64.getDecoder().decode(json["data"].asString)
        require(bytes.size == meta.size)
        EvidenceFile(meta.filename, meta.contentType, bytes)
    }
    override suspend fun remove(id: IncidentId): Unit = request { api.request("DELETE", path(id), expected = 204); Unit }
    private fun metadata(value: JsonElement): EvidenceMetadata {
        val json = value.asJsonObject
        fun text(key: String) = json[key].also { require(it.isJsonPrimitive && it.asJsonPrimitive.isString) }.asString
        val type = text("contentType")
        val size = json["size"].asInt
        require(type in evidenceTypes && size in 1..EVIDENCE_MAX_BYTES)
        return EvidenceMetadata(text("filename"), type, size, OffsetDateTime.parse(text("uploadedAt")).toInstant())
    }
    private suspend fun <T> request(action: suspend () -> T): T = withContext(Dispatchers.IO) {
        try { action() }
        catch (e: CancellationException) { throw e }
        catch (_: SessionStorageException) { throw IncidentException(IncidentFailure.STORAGE) }
        catch (e: ApiException) { throw IncidentException(IncidentFailure.entries.find { it.name == e.code } ?: IncidentFailure.SERVER) }
        catch (_: RuntimeException) { throw IncidentException(IncidentFailure.INVALID_RESPONSE) }
    }
}
