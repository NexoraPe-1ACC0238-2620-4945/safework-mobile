package com.nexorape.safework.notificationmanagement.application
import com.nexorape.safework.iam.domain.model.UserProfile
import com.nexorape.safework.notificationmanagement.domain.repositories.*
class PushUseCases(private val notifications: PushNotifications) {
    val configured get() = notifications.configured
    fun listen(listener: () -> Unit) = notifications.listen(listener)
    suspend fun enable(actor: UserProfile) {
        if (!actor.canAccessCompany) throw NotificationException(NotificationFailure.FORBIDDEN)
        notifications.enable()
    }
    suspend fun disable() = notifications.disable()
}
