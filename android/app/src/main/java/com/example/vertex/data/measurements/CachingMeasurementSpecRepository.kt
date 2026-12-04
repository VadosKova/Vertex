package com.example.vertex.data.measurements

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import com.example.vertex.core.network.ApiClient
import com.example.vertex.data.common.apiCall
import com.example.vertex.domain.model.ApiResult
import com.example.vertex.domain.model.MeasurementSpec
import com.example.vertex.domain.repository.MeasurementSpecRepository
import kotlinx.coroutines.flow.first
import kotlinx.serialization.builtins.ListSerializer

data class CachedSpec(val fields: List<MeasurementFieldDto>, val fetchedAtMillis: Long)

interface MeasurementSpecCache {
    suspend fun read(): CachedSpec?
    suspend fun write(spec: CachedSpec)
}

class CachingMeasurementSpecRepository(
    private val api: MeasurementApi,
    private val cache: MeasurementSpecCache,
    private val clock: () -> Long = System::currentTimeMillis,
    private val ttlMillis: Long = DEFAULT_TTL_MILLIS,
) : MeasurementSpecRepository {

    override suspend fun getSpec(): ApiResult<MeasurementSpec> {
        val cached = cache.read()
        if (cached != null && clock() - cached.fetchedAtMillis in 0 until ttlMillis) {
            return ApiResult.Success(cached.fields.toDomain())
        }
        return when (val remote = apiCall { api.getSpec() }) {
            is ApiResult.Success -> {
                cache.write(CachedSpec(remote.value, clock()))
                ApiResult.Success(remote.value.toDomain())
            }
            is ApiResult.Failure -> cached?.let { ApiResult.Success(it.fields.toDomain()) } ?: remote
        }
    }

    companion object {
        const val DEFAULT_TTL_MILLIS = 24L * 60 * 60 * 1000
    }
}

class DataStoreMeasurementSpecCache(private val dataStore: DataStore<Preferences>) : MeasurementSpecCache {
    private val serializer = ListSerializer(MeasurementFieldDto.serializer())

    override suspend fun read(): CachedSpec? {
        val prefs = dataStore.data.first()
        val json = prefs[SPEC] ?: return null
        val fetchedAt = prefs[FETCHED_AT] ?: return null
        return try {
            CachedSpec(ApiClient.json.decodeFromString(serializer, json), fetchedAt)
        } catch (e: Exception) {
            null
        }
    }

    override suspend fun write(spec: CachedSpec) {
        dataStore.edit {
            it[SPEC] = ApiClient.json.encodeToString(serializer, spec.fields)
            it[FETCHED_AT] = spec.fetchedAtMillis
        }
    }

    internal companion object {
        val SPEC = stringPreferencesKey("measurement_spec")
        val FETCHED_AT = longPreferencesKey("measurement_spec_fetched_at")
    }
}
