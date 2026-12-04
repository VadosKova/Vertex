package com.example.vertex.data.measurements

import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.datastore.preferences.core.edit
import com.example.vertex.domain.model.ApiError
import com.example.vertex.domain.model.ApiResult
import com.example.vertex.testutil.FakeSpecCache
import com.example.vertex.testutil.loadSpecDtos
import java.io.File
import java.io.IOException
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

class CachingMeasurementSpecRepositoryTest {
    @get:Rule val tmp = TemporaryFolder()

    private val dtos = loadSpecDtos()
    private var now = 1_000_000_000L
    private var apiCalls = 0
    private var apiFails = false

    private val api = object : MeasurementApi {
        override suspend fun getSpec(): List<MeasurementFieldDto> {
            apiCalls++
            if (apiFails) throw IOException("offline")
            return dtos
        }
    }
    private val cache = FakeSpecCache()
    private fun repo() = CachingMeasurementSpecRepository(api, cache, clock = { now }, ttlMillis = 1_000)

    @Test fun `empty cache - loads from the server and stores it`() = runTest {
        val result = repo().getSpec() as ApiResult.Success
        assertEquals(25, result.value.fields.size)
        assertEquals(1, apiCalls); assertEquals(1, cache.writes)
        assertEquals(now, cache.cached!!.fetchedAtMillis)
    }

    @Test fun `fresh cache is used without a request`() = runTest {
        cache.cached = CachedSpec(dtos, fetchedAtMillis = now - 500)
        repo().getSpec()
        assertEquals(0, apiCalls)
    }

    @Test fun `stale cache is refreshed`() = runTest {
        cache.cached = CachedSpec(dtos.take(3), fetchedAtMillis = now - 5_000)
        val result = repo().getSpec() as ApiResult.Success
        assertEquals(1, apiCalls)
        assertEquals(25, result.value.fields.size)
        assertEquals(now, cache.cached!!.fetchedAtMillis)
    }

    @Test fun `stale cache is better than an error when the server is unreachable`() = runTest {
        cache.cached = CachedSpec(dtos.take(3), fetchedAtMillis = now - 5_000)
        apiFails = true
        val result = repo().getSpec() as ApiResult.Success
        assertEquals(3, result.value.fields.size)
        assertEquals(now - 5_000, cache.cached!!.fetchedAtMillis)
    }

    @Test fun `no cache and no server - network error`() = runTest {
        apiFails = true
        val result = repo().getSpec()
        assertEquals(ApiResult.Failure(ApiError.NetworkUnavailable), result)
        assertEquals(0, cache.writes)
    }

    @Test fun `a clock that went backwards does not keep the cache forever`() = runTest {
        cache.cached = CachedSpec(dtos.take(3), fetchedAtMillis = now + 10_000)
        repo().getSpec()
        assertEquals(1, apiCalls)
    }

    @Test fun `datastore cache round trip`() = runTest {
        val store = PreferenceDataStoreFactory.create(scope = backgroundScope) { File(tmp.root, "c.preferences_pb") }
        val dsCache = DataStoreMeasurementSpecCache(store)
        assertNull(dsCache.read())
        dsCache.write(CachedSpec(dtos, 42L))
        val read = dsCache.read()!!
        assertEquals(42L, read.fetchedAtMillis)
        assertEquals(dtos, read.fields)
    }

    @Test fun `datastore cache ignores corrupted json`() = runTest {
        val store = PreferenceDataStoreFactory.create(scope = backgroundScope) { File(tmp.root, "c2.preferences_pb") }
        store.edit {
            it[DataStoreMeasurementSpecCache.SPEC] = "{not json"
            it[DataStoreMeasurementSpecCache.FETCHED_AT] = 1L
        }
        assertNull(DataStoreMeasurementSpecCache(store).read())
        assertTrue(store.data.first().asMap().isNotEmpty())
    }
}
