package com.nexorape.safework.incidentmanagement.application

import com.nexorape.safework.iam.domain.model.*
import com.nexorape.safework.incidentmanagement.domain.model.*
import com.nexorape.safework.incidentmanagement.domain.repositories.*

class IncidentHandlingUseCases(private val repository: IncidentHandlingRepository) {
    suspend fun ownAssignments(actor: UserProfile): List<Assignment> {
        if (!actor.canAccessCompany) failure(IncidentFailure.FORBIDDEN)
        return repository.ownAssignments().also { list ->
            if (list.any { it.responsibleId != actor.id }) failure(IncidentFailure.INVALID_RESPONSE)
        }
    }
    suspend fun assignment(id: AssignmentId, actor: UserProfile): Assignment {
        if (!actor.canAccessCompany) failure(IncidentFailure.FORBIDDEN)
        return repository.assignment(id).also {
            if (it.id != id || it.responsibleId != actor.id) failure(IncidentFailure.INVALID_RESPONSE)
        }
    }
    suspend fun take(incident: Incident, actor: UserProfile): Assignment = assign(incident, actor, actor.id)
    suspend fun assign(incident: Incident, actor: UserProfile, member: UserId): Assignment {
        employer(actor); sameCompany(incident, actor)
        if (incident.status != IncidentStatus.OPEN) failure(IncidentFailure.STATE_CONFLICT)
        return (if (member == actor.id) repository.take(incident.id) else repository.assign(incident.id, member)).also {
            if (it.incidentId != incident.id || it.responsibleId != member || it.status != IncidentStatus.ASSIGNED)
                failure(IncidentFailure.INVALID_RESPONSE)
        }
    }
    suspend fun reassign(incident: Incident, actor: UserProfile, member: UserId): Incident {
        employer(actor); sameCompany(incident, actor)
        if (incident.status !in listOf(IncidentStatus.ASSIGNED, IncidentStatus.IN_PROGRESS)) failure(IncidentFailure.STATE_CONFLICT)
        return checked(incident, repository.reassign(incident.id, member), IncidentStatus.ASSIGNED).also {
            if (it.assigneeId != member) failure(IncidentFailure.INVALID_RESPONSE)
        }
    }
    suspend fun start(incident: Incident, assignment: Assignment, actor: UserProfile): Incident {
        sameCompany(incident, actor)
        if (assignment.responsibleId != actor.id || assignment.incidentId != incident.id) failure(IncidentFailure.FORBIDDEN)
        if (incident.status != IncidentStatus.ASSIGNED || assignment.status != incident.status) failure(IncidentFailure.STATE_CONFLICT)
        return checked(incident, repository.start(incident.id), IncidentStatus.IN_PROGRESS)
    }
    // The old signature delegates to employer review; an employer need not be the assignee.
    @Suppress("UNUSED_PARAMETER")
    suspend fun close(incident: Incident, assignment: Assignment, actor: UserProfile): Incident = approve(incident, actor)
    suspend fun approve(incident: Incident, actor: UserProfile): Incident {
        employer(actor); sameCompany(incident, actor)
        if (incident.status != IncidentStatus.PENDING_REVIEW) failure(IncidentFailure.STATE_CONFLICT)
        return checked(incident, repository.close(incident.id), IncidentStatus.CLOSED)
    }
    suspend fun submit(incident: Incident, actor: UserProfile, text: String): Incident {
        sameCompany(incident, actor)
        if (incident.assigneeId != actor.id) failure(IncidentFailure.FORBIDDEN)
        if (incident.status != IncidentStatus.IN_PROGRESS) failure(IncidentFailure.STATE_CONFLICT)
        return checked(incident, repository.submit(incident.id, validated(text, 4000)), IncidentStatus.PENDING_REVIEW)
    }
    suspend fun returnResolution(incident: Incident, actor: UserProfile, reason: String): Incident {
        employer(actor); sameCompany(incident, actor)
        if (incident.status != IncidentStatus.PENDING_REVIEW) failure(IncidentFailure.STATE_CONFLICT)
        return checked(incident, repository.returnResolution(incident.id, validated(reason, 2000)), IncidentStatus.IN_PROGRESS)
    }
    fun participant(incident: Incident, actor: UserProfile): Boolean = actor.canAccessCompany && incident.companyId == actor.companyId &&
        (actor.isEmployer || actor.id == incident.reporterId || actor.id == incident.assigneeId)
    suspend fun activity(incident: Incident, actor: UserProfile, page: Int): List<IncidentActivity> {
        sameCompany(incident, actor)
        if (!participant(incident, actor)) failure(IncidentFailure.FORBIDDEN)
        if (page !in 0..10000) failure(IncidentFailure.INVALID_INPUT)
        return repository.activity(incident.id, page)
    }
    suspend fun comment(incident: Incident, actor: UserProfile, text: String) {
        sameCompany(incident, actor)
        if (!participant(incident, actor)) failure(IncidentFailure.FORBIDDEN)
        repository.comment(incident.id, validated(text, 2000))
    }
    suspend fun members(incident: Incident, actor: UserProfile): List<AssigneeOption> {
        employer(actor); sameCompany(incident, actor)
        val all = mutableListOf<AssigneeOption>()
        for (page in 0..10000) {
            val rows = repository.members(incident.id, page)
            all.addAll(rows)
            if (rows.size < 20) return all.distinctBy { it.id }
        }
        failure(IncidentFailure.INVALID_RESPONSE)
    }
    private fun validated(text: String, max: Int): String {
        val value = text.trim()
        if (value.isBlank() || value.codePointCount(0, value.length) > max) failure(IncidentFailure.INVALID_INPUT)
        return value
    }
    private fun checked(incident: Incident, response: Incident, next: IncidentStatus): Incident {
        if (response.id != incident.id || response.companyId != incident.companyId || response.status != next || response.reporterId != incident.reporterId)
            failure(IncidentFailure.INVALID_RESPONSE)
        return response
    }
    private fun employer(actor: UserProfile) { if (!actor.isEmployer) failure(IncidentFailure.FORBIDDEN) }
    private fun sameCompany(incident: Incident, actor: UserProfile) {
        if (!actor.canAccessCompany) failure(IncidentFailure.FORBIDDEN)
        if (incident.companyId != actor.companyId) failure(IncidentFailure.NOT_FOUND)
    }
    private fun failure(reason: IncidentFailure): Nothing = throw IncidentException(reason)
}
