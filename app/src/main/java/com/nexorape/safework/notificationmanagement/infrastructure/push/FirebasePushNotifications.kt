package com.nexorape.safework.notificationmanagement.infrastructure.push

import android.app.*
import android.content.Context
import androidx.core.app.NotificationManagerCompat
import com.google.android.gms.tasks.Task
import com.google.firebase.FirebaseApp
import com.google.firebase.messaging.FirebaseMessaging
import com.google.gson.JsonObject
import com.nexorape.safework.BuildConfig
import com.nexorape.safework.core.network.*
import com.nexorape.safework.notificationmanagement.domain.repositories.*
import kotlinx.coroutines.*
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException

class FirebasePushNotifications(private val context: Context, private val api: ApiClient,
    private val sessions: SessionStore) : PushNotifications {
    override val configured = BuildConfig.FIREBASE_CONFIGURED
    private val listeners = java.util.concurrent.CopyOnWriteArraySet<() -> Unit>()
    override fun listen(listener: () -> Unit): AutoCloseable {
        listeners.add(listener)
        return AutoCloseable { listeners.remove(listener) }
    }
    private var lastToken: String? = null
    init {
        context.getSystemService(NotificationManager::class.java).createNotificationChannel(
            NotificationChannel("safework_updates", "SafeWork", NotificationManager.IMPORTANCE_DEFAULT))
        if (configured && FirebaseApp.getApps(context).isEmpty()) FirebaseApp.initializeApp(context)
    }
    fun changed() {
        android.os.Handler(android.os.Looper.getMainLooper()).post { listeners.forEach { it() } }
    }
    suspend fun registerToken(token: String) = request {
        if (!configured || sessions.read() == null) return@request
        api.request("PUT", "api/v1/notifications/push-device",
            JsonObject().apply { addProperty("token", token) }.toString(), expected = 204)
        lastToken = token
    }
    override suspend fun enable() = request {
        if (!configured) throw NotificationException(NotificationFailure.SERVICE_UNAVAILABLE)
        if (!NotificationManagerCompat.from(context).areNotificationsEnabled())
            throw NotificationException(NotificationFailure.PERMISSION_DENIED)
        val available = api.request("GET", "api/v1/notifications/push-status")!!.asJsonObject["available"].asBoolean
        if (!available) throw NotificationException(NotificationFailure.SERVICE_UNAVAILABLE)
        val messaging = FirebaseMessaging.getInstance()
        messaging.isAutoInitEnabled = true
        registerToken(messaging.token.awaitResult())
    }
    override suspend fun disable() = request {
        if (!configured) return@request
        val messaging = FirebaseMessaging.getInstance()
        try {
            lastToken?.let { token ->
                if (sessions.read() != null) api.request("DELETE", "api/v1/notifications/push-device",
                    JsonObject().apply { addProperty("token", token) }.toString(), expected = 204)
            }
        } finally {
            messaging.isAutoInitEnabled = false
            messaging.deleteToken().awaitResult()
            lastToken = null
        }
    }
    private suspend fun <T> request(action: suspend () -> T): T = withContext(Dispatchers.IO) {
        try { action() }
        catch (e: CancellationException) { throw e }
        catch (e: NotificationException) { throw e }
        catch (_: SessionStorageException) { throw NotificationException(NotificationFailure.STORAGE) }
        catch (e: ApiException) { throw NotificationException(NotificationFailure.entries.find { it.name == e.code } ?: NotificationFailure.SERVER) }
        catch (_: Exception) { throw NotificationException(NotificationFailure.SERVICE_UNAVAILABLE) }
    }
    private suspend fun <T> Task<T>.awaitResult(): T = suspendCancellableCoroutine { continuation ->
        addOnSuccessListener { if (continuation.isActive) continuation.resume(it) }
        addOnFailureListener { if (continuation.isActive) continuation.resumeWithException(it) }
        addOnCanceledListener { continuation.cancel() }
    }
}
