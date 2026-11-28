package com.nexorape.safework.iam.domain.repositories

data class VerificationStatus(val verified: Boolean, val emailDeliveryAvailable: Boolean)
interface AccountSecurityRepository {
    suspend fun requestReset(email: String)
    suspend fun confirmReset(email: String, code: String, password: String)
    suspend fun verificationStatus(): VerificationStatus
    suspend fun requestVerification()
    suspend fun confirmVerification(code: String): VerificationStatus
}
