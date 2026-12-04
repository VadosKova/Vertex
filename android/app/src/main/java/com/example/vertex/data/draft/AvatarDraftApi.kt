package com.example.vertex.data.draft

import retrofit2.http.Body
import retrofit2.http.DELETE
import retrofit2.http.GET
import retrofit2.http.PUT

interface AvatarDraftApi {
    @GET("avatar-draft/")
    suspend fun get(): DraftResponse

    @PUT("avatar-draft/")
    suspend fun put(@Body body: DraftPutBody): DraftResponse

    @DELETE("avatar-draft/")
    suspend fun delete()
}
