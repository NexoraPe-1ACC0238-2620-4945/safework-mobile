package com.nexorape.safework.iam.infrastructure.http

import com.google.gson.JsonElement
import com.google.gson.JsonObject
import com.nexorape.safework.core.network.*
import com.nexorape.safework.iam.domain.repositories.*
import kotlinx.coroutines.*

class HttpAccountSecurityRepository(private val api: ApiClient) : AccountSecurityRepository {
    override suspend fun requestReset(email: String): Unit = request {
        api.request("POST", "api/v1/authentication/password-reset/request",
            body("emailAddress" to email), authenticated = false, expected = 202); Unit
    }
    override suspend fun confirmReset(email: String, code: String, password: String): Unit = request {
        api.request("POST", "api/v1/authentication/password-reset/confirm",
            body("emailAddress" to email, "code" to code, "password" to password), authenticated = false, expected = 204); Unit
    }
    override suspend fun verificationStatus(): VerificationStatus = request {
        status(api.request("GET", "api/v1/users/me/email-verification")!!)
    }
    override suspend fun requestVerification(): Unit = request {
        api.request("POST", "api/v1/users/me/email-verification/request", expected = 202); Unit
    }
    override suspend fun confirmVerification(code: String): VerificationStatus = request {
        status(api.request("POST", "api/v1/users/me/email-verification/confirm", body("code" to code))!!)
    }
    private fun body(vararg values: Pair<String, String>) = JsonObject().apply {
        values.forEach { (key, value) -> addProperty(key, value) }
    }.toString()
    private fun status(value: JsonElement): VerificationStatus {
        val json = value.asJsonObject
        fun flag(key: String) = json[key].also { require(it.isJsonPrimitive && it.asJsonPrimitive.isBoolean) }.asBoolean
        return VerificationStatus(flag("verified"), flag("emailDeliveryAvailable"))
    }
    private suspend fun <T> request(action: suspend () -> T): T = withContext(Dispatchers.IO) {
        try { action() }
        catch (e: CancellationException) { throw e }
        catch (_: SessionStorageException) { throw IdentityException(IdentityFailure.STORAGE) }
        catch (e: ApiException) { throw IdentityException(IdentityFailure.entries.find { it.name == e.code } ?: IdentityFailure.SERVER) }
        catch (_: RuntimeException) { throw IdentityException(IdentityFailure.INVALID_RESPONSE) }
    }
}
