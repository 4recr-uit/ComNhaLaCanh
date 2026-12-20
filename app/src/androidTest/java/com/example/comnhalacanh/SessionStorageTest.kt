package com.example.comnhalacanh

import androidx.test.platform.app.InstrumentationRegistry
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.ViewModelStore
import com.example.comnhalacanh.ui.auth.AuthViewModel
import com.example.comnhalacanh.data.auth.*
import com.example.comnhalacanh.di.DefaultAppContainer
import kotlinx.coroutines.runBlocking
import org.junit.Assert.*
import org.junit.Test
import java.io.File

class SessionStorageTest {
    @Test fun separateActivityViewModelsShareTheApplicationSessionManager() = runBlocking {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val application = context.applicationContext as ComNhaLaCanhApplication
        application.authSessionManager.logout()
        val firstActivityStore = ViewModelStore()
        val secondActivityStore = ViewModelStore()
        try {
            val first = ViewModelProvider(firstActivityStore, AuthViewModel.Factory(context))
                .get(AuthViewModel::class.java)
            val second = ViewModelProvider(secondActivityStore, AuthViewModel.Factory(context))
                .get(AuthViewModel::class.java)
            assertSame(first.state, second.state)
        } finally {
            firstActivityStore.clear()
            secondActivityStore.clear()
            application.authSessionManager.logout()
        }
    }

    @Test fun encryptedStoreSurvivesRecreationAndClearsCorruptCiphertext() = runBlocking {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val store = SecureSessionStore(context)
        val user = AuthUser("c6a960bd-3c6e-4a93-9001-b9c056d57829", "Test", "test@gmail.com", true)
        try {
            store.write(StoredSession(user, "private-access-token", 9999999999999, "private-refresh-token", "2099-01-01T00:00:00Z"))
            val file = File(context.noBackupFilesDir, "auth-session-v1.bin")
            assertFalse(file.readBytes().toString(Charsets.ISO_8859_1).contains("private-refresh-token"))
            assertEquals("private-refresh-token", SecureSessionStore(context).read()?.refreshToken)
            val goodCiphertext = file.readBytes()
            File(file.path + ".bak").writeBytes(goodCiphertext)
            file.writeBytes(byteArrayOf())
            assertEquals("private-refresh-token", SecureSessionStore(context).read()?.refreshToken)
            assertFalse(File(file.path + ".bak").exists())
            store.write(StoredSession(user, "deferred-access", 9999999999999, "deferred-refresh", "2099-01-01T00:00:00Z",
                refreshNotBeforeMillis = 123456789L))
            assertEquals(123456789L, SecureSessionStore(context).read()?.refreshNotBeforeMillis)
            file.writeBytes(byteArrayOf(1, 2, 3))
            assertNull(SecureSessionStore(context).read())
            assertFalse(file.exists())
            store.write(StoredSession(user, "new-access", 9999999999999, "new-refresh", "2099-01-01T00:00:00Z"))
            assertEquals("new-refresh", SecureSessionStore(context).read()?.refreshToken)
        } finally { store.clear() }
    }
    @Test fun accountKitchenDataDoesNotLeakToGuestOrAnotherUser() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val first = "00000000-0000-4000-8000-000000000001"
        val second = "00000000-0000-4000-8000-000000000002"
        context.getSharedPreferences("kitchen_user_$first", 0).edit().clear().commit()
        context.getSharedPreferences("kitchen_user_$second", 0).edit().clear().commit()
        try {
            val a = DefaultAppContainer(context, accountId = first)
            val b = DefaultAppContainer(context, accountId = second)
            val guest = DefaultAppContainer(context)
            val originalGuest = guest.kitchenRepository.kitchen.value.savedIds
            a.kitchenRepository.setRecipeSaved("auth-isolation-test", true)
            assertTrue(DefaultAppContainer(context, accountId = first).kitchenRepository.kitchen.value.savedIds.contains("auth-isolation-test"))
            assertFalse(b.kitchenRepository.kitchen.value.savedIds.contains("auth-isolation-test"))
            assertEquals(originalGuest, guest.kitchenRepository.kitchen.value.savedIds)
        } finally {
            context.getSharedPreferences("kitchen_user_$first", 0).edit().clear().commit()
            context.getSharedPreferences("kitchen_user_$second", 0).edit().clear().commit()
        }
    }
}
