package com.nexorape.safework.notificationmanagement.infrastructure.push

import android.app.PendingIntent
import android.content.Intent
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import com.google.firebase.messaging.FirebaseMessagingService
import com.google.firebase.messaging.RemoteMessage
import com.nexorape.safework.MainActivity
import com.nexorape.safework.SafeWorkApplication
import com.nexorape.safework.R
import kotlinx.coroutines.*

class SafeWorkMessagingService : FirebaseMessagingService() {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    override fun onNewToken(token: String) {
        scope.launch {
            try { (application as SafeWorkApplication).graph.push.registerToken(token) }
            catch (e: CancellationException) { throw e }
            catch (_: Exception) { }
        }
    }
    override fun onMessageReceived(message: RemoteMessage) {
        val graph = (application as SafeWorkApplication).graph
        graph.push.changed()
        scope.launch {
            if (runCatching { graph.sessions.read() }.getOrNull() == null) return@launch
            val manager = NotificationManagerCompat.from(this@SafeWorkMessagingService)
            if (!manager.areNotificationsEnabled()) return@launch
            val open = PendingIntent.getActivity(this@SafeWorkMessagingService, 0,
                Intent(this@SafeWorkMessagingService, MainActivity::class.java), PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
            val notification = NotificationCompat.Builder(this@SafeWorkMessagingService, "safework_updates")
                .setSmallIcon(R.drawable.ic_safework).setContentTitle("SafeWork")
                .setContentText(getString(R.string.push_generic_update)).setContentIntent(open).setAutoCancel(true).build()
            try { manager.notify(message.data["notificationId"].orEmpty().hashCode(), notification) } catch (_: SecurityException) { }
        }
    }
    override fun onDestroy() { scope.cancel(); super.onDestroy() }
}
