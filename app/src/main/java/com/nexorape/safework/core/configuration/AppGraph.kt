package com.nexorape.safework.core.configuration

import android.content.Context
import com.nexorape.safework.BuildConfig
import com.nexorape.safework.core.network.ApiClient
import com.nexorape.safework.iam.application.IdentityUseCases
import com.nexorape.safework.iam.infrastructure.http.HttpIdentityRepository
import com.nexorape.safework.iam.infrastructure.persistence.EncryptedSessionStore

class AppGraph(context: Context) {
    val sessions = EncryptedSessionStore(context.applicationContext)
    val api = ApiClient(BuildConfig.API_URL, BuildConfig.DEBUG, sessions)
    val identity = IdentityUseCases(HttpIdentityRepository(api, sessions))
    val push = com.nexorape.safework.notificationmanagement.infrastructure.push.FirebasePushNotifications(context.applicationContext, api, sessions)
    val pushCases = com.nexorape.safework.notificationmanagement.application.PushUseCases(push)
    val evidence = com.nexorape.safework.incidentmanagement.application.EvidenceUseCases(
        com.nexorape.safework.incidentmanagement.infrastructure.http.HttpEvidenceRepository(api))
    val accountSecurity = com.nexorape.safework.iam.application.AccountSecurityUseCases(
        com.nexorape.safework.iam.infrastructure.http.HttpAccountSecurityRepository(api))
}
