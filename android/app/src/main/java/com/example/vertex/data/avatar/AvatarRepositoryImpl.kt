package com.example.vertex.data.avatar

import com.example.vertex.data.common.apiCall
import com.example.vertex.domain.model.ApiResult
import com.example.vertex.domain.model.AvatarStatus
import com.example.vertex.domain.model.AvatarSummary
import com.example.vertex.domain.model.map
import com.example.vertex.domain.repository.AvatarRepository
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import retrofit2.http.GET

@Serializable
data class AvatarSummaryDto(
    val id: String,
    val status: String = "",
    @SerialName("is_default") val isDefault: Boolean = false,
)

interface AvatarsApi {
    @GET("avatars/")
    suspend fun list(): List<AvatarSummaryDto>
}

class AvatarRepositoryImpl(private val api: AvatarsApi) : AvatarRepository {
    override suspend fun listAvatars(): ApiResult<List<AvatarSummary>> =
        apiCall { api.list() }.map { list ->
            list.map { AvatarSummary(it.id, AvatarStatus.fromApi(it.status), it.isDefault) }
        }
}
