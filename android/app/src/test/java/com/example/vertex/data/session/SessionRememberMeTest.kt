package com.example.vertex.data.session

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.booleanPreferencesKey
import com.example.vertex.testutil.FakeTokenCipher
import com.example.vertex.testutil.TEST_SESSION
import java.io.File
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

class SessionRememberMeTest {
    @get:Rule val tmp = TemporaryFolder()

    private fun TestScope.dataStore(): DataStore<Preferences> =
        PreferenceDataStoreFactory.create(scope = backgroundScope) { File(tmp.root, "s.preferences_pb") }

    @Test fun `remember me flag round-trips`() = runTest {
        val storage = DataStoreSessionStorage(dataStore(), FakeTokenCipher())
        storage.save(TEST_SESSION.copy(rememberMe = false))
        assertFalse(storage.session.first()!!.rememberMe)
        storage.save(TEST_SESSION.copy(rememberMe = true))
        assertTrue(storage.session.first()!!.rememberMe)
    }

    @Test fun `sessions saved before the flag existed are treated as remembered`() = runTest {
        val ds = dataStore()
        val storage = DataStoreSessionStorage(ds, FakeTokenCipher())
        storage.save(TEST_SESSION)
        ds.edit { it.remove(booleanPreferencesKey("remember_me")) }
        assertEquals(true, storage.session.first()!!.rememberMe)
    }

    @Test fun `refreshing the access token keeps the choice`() = runTest {
        val storage = DataStoreSessionStorage(dataStore(), FakeTokenCipher())
        val session = TEST_SESSION.copy(rememberMe = false)
        storage.save(session)
        storage.save(storage.session.first()!!.copy(accessToken = "refreshed"))
        assertFalse(storage.session.first()!!.rememberMe)
    }
}
