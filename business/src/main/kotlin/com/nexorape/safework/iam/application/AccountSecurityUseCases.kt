package com.nexorape.safework.iam.application

import com.nexorape.safework.iam.domain.model.*
import com.nexorape.safework.iam.domain.repositories.*

class AccountSecurityUseCases(private val repository: AccountSecurityRepository) {
    suspend fun requestReset(email: String) = validated { repository.requestReset(EmailAddress.of(email).value) }
    suspend fun confirmReset(email: String, code: String, password: String) = validated {
        repository.confirmReset(EmailAddress.of(email).value, code(code), Password.forRegistration(password).value)
    }
    suspend fun verificationStatus() = repository.verificationStatus()
    suspend fun requestVerification() = repository.requestVerification()
    suspend fun confirmVerification(code: String) = validated { repository.confirmVerification(code(code)) }
    private fun code(value: String) = value.trim().also { require(Regex("[A-Za-z0-9_-]{43}").matches(it)) }
    private suspend fun <T> validated(action: suspend () -> T): T = try { action() }
        catch (_: IllegalArgumentException) { throw IdentityException(IdentityFailure.INVALID_INPUT) }
}
