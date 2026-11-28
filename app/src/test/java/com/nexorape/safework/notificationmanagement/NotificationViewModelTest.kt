package com.nexorape.safework.notificationmanagement

import com.nexorape.safework.iam.domain.model.*
import com.nexorape.safework.notificationmanagement.application.NotificationUseCases
import com.nexorape.safework.notificationmanagement.domain.model.UserNotification
import com.nexorape.safework.notificationmanagement.domain.repositories.*
import com.nexorape.safework.notificationmanagement.presentation.NotificationViewModel
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.test.*
import org.junit.Assert.*
import org.junit.Test
import java.time.Instant
import java.util.UUID

@OptIn(ExperimentalCoroutinesApi::class)
class NotificationViewModelTest {
    @Test fun readFailurePreservesUnreadStateAndLateSuccessCannotRestoreLoggedOutData() = runTest {
        Dispatchers.setMain(StandardTestDispatcher(testScheduler))
        try {
            val item = UserNotification(UUID.randomUUID(), "Notice", "Body", Instant.EPOCH, false)
            val response = CompletableDeferred<UserNotification>()
            var fail = true
            val repository = object : NotificationRepository {
                override suspend fun ownNotifications() = listOf(item)
                override suspend fun markRead(id: UUID): UserNotification {
                    if (fail) throw NotificationException(NotificationFailure.NETWORK)
                    return response.await()
                }
            }
            val actor = UserProfile(UserId(1), CompanyId(2), FullName.of("Synthetic"), EmailAddress.of("synthetic@example.test"), null, setOf(Role.WORKER))
            val events = MutableStateFlow(0)
            val vm = NotificationViewModel(NotificationUseCases(repository), actor, events)
            runCurrent(); vm.markRead(item); runCurrent()
            assertFalse(vm.state.value.items.single().isRead)
            assertEquals(NotificationFailure.NETWORK, vm.state.value.error)
            fail = false; vm.markRead(item); runCurrent()
            assertFalse(vm.state.value.items.single().isRead)
            events.value++; runCurrent()
            response.complete(item.copy(isRead = true)); runCurrent()
            assertTrue(vm.state.value.items.isEmpty())
            assertEquals(NotificationFailure.SESSION_INVALID, vm.state.value.error)
        } finally { Dispatchers.resetMain() }
    }
    @Test fun logoutClearsRecipientDataAndDiscardsLateResponse() = runTest {
        Dispatchers.setMain(StandardTestDispatcher(testScheduler))
        try {
            val response = CompletableDeferred<List<UserNotification>>()
            val repository = object : NotificationRepository {
                override suspend fun ownNotifications() = response.await()
                override suspend fun markRead(id: UUID): UserNotification = error("Not called")
            }
            val actor = UserProfile(UserId(1), CompanyId(2), FullName.of("Synthetic"), EmailAddress.of("synthetic@example.test"), null, setOf(Role.WORKER))
            val events = MutableStateFlow(0)
            val vm = NotificationViewModel(NotificationUseCases(repository), actor, events)
            runCurrent(); events.value++; runCurrent()
            response.complete(listOf(UserNotification(UUID.randomUUID(), "Synthetic", "Synthetic", Instant.EPOCH, false))); runCurrent()
            assertTrue(vm.state.value.items.isEmpty()); assertEquals(NotificationFailure.SESSION_INVALID, vm.state.value.error)
        } finally { Dispatchers.resetMain() }
    }
}
