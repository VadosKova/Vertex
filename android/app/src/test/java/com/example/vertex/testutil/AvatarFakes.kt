package com.example.vertex.testutil

import com.example.vertex.core.network.ApiClient
import com.example.vertex.core.network.TokenStore
import com.example.vertex.data.measurements.CachedSpec
import com.example.vertex.data.measurements.MeasurementFieldDto
import com.example.vertex.data.measurements.MeasurementSpecCache
import com.example.vertex.data.measurements.toDomain
import com.example.vertex.domain.model.AvatarDraft
import com.example.vertex.domain.model.MeasurementSpec
import com.example.vertex.domain.repository.AvatarDraftStore
import kotlinx.serialization.builtins.ListSerializer

fun loadSpecDtos(): List<MeasurementFieldDto> {
    val text = checkNotNull(object {}.javaClass.classLoader!!.getResource("measurement_spec.json")).readText()
    return ApiClient.json.decodeFromString(ListSerializer(MeasurementFieldDto.serializer()), text)
}

fun loadSpec(): MeasurementSpec = loadSpecDtos().toDomain()

class FakeAvatarDraftStore : AvatarDraftStore {
    val drafts = mutableMapOf<Int, AvatarDraft>()
    override suspend fun load(userId: Int) = drafts[userId]
    override suspend fun save(userId: Int, draft: AvatarDraft) { drafts[userId] = draft }
    override suspend fun clear(userId: Int) { drafts.remove(userId) }
}

class FakeSpecCache(var cached: CachedSpec? = null) : MeasurementSpecCache {
    var writes = 0
    override suspend fun read() = cached
    override suspend fun write(spec: CachedSpec) { cached = spec; writes++ }
}

class FakeTokenStore(var access: String? = "old", var refresh: String? = "refresh-1") : TokenStore {
    var cleared = false
    val updates = mutableListOf<String>()
    @Synchronized override fun accessToken() = access
    @Synchronized override fun refreshToken() = refresh
    @Synchronized override fun updateAccessToken(accessToken: String) { access = accessToken; updates += accessToken }
    @Synchronized override fun clear() { cleared = true; access = null; refresh = null }
}
