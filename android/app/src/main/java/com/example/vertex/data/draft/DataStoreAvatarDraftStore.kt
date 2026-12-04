package com.example.vertex.data.draft

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import com.example.vertex.core.network.ApiClient
import com.example.vertex.domain.model.AvatarDraft
import com.example.vertex.domain.repository.AvatarDraftStore
import kotlinx.coroutines.flow.first


class DataStoreAvatarDraftStore(private val dataStore: DataStore<Preferences>) : AvatarDraftStore {

    override suspend fun load(userId: Int): AvatarDraft? {
        val json = dataStore.data.first()[key(userId)] ?: return null
        return try {
            val dto = ApiClient.json.decodeFromString(LocalDraftDto.serializer(), json)
            if (dto.version > DRAFT_SCHEMA_VERSION) null else dto.toDomain()
        } catch (e: Exception) {
            null
        }
    }

    override suspend fun save(userId: Int, draft: AvatarDraft) {
        val json = ApiClient.json.encodeToString(LocalDraftDto.serializer(), draft.toLocalDto())
        dataStore.edit { it[key(userId)] = json }
    }

    override suspend fun clear(userId: Int) {
        dataStore.edit { it.remove(key(userId)) }
    }

    internal companion object {
        fun key(userId: Int) = stringPreferencesKey("avatar_draft_$userId")
    }
}
