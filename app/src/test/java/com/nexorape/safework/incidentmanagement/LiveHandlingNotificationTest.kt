package com.nexorape.safework.incidentmanagement

import com.nexorape.safework.core.network.*
import com.nexorape.safework.iam.LocalAccount
import com.nexorape.safework.incidentmanagement.application.*
import com.nexorape.safework.incidentmanagement.domain.model.*
import com.nexorape.safework.incidentmanagement.infrastructure.http.*
import com.nexorape.safework.notificationmanagement.application.NotificationUseCases
import com.nexorape.safework.notificationmanagement.infrastructure.http.HttpNotificationRepository
import kotlinx.coroutines.runBlocking
import org.junit.Assert.*
import org.junit.Assume.assumeTrue
import org.junit.Test

class LiveHandlingNotificationTest {
    @Test fun responsibleTransitionsForeignCompanyAndRecipientIsolation() = runBlocking {
        val url = System.getenv("SAFEWORK_LIVE_API_URL")
        assumeTrue("Explicit isolated local backend required", !url.isNullOrBlank())
        val employer = LocalAccount(url!!).register().createCompany()
        val worker = LocalAccount(url).register().join(employer)
        val peer = LocalAccount(url).register().join(employer)
        val foreign = LocalAccount(url).register().createCompany()
        val queries = IncidentUseCases(HttpIncidentRepository(worker.api))
        val handling = IncidentHandlingUseCases(HttpIncidentHandlingRepository(employer.api))
        val incident = queries.report("Synthetic handling hazard", "Fictional obstruction", "Synthetic room", worker.user)
        val evidence = HttpEvidenceRepository(worker.api)
        val file = com.nexorape.safework.incidentmanagement.domain.repositories.EvidenceFile(
            "fixture.pdf", "application/pdf", "%PDF-1.7\nSynthetic fixture\n%%EOF".toByteArray())
        assertTrue(evidence.details(incident.id).canEdit)
        evidence.upload(incident.id, file)
        assertArrayEquals(file.bytes, HttpEvidenceRepository(employer.api).download(incident.id).bytes)
        rejected(foreign.api, "GET", "api/v1/incidents/${incident.id.value}/evidence/content", 404)
        evidence.remove(incident.id)
        assertNull(evidence.details(incident.id).file)
        val assignment = handling.assign(incident, employer.user, worker.user.id)
        val workerHandling = IncidentHandlingUseCases(HttpIncidentHandlingRepository(worker.api))
        val assigned = queries.detail(incident.id, worker.user)
        rejected(peer.api, "POST", "api/v1/incidents/${incident.id.value}/start", 403)
        rejected(foreign.api, "GET", "api/v1/incidents/${incident.id.value}", 404)
        rejected(employer.api, "POST", "api/v1/incidents/${incident.id.value}/close", 409)
        val owned = workerHandling.ownAssignments(worker.user).single { it.incidentId == incident.id }
        workerHandling.comment(assigned, worker.user, "Inspection started")
        val started = workerHandling.start(assigned, owned, worker.user)
        assertEquals(IncidentStatus.IN_PROGRESS, started.status)
        val pending = workerHandling.submit(started, worker.user, "First resolution")
        assertEquals(IncidentStatus.PENDING_REVIEW, pending.status)
        val returned = handling.returnResolution(pending, employer.user, "Recheck hazard")
        val revised = workerHandling.submit(returned, worker.user, "Updated resolution")
        val closed = handling.approve(revised, employer.user)
        assertTrue(workerHandling.activity(closed, worker.user, 0).any { it.type == "RESOLUTION_RETURNED" })
        assertEquals(IncidentStatus.CLOSED, closed.status)
        assertNotNull(workerHandling.assignment(assignment.id, worker.user).completionDate)
        rejected(employer.api, "POST", "api/v1/incidents/${incident.id.value}/close", 409)
        suspend fun notifications(member: LocalAccount) = NotificationUseCases(HttpNotificationRepository(member.api)).query(member.user)
        val reporterNotifications = notifications(worker)
        val responsibleNotifications = notifications(employer)
        assertTrue(reporterNotifications.isNotEmpty())
        assertTrue(responsibleNotifications.isNotEmpty())
        assertTrue(reporterNotifications.map { it.id }.intersect(responsibleNotifications.map { it.id }.toSet()).isEmpty())
        assertTrue(notifications(peer).isEmpty())
        assertTrue(notifications(foreign).isEmpty())
        val inbox = NotificationUseCases(HttpNotificationRepository(worker.api))
        val read = inbox.markRead(worker.user, reporterNotifications.first().id)
        assertTrue(read.isRead)
        assertTrue(inbox.query(worker.user).first { it.id == read.id }.isRead)
        listOf(worker, employer, peer, foreign).forEach { it.iam.logout() }
        println("LIVE_SELF_SERVICE_HANDLING_NOTIFICATIONS_PASSED")
    }
    private suspend fun rejected(api: ApiClient, method: String, path: String, expected: Int) {
        try { api.request(method, path); fail("Server accepted forbidden/conflicting operation") }
        catch (e: ApiException) { assertEquals(expected, e.status) }
    }
}
