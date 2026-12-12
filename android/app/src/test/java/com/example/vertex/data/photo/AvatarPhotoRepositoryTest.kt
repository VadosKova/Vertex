package com.example.vertex.data.photo

import com.example.vertex.domain.model.ApiError
import com.example.vertex.domain.model.ApiResult
import com.example.vertex.domain.model.PhotoIssue
import com.example.vertex.domain.model.PhotoKind
import com.example.vertex.domain.model.PhotoUploadOutcome
import java.io.File
import java.io.IOException
import kotlinx.coroutines.test.runTest
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.MultipartBody
import okhttp3.Protocol
import okhttp3.Request
import okhttp3.RequestBody
import okhttp3.ResponseBody.Companion.toResponseBody
import okio.Buffer
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import retrofit2.HttpException
import retrofit2.Response

class AvatarPhotoRepositoryTest {
    @get:Rule val tmp = TemporaryFolder()

    private var sentId: String? = null
    private var sentKind: String? = null
    private var sentPartName: String? = null
    private var failure: Throwable? = null

    private val api = object : AvatarPhotoApi {
        override suspend fun upload(avatarId: String, kind: RequestBody, image: MultipartBody.Part): PhotoUploadResponse {
            failure?.let { throw it }
            sentId = avatarId
            sentKind = Buffer().also { kind.writeTo(it) }.readUtf8()
            sentPartName = image.headers?.get("Content-Disposition")
            return PhotoUploadResponse("photo-1", sentKind.orEmpty())
        }
    }
    private val repo = AvatarPhotoRepositoryImpl(api)

    private var photoCounter = 0

    private fun photo(): String =
        tmp.newFile("front_${photoCounter++}.jpg").apply { writeBytes(byteArrayOf(1, 2, 3)) }.absolutePath

    private fun http(code: Int, body: String): HttpException {
        val raw = okhttp3.Response.Builder().code(code).message("x").protocol(Protocol.HTTP_1_1)
            .request(Request.Builder().url("http://localhost/").build()).build()
        return HttpException(Response.error<Any>(body.toResponseBody("application/json".toMediaType()), raw))
    }

    @Test fun `success sends avatar id, kind and an image part named image`() = runTest {
        val result = repo.upload("avatar-7", PhotoKind.PROFILE_LEFT, photo())
        assertEquals(ApiResult.Success(PhotoUploadOutcome.Accepted), result)
        assertEquals("avatar-7", sentId)
        assertEquals("profile_left", sentKind)
        assertTrue(sentPartName!!.contains("name=\"image\""))
    }

    @Test fun `quality rejection is a result, not an error`() = runTest {
        failure = http(422, """{"detail":"Photo rejected","issues":["blurry","too_dark"],"metrics":{"blur":12.0}}""")
        val result = repo.upload("a", PhotoKind.FRONT, photo())
        assertEquals(
            ApiResult.Success(PhotoUploadOutcome.Rejected(setOf(PhotoIssue.BLURRY, PhotoIssue.TOO_DARK))),
            result,
        )
    }

    @Test fun `unknown or missing issue codes become a generic rejection`() = runTest {
        failure = http(422, """{"issues":["something_new"]}""")
        assertEquals(
            ApiResult.Success(PhotoUploadOutcome.Rejected(setOf(PhotoIssue.UNSUPPORTED))),
            repo.upload("a", PhotoKind.FRONT, photo()),
        )
        failure = http(422, "<html>oops</html>")
        assertEquals(
            ApiResult.Success(PhotoUploadOutcome.Rejected(setOf(PhotoIssue.UNSUPPORTED))),
            repo.upload("a", PhotoKind.FRONT, photo()),
        )
    }

    @Test fun `known and unknown codes mix - only known are kept`() = runTest {
        failure = http(422, """{"issues":["too_bright","from_the_future"]}""")
        assertEquals(
            ApiResult.Success(PhotoUploadOutcome.Rejected(setOf(PhotoIssue.TOO_BRIGHT))),
            repo.upload("a", PhotoKind.FRONT, photo()),
        )
    }

    @Test fun `other failures are real errors`() = runTest {
        failure = http(413, "{}")
        assertEquals(ApiResult.Failure(ApiError.PayloadTooLarge), repo.upload("a", PhotoKind.FRONT, photo()))
        failure = http(404, "{}")
        assertEquals(ApiResult.Failure(ApiError.NotFound), repo.upload("a", PhotoKind.FRONT, photo()))
        failure = http(401, "{}")
        assertEquals(ApiResult.Failure(ApiError.Unauthorized), repo.upload("a", PhotoKind.FRONT, photo()))
        failure = IOException("offline")
        assertEquals(ApiResult.Failure(ApiError.NetworkUnavailable), repo.upload("a", PhotoKind.FRONT, photo()))
    }

    @Test fun `a vanished file is reported without calling the server`() = runTest {
        val gone = File(tmp.root, "missing.jpg").absolutePath
        assertEquals(ApiResult.Failure(ApiError.NotFound), repo.upload("a", PhotoKind.FRONT, gone))
        assertEquals(null, sentId)
    }
}
