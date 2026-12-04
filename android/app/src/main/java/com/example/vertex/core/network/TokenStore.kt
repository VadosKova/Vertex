package com.example.vertex.core.network

import com.example.vertex.domain.repository.SessionStorage
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking

interface TokenStore {
    fun accessToken(): String?
    fun refreshToken(): String?
    fun updateAccessToken(accessToken: String)
    fun clear()
}

class SessionTokenStore(private val storage: SessionStorage) : TokenStore {
    override fun accessToken(): String? = runBlocking { storage.session.first()?.accessToken }

    override fun refreshToken(): String? = runBlocking { storage.session.first()?.refreshToken }

    override fun updateAccessToken(accessToken: String) = runBlocking {
        storage.session.first()?.let { storage.save(it.copy(accessToken = accessToken)) }
        Unit
    }

    override fun clear() = runBlocking { storage.clear() }
}
