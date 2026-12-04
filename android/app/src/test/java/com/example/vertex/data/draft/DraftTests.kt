package com.example.vertex.data.draft

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import com.example.vertex.core.network.ApiClient
import com.example.vertex.domain.model.ApiError
import com.example.vertex.domain.model.ApiResult
import com.example.vertex.domain.model.AvatarDraft
import com.example.vertex.domain.model.BodyType
import com.example.vertex.domain.model.Gender
import com.example.vertex.domain.model.PhotoKind
import com.example.vertex.domain.repository.DraftSource
import com.example.vertex.testutil.FakeAvatarDraftStore
import java.io.File
import java.io.IOException
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

private fun fullDraft(updatedAt: Long = 100L) = AvatarDraft(
    name = "Me", gender = Gender.FEMALE, age = 28, heightCm = 168.5, weightKg = 58.0, bodyType = BodyType.ENDOMORPH,
    measurements = mapOf("chest_circumference" to 92.0, "waist_circumference" to 70.0, "hip_circumference" to 98.5),
    currentStep = 3, avatarId = "avatar-uuid", photoPaths = mapOf(PhotoKind.FRONT to "/data/front.jpg"),
    updatedAtMillis = updatedAt,
)

class DraftRestorePolicyTest {
    private val older = fullDraft(100)
    private val newer = fullDraft(200).copy(name = "Newer", avatarId = null, photoPaths = emptyMap())

    @Test fun `nothing meaningful - nothing to restore`() {
        assertNull(DraftRestorePolicy.pick(null, null))
        assertNull(DraftRestorePolicy.pick(AvatarDraft(), AvatarDraft(currentStep = 4)))
    }

    @Test fun `only one side exists`() {
        assertEquals(DraftSource.LOCAL, DraftRestorePolicy.pick(older, null)!!.source)
        assertEquals(DraftSource.REMOTE, DraftRestorePolicy.pick(null, older)!!.source)
    }

    @Test fun `an empty remote draft does not override a real local one`() {
        val result = DraftRestorePolicy.pick(older, AvatarDraft(updatedAtMillis = 999))!!
        assertEquals(DraftSource.LOCAL, result.source)
    }

    @Test fun `the newest wins - local`() {
        val result = DraftRestorePolicy.pick(local = newer, remote = older)!!
        assertEquals(DraftSource.LOCAL, result.source)
        assertEquals("Newer", result.draft.name)
    }

    @Test fun `the newest wins - remote keeps local-only data`() {
        val result = DraftRestorePolicy.pick(local = older, remote = newer)!!
        assertEquals(DraftSource.REMOTE, result.source)
        assertEquals("Newer", result.draft.name)
        assertEquals("avatar-uuid", result.draft.avatarId)
        assertEquals(mapOf(PhotoKind.FRONT to "/data/front.jpg"), result.draft.photoPaths)
    }

    @Test fun `equal timestamps prefer the local draft`() {
        assertEquals(DraftSource.LOCAL, DraftRestorePolicy.pick(fullDraft(5), fullDraft(5))!!.source)
    }
}

class DraftDtosTest {
    @Test fun `local mapping is lossless`() {
        val draft = fullDraft()
        assertEquals(draft, draft.toLocalDto().toDomain())
    }

    @Test fun `remote payload carries entered data only - no avatar id or photo paths`() {
        val json = ApiClient.json.encodeToString(DraftPutBody.serializer(), DraftPutBody(fullDraft().toRemotePayload()))
        assertFalse(json, json.contains("avatar"))
        assertFalse(json, json.contains("front.jpg"))
        assertTrue(json, json.contains("\"height_cm\":168.5"))
        assertTrue(json, json.contains("\"body_type\":\"endomorph\""))
    }

    @Test fun `even a full set of 25 measurements is far below the server limit of 20000 chars`() {
        val all = (1..25).associate { "some_measurement_key_$it" to 123.45 }
        val json = ApiClient.json.encodeToString(
            DraftPutBody.serializer(), DraftPutBody(fullDraft().copy(measurements = all).toRemotePayload()),
        )
        assertTrue("${json.length}", json.length < 2_000)
    }

    @Test fun `server response is parsed, time with Z and with offset`() {
        val body = """{"payload":{"version":1,"name":"A","gender":"male","age":30,"height_cm":180.0,"weight_kg":80.0,
            "body_type":"mesomorph","measurements":{"chest_circumference":100.0},"step":2},"updated_at":"2026-12-04T10:15:30.123456Z"}"""
        val draft = ApiClient.json.decodeFromString(DraftResponse.serializer(), body).toDomainOrNull()!!
        assertEquals(Gender.MALE, draft.gender); assertEquals(2, draft.currentStep)
        assertEquals(1_796_379_330_123L, draft.updatedAtMillis)
        assertEquals(1_796_379_330_000L, parseServerTime("2026-12-04T12:15:30+02:00"))
    }

    @Test fun `empty or future-version payload is ignored`() {
        assertNull(DraftResponse(payload = null).toDomainOrNull())
        assertNull(DraftResponse(payload = RemoteDraftPayload(version = 99, name = "x")).toDomainOrNull())
    }

    @Test fun `bad server time becomes zero, step is clamped, unknown photo kinds are dropped`() {
        assertEquals(0L, parseServerTime("yesterday")); assertEquals(0L, parseServerTime(null))
        assertEquals(4, LocalDraftDto(step = 17).toDomain().currentStep)
        assertEquals(1, LocalDraftDto(step = -3).toDomain().currentStep)
        assertTrue(LocalDraftDto(photoPaths = mapOf("selfie_3d" to "/x")).toDomain().photoPaths.isEmpty())
    }
}

class DataStoreAvatarDraftStoreTest {
    @get:Rule val tmp = TemporaryFolder()

    private fun TestScope.dataStore(): DataStore<Preferences> =
        PreferenceDataStoreFactory.create(scope = backgroundScope) { File(tmp.root, "draft.preferences_pb") }

    @Test fun `round trip`() = runTest {
        val store = DataStoreAvatarDraftStore(dataStore())
        assertNull(store.load(1))
        store.save(1, fullDraft())
        assertEquals(fullDraft(), store.load(1))
    }

    @Test fun `drafts of different users are isolated`() = runTest {
        val store = DataStoreAvatarDraftStore(dataStore())
        store.save(1, fullDraft().copy(name = "One"))
        store.save(2, fullDraft().copy(name = "Two"))
        assertEquals("One", store.load(1)!!.name)
        assertEquals("Two", store.load(2)!!.name)
        store.clear(1)
        assertNull(store.load(1)); assertEquals("Two", store.load(2)!!.name)
    }

    @Test fun `corrupted or future documents are treated as no draft`() = runTest {
        val ds = dataStore()
        val store = DataStoreAvatarDraftStore(ds)
        ds.edit { it[DataStoreAvatarDraftStore.key(1)] = "{broken" }
        assertNull(store.load(1))
        ds.edit { it[DataStoreAvatarDraftStore.key(2)] = """{"version":99,"name":"from the future"}""" }
        assertNull(store.load(2))
    }
}

class AvatarDraftRepositoryImplTest {
    private val store = FakeAvatarDraftStore()
    private var remote: DraftResponse? = null
    private var remoteFails = false
    private var sent: DraftPutBody? = null
    private var deleted = 0
    private val api = object : AvatarDraftApi {
        override suspend fun get(): DraftResponse {
            if (remoteFails) throw IOException("offline")
            return remote ?: DraftResponse()
        }
        override suspend fun put(body: DraftPutBody): DraftResponse {
            if (remoteFails) throw IOException("offline")
            sent = body; return DraftResponse(body.payload, "2026-12-04T10:00:00Z")
        }
        override suspend fun delete() { if (remoteFails) throw IOException("offline"); deleted++ }
    }
    private val repo = AvatarDraftRepositoryImpl(store, api, clock = { 5_000L })

    @Test fun `saveLocal stamps the time and persists`() = runTest {
        val saved = repo.saveLocal(1, fullDraft(updatedAt = 0))
        assertEquals(5_000L, saved.updatedAtMillis)
        assertEquals(saved, store.drafts[1])
    }

    @Test fun `restore without network falls back to the local draft`() = runTest {
        store.drafts[1] = fullDraft(100)
        remoteFails = true
        val result = repo.restore(1)!!
        assertEquals(DraftSource.LOCAL, result.source)
    }

    @Test fun `restore picks the newer remote draft`() = runTest {
        store.drafts[1] = fullDraft(100)
        remote = DraftResponse(fullDraft().toRemotePayload().copy(name = "Cloud"), "2099-01-01T00:00:00Z")
        val result = repo.restore(1)!!
        assertEquals(DraftSource.REMOTE, result.source)
        assertEquals("Cloud", result.draft.name)
        assertEquals("avatar-uuid", result.draft.avatarId)
    }

    @Test fun `restore with nothing anywhere returns null`() = runTest {
        assertNull(repo.restore(1))
    }

    @Test fun `syncRemote sends the payload and reports failures instead of throwing`() = runTest {
        assertTrue(repo.syncRemote(fullDraft()) is ApiResult.Success)
        assertEquals("Me", sent!!.payload.name)
        remoteFails = true
        assertEquals(ApiResult.Failure(ApiError.NetworkUnavailable), repo.syncRemote(fullDraft()))
    }

    @Test fun `discard clears the device and asks the server to delete, even offline`() = runTest {
        store.drafts[1] = fullDraft()
        repo.discard(1)
        assertNull(store.drafts[1]); assertEquals(1, deleted)

        store.drafts[1] = fullDraft(); remoteFails = true
        repo.discard(1)
        assertNull(store.drafts[1])
    }
}
