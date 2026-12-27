package com.neki.android.core.data.repository

import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import com.neki.android.core.data.remote.api.UserService
import com.neki.android.core.data.repository.impl.UserRepositoryImpl
import io.ktor.client.HttpClient
import io.ktor.client.engine.mock.MockEngine
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.cancel
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

class CollaborationIntroTest {
    @get:Rule
    val tempFolder = TemporaryFolder()

    @Test
    fun updateShowsIntroOnceAndSkipsGenericGuideForThatVersion() = withRepository { repository ->
        val results = coroutineScope {
            List(2) { async { repository.consumeCollaborationIntro(isAppUpdated = true, versionCode = 39L) } }.awaitAll()
        }

        assertEquals(1, results.count { it })
        assertEquals(39L, repository.updateNotificationGuideVersionCode.first())
        repository.clearNotificationGuideRecord()
        assertFalse(repository.consumeCollaborationIntro(isAppUpdated = true, versionCode = 40L))
    }

    @Test
    fun freshInstallSkipsIntroWithoutChangingGenericGuideVersion() = withRepository { repository ->
        assertFalse(repository.consumeCollaborationIntro(isAppUpdated = false, versionCode = 39L))
        assertEquals(-1L, repository.updateNotificationGuideVersionCode.first())
        assertFalse(repository.consumeCollaborationIntro(isAppUpdated = true, versionCode = 40L))
    }

    private fun withRepository(test: suspend (UserRepositoryImpl) -> Unit) = runBlocking {
        val scope = CoroutineScope(Dispatchers.IO + SupervisorJob())
        val userStore = PreferenceDataStoreFactory.create(scope = scope) { tempFolder.root.resolve("user.preferences_pb") }
        val guideStore = PreferenceDataStoreFactory.create(scope = scope) { tempFolder.root.resolve("guide.preferences_pb") }
        try {
            HttpClient(MockEngine { error("The intro must not make a network request.") }).use { client ->
                test(UserRepositoryImpl(userStore, guideStore, UserService(client)))
            }
        } finally {
            scope.cancel()
        }
    }
}
