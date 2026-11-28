package com.nexorape.safework.incidentmanagement.domain.model

import com.nexorape.safework.iam.domain.model.UserId
import java.time.Instant

data class IncidentActivity(val id: Long, val actorId: UserId, val actorName: String, val type: String,
    val details: String?, val occurredAt: Instant, val relatedUserId: UserId?, val previousUserId: UserId?)
data class AssigneeOption(val id: UserId, val name: String)
