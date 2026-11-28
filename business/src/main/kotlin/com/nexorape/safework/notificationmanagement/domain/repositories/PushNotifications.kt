package com.nexorape.safework.notificationmanagement.domain.repositories
interface PushNotifications {
    val configured: Boolean
    fun listen(listener: () -> Unit): AutoCloseable
    suspend fun enable()
    suspend fun disable()
}
