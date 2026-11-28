package com.nexorape.safework.notificationmanagement.infrastructure.http

import com.google.gson.JsonElement
import com.nexorape.safework.core.network.*
import com.nexorape.safework.notificationmanagement.domain.model.UserNotification
import com.nexorape.safework.notificationmanagement.domain.repositories.*
import kotlinx.coroutines.*
import java.time.OffsetDateTime
import java.util.UUID

class HttpNotificationRepository(private val api: ApiClient) : NotificationRepository {
    override suspend fun ownNotifications(): List<UserNotification> = request {
        api.request("GET", "api/v1/notifications/my-notifications")!!.asJsonArray.map(::decode)
    }

    override suspend fun markRead(id: UUID): UserNotification = request {
        decode(api.request("PATCH", "api/v1/notifications/$id/read")!!).also {
            require(it.id == id && it.isRead)
        }
    }

    private fun decode(value: JsonElement): UserNotification {
        val json = value.asJsonObject
        fun string(key: String) = json[key].also { require(it.isJsonPrimitive && it.asJsonPrimitive.isString) }.asString
        val read = json["isRead"].also { require(it.isJsonPrimitive && it.asJsonPrimitive.isBoolean) }.asBoolean
        return UserNotification(UUID.fromString(string("id")), string("subject"), string("body"),
            OffsetDateTime.parse(string("createdAt")).toInstant(), read)
    }

    private suspend fun <T> request(action: suspend () -> T): T = withContext(Dispatchers.IO) {
        try { action() }
        catch (e: CancellationException) { throw e }
        catch (_: SessionStorageException) { throw NotificationException(NotificationFailure.STORAGE) }
        catch (e: ApiException) { throw NotificationException(NotificationFailure.entries.find { it.name == e.code } ?: NotificationFailure.SERVER) }
        catch (_: RuntimeException) { throw NotificationException(NotificationFailure.INVALID_RESPONSE) }
    }
}
