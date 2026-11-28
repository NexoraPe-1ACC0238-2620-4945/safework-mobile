package com.nexorape.safework.incidentmanagement

import com.nexorape.safework.core.network.*
import com.nexorape.safework.iam.MemorySessions
import com.nexorape.safework.incidentmanagement.domain.model.IncidentId
import com.nexorape.safework.incidentmanagement.domain.repositories.*
import com.nexorape.safework.incidentmanagement.infrastructure.http.HttpEvidenceRepository
import kotlinx.coroutines.runBlocking
import okhttp3.mockwebserver.*
import org.junit.*
import org.junit.Assert.*
import java.util.Base64

class EvidenceHttpTest {
    private lateinit var server: MockWebServer
    private lateinit var repository: HttpEvidenceRepository
    @Before fun setup() {
        server = MockWebServer().apply { start(java.net.InetAddress.getByName("127.0.0.1"), 0) }
        val store = MemorySessions()
        val api = ApiClient("http://127.0.0.1:${server.port}/", true, store)
        runBlocking { store.write(SessionCredential("synthetic", api.baseUrl)) }
        repository = HttpEvidenceRepository(api)
    }
    @After fun close() { server.shutdown() }
    private fun metadata(size: Int) = """{"filename":"fixture.pdf","contentType":"application/pdf","size":$size,"uploadedAt":"2026-01-01T00:00:00Z"}"""
    @Test fun boundedEvidenceDownloadCanExceedTheOrdinaryJsonLimit() = runBlocking {
        val content = ByteArray(1_048_577) { 42 }
        val data = Base64.getEncoder().encodeToString(content)
        server.enqueue(MockResponse().setBody("""{"metadata":${metadata(content.size)},"data":"$data"}"""))
        val result = repository.download(IncidentId(4))
        assertArrayEquals(content, result.bytes)
        val request = server.takeRequest()
        assertEquals("/api/v1/incidents/4/evidence/content", request.path)
        assertEquals("Bearer synthetic", request.getHeader("Authorization"))
    }
    @Test fun mismatchedDownloadMetadataAndOversizedUploadsAreErrors() = runBlocking {
        server.enqueue(MockResponse().setBody("""{"metadata":${metadata(50)},"data":"JVBERi0="}"""))
        try { repository.download(IncidentId(4)); fail("Expected mismatch") }
        catch (e: IncidentException) { assertEquals(IncidentFailure.INVALID_RESPONSE, e.reason) }
        server.enqueue(MockResponse().setResponseCode(413))
        try { repository.upload(IncidentId(4), EvidenceFile("fixture.pdf", "application/pdf", "%PDF-".toByteArray())); fail("Expected size rejection") }
        catch (e: IncidentException) { assertEquals(IncidentFailure.FILE_TOO_LARGE, e.reason) }
    }
}
