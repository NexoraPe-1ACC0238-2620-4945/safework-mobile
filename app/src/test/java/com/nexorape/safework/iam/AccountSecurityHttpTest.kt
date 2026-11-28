package com.nexorape.safework.iam

import com.nexorape.safework.core.network.*
import com.nexorape.safework.iam.application.AccountSecurityUseCases
import com.nexorape.safework.iam.infrastructure.http.HttpAccountSecurityRepository
import com.nexorape.safework.iam.domain.repositories.*
import kotlinx.coroutines.runBlocking
import okhttp3.mockwebserver.*
import org.junit.*
import org.junit.Assert.*

class AccountSecurityHttpTest {
    private lateinit var server: MockWebServer
    private lateinit var useCases: AccountSecurityUseCases
    @Before fun setup() {
        server = MockWebServer().apply { start(java.net.InetAddress.getByName("127.0.0.1"), 0) }
        val store = MemorySessions()
        val api = ApiClient("http://127.0.0.1:${server.port}/", true, store)
        runBlocking { store.write(SessionCredential("synthetic", api.baseUrl)) }
        useCases = AccountSecurityUseCases(HttpAccountSecurityRepository(api))
    }
    @After fun close() { server.shutdown() }
    @Test fun publicRecoveryAcceptsEmptyResponsesWithoutSendingBearer() = runBlocking {
        server.enqueue(MockResponse().setResponseCode(202))
        useCases.requestReset("Worker@Example.Test")
        val request = server.takeRequest()
        assertNull(request.getHeader("Authorization"))
        assertEquals("/api/v1/authentication/password-reset/request", request.path)
        assertTrue(request.body.readUtf8().contains("worker@example.test"))
        server.enqueue(MockResponse().setResponseCode(204))
        useCases.confirmReset("worker@example.test", "A".repeat(43), "valid new password")
        assertNull(server.takeRequest().getHeader("Authorization"))
    }
    @Test fun missingDeliveryAndBadCodesCannotReportSuccess() = runBlocking {
        server.enqueue(MockResponse().setResponseCode(503))
        try { useCases.requestReset("worker@example.test"); fail("Expected unavailable delivery") }
        catch (e: IdentityException) { assertEquals(IdentityFailure.SERVICE_UNAVAILABLE, e.reason) }
        try { useCases.confirmReset("worker@example.test", "bad", "short"); fail("Expected validation") }
        catch (e: IdentityException) { assertEquals(IdentityFailure.INVALID_INPUT, e.reason) }
        assertEquals(1, server.requestCount)
    }
    @Test fun verificationStatusUsesExistingBearerAndStrictBooleanFields() = runBlocking {
        server.enqueue(MockResponse().setBody("""{"verified":true,"emailDeliveryAvailable":false}"""))
        assertTrue(useCases.verificationStatus().verified)
        assertEquals("Bearer synthetic", server.takeRequest().getHeader("Authorization"))
        server.enqueue(MockResponse().setBody("""{"verified":"true","emailDeliveryAvailable":false}"""))
        try { useCases.verificationStatus(); fail("Expected malformed response") }
        catch (e: IdentityException) { assertEquals(IdentityFailure.INVALID_RESPONSE, e.reason) }
    }
}
