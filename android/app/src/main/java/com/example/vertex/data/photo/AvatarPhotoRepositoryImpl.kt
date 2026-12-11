package com.example.vertex.data.photo

import com.example.vertex.core.network.ApiClient
import com.example.vertex.data.common.apiCall
import com.example.vertex.data.common.toApiError
import com.example.vertex.domain.model.ApiError
import com.example.vertex.domain.model.ApiResult
import com.example.vertex.domain.model.PhotoIssue
import com.example.vertex.domain.model.PhotoKind
import com.example.vertex.domain.model.PhotoUploadOutcome
import com.example.vertex.domain.repository.AvatarPhotoRepository
import java.io.File
import java.io.IOException
import kotlinx.coroutines.CancellationException
import kotlinx.serialization.Serializable
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.MultipartBody
import okhttp3.RequestBody
import okhttp3.RequestBody.Companion.asRequestBody
import okhttp3.RequestBody.Companion.toRequestBody
import retrofit2.HttpException
import retrofit2.http.Multipart
import retrofit2.http.POST
import retrofit2.http.Part
import retrofit2.http.Path

@Serializable
data class PhotoUploadResponse(val id: String = "", val kind: String = "")

@Serializable
data class PhotoRejectedBody(val issues: List<String> = emptyList())

interface AvatarPhotoApi {
    @Multipart
    @POST("avatars/{id}/photos/")
    suspend fun upload(
        @Path("id") avatarId: String,
        @Part("kind") kind: RequestBody,
        @Part image: MultipartBody.Part,
    ): PhotoUploadResponse
}

class AvatarPhotoRepositoryImpl(private val api: AvatarPhotoApi) : AvatarPhotoRepository {

    override suspend fun upload(avatarId: String, kind: PhotoKind, filePath: String): ApiResult<PhotoUploadOutcome> {
        val file = File(filePath)
        if (!file.isFile) return ApiResult.Failure(ApiError.NotFound)
        return try {
            val kindPart = kind.apiValue.toRequestBody("text/plain".toMediaType())
            val imagePart = MultipartBody.Part.createFormData(
                "image", file.name, file.asRequestBody("image/jpeg".toMediaType()),
            )
            api.upload(avatarId, kindPart, imagePart)
            ApiResult.Success(PhotoUploadOutcome.Accepted)
        } catch (e: CancellationException) {
            throw e
        } catch (e: HttpException) {
            if (e.code() == 422) ApiResult.Success(PhotoUploadOutcome.Rejected(e.parseIssues()))
            else ApiResult.Failure(e.toApiError())
        } catch (e: IOException) {
            ApiResult.Failure(ApiError.NetworkUnavailable)
        } catch (e: kotlinx.serialization.SerializationException) {
            ApiResult.Failure(ApiError.Server)
        }
    }
}

internal fun HttpException.parseIssues(): Set<PhotoIssue> = try {
    val body = response()?.errorBody()?.string().orEmpty()
    val parsed = ApiClient.json.decodeFromString(PhotoRejectedBody.serializer(), body)
    parsed.issues.mapNotNull { PhotoIssue.fromApi(it) }.toSet().ifEmpty { setOf(PhotoIssue.UNSUPPORTED) }
} catch (e: Exception) {
    setOf(PhotoIssue.UNSUPPORTED)
}
