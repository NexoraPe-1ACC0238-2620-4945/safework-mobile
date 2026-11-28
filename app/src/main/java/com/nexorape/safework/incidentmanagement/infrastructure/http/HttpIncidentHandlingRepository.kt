package com.nexorape.safework.incidentmanagement.infrastructure.http

import com.google.gson.Gson
import com.google.gson.JsonElement
import com.nexorape.safework.core.network.ApiClient
import com.nexorape.safework.iam.domain.model.*
import com.nexorape.safework.incidentmanagement.domain.model.*
import com.nexorape.safework.incidentmanagement.domain.repositories.IncidentHandlingRepository
import java.time.OffsetDateTime

class HttpIncidentHandlingRepository(private val api: ApiClient) : IncidentHandlingRepository {
    override suspend fun ownAssignments() = incidentCall {
        api.request("GET", "api/v1/assignments")!!.asJsonArray.map(AssignmentDto::toDomain)
    }
    override suspend fun assignment(id: AssignmentId) = incidentCall {
        AssignmentDto.toDomain(api.request("GET", "api/v1/assignments/${id.value}")!!)
    }
    override suspend fun take(id: IncidentId) = incidentCall {
        AssignmentDto.toDomain(api.request("POST", "api/v1/assignments", Gson().toJson(mapOf("incidentId" to id.value)), expected = 201)!!)
    }
    override suspend fun start(id: IncidentId) = incidentCall {
        IncidentDto.toDomain(api.request("POST", "api/v1/incidents/${id.value}/start")!!)
    }
    override suspend fun close(id: IncidentId) = incidentCall {
        IncidentDto.toDomain(api.request("POST", "api/v1/incidents/${id.value}/close")!!)
    }
    override suspend fun assign(id: IncidentId, member: UserId) = incidentCall {
        AssignmentDto.toDomain(api.request("POST", "api/v1/assignments",
            Gson().toJson(mapOf("incidentId" to id.value, "assigneeId" to member.value)), expected = 201)!!)
    }
    private suspend fun action(id: IncidentId, operation: String, body: Map<String, Any>) = incidentCall {
        IncidentDto.toDomain(api.request("POST", "api/v1/incidents/${id.value}/$operation", Gson().toJson(body))!!)
    }
    override suspend fun reassign(id: IncidentId, member: UserId) = action(id, "reassign", mapOf("assigneeId" to member.value))
    override suspend fun submit(id: IncidentId, text: String) = action(id, "resolution", mapOf("text" to text))
    override suspend fun returnResolution(id: IncidentId, reason: String) = action(id, "return", mapOf("reason" to reason))
    override suspend fun comment(id: IncidentId, text: String): Unit = incidentCall {
        api.request("POST", "api/v1/incidents/${id.value}/comments", Gson().toJson(mapOf("text" to text)), expected = 201)
        Unit
    }
    override suspend fun activity(id: IncidentId, page: Int) = incidentCall {
        api.request("GET", "api/v1/incidents/${id.value}/activity", query = mapOf("page" to "$page"))!!.asJsonArray.map { value ->
            val j = value.asJsonObject
            fun number(key: String) = j[key].asBigDecimal.longValueExact().also { require(it > 0) }
            fun text(key: String) = j[key].also { require(it.isJsonPrimitive && it.asJsonPrimitive.isString) }.asString
            fun member(key: String) = j[key]?.takeUnless { it.isJsonNull }?.let { UserId(it.asBigDecimal.longValueExact()) }
            IncidentActivity(number("id"), UserId(number("actorId")), text("actorName"), text("eventType"),
                j["details"]?.takeUnless { it.isJsonNull }?.let { text("details") },
                OffsetDateTime.parse(text("occurredAt")).toInstant(), member("relatedUserId"), member("previousUserId"))
        }
    }
    override suspend fun members(incident: IncidentId, page: Int) = incidentCall {
        api.request("GET", "api/v1/incidents/${incident.value}/assignees", query = mapOf("page" to "$page"))!!.asJsonArray.map {
            val j = it.asJsonObject
            AssigneeOption(UserId(j["id"].asBigDecimal.longValueExact()), j["fullName"].also { value -> require(value.asJsonPrimitive.isString) }.asString)
        }
    }
}

internal object AssignmentDto {
    fun toDomain(value: JsonElement): Assignment {
        val json = value.asJsonObject
        fun id(key: String) = json[key].asBigDecimal.longValueExact().also { require(it > 0) }
        fun string(key: String) = json[key].also { require(it.isJsonPrimitive && it.asJsonPrimitive.isString) }.asString
        return Assignment(AssignmentId(id("id")), IncidentId(id("incidentId")), UserId(id("userId")), string("incidentTitle"),
            IncidentStatus.valueOf(string("status")), OffsetDateTime.parse(string("assignedAt")).toInstant(),
            AssignmentPriority.valueOf(string("priority")), json["completionDate"]?.takeUnless { it.isJsonNull }?.asString?.let { OffsetDateTime.parse(it).toInstant() })
    }
}
