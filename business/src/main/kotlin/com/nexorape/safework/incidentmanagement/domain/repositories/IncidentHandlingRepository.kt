package com.nexorape.safework.incidentmanagement.domain.repositories

import com.nexorape.safework.incidentmanagement.domain.model.*
import com.nexorape.safework.iam.domain.model.*

/** Incident-specific responsibility, discussion and employer review. */
interface IncidentHandlingRepository {
    suspend fun ownAssignments(): List<Assignment>
    suspend fun assignment(id: AssignmentId): Assignment
    suspend fun take(id: IncidentId): Assignment
    suspend fun start(id: IncidentId): Incident
    suspend fun close(id: IncidentId): Incident
    suspend fun assign(id: IncidentId, member: UserId): Assignment = throw IncidentException(IncidentFailure.NOT_CONFIGURED)
    suspend fun reassign(id: IncidentId, member: UserId): Incident = throw IncidentException(IncidentFailure.NOT_CONFIGURED)
    suspend fun submit(id: IncidentId, text: String): Incident = throw IncidentException(IncidentFailure.NOT_CONFIGURED)
    suspend fun returnResolution(id: IncidentId, reason: String): Incident = throw IncidentException(IncidentFailure.NOT_CONFIGURED)
    suspend fun activity(id: IncidentId, page: Int): List<IncidentActivity> = throw IncidentException(IncidentFailure.NOT_CONFIGURED)
    suspend fun comment(id: IncidentId, text: String): Unit = throw IncidentException(IncidentFailure.NOT_CONFIGURED)
    suspend fun members(incident: IncidentId, page: Int): List<AssigneeOption> = throw IncidentException(IncidentFailure.NOT_CONFIGURED)
}
