package com.example.vertex.data.avatar

import com.example.vertex.core.network.ApiClient
import com.example.vertex.domain.model.ApiError
import com.example.vertex.domain.model.ApiResult
import com.example.vertex.domain.model.AvatarStatus
import java.io.IOException
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.builtins.ListSerializer
import org.junit.Assert.assertEquals
import org.junit.Test

class AvatarRepositoryTest {
    private fun repo(block: suspend () -> List<AvatarSummaryDto>) =
        AvatarRepositoryImpl(object : AvatarsApi { override suspend fun list() = block() })

    @Test fun `statuses and default flag are mapped`() = runTest {
        val result = repo {
            listOf(
                AvatarSummaryDto("a", "ready", true), AvatarSummaryDto("b", "processing"),
                AvatarSummaryDto("c", "failed"), AvatarSummaryDto("d", "draft"), AvatarSummaryDto("e", "brand_new"),
            )
        }.listAvatars() as ApiResult.Success
        assertEquals(
            listOf(AvatarStatus.READY, AvatarStatus.PROCESSING, AvatarStatus.FAILED, AvatarStatus.DRAFT, AvatarStatus.UNKNOWN),
            result.value.map { it.status },
        )
        assertEquals(listOf(true, false, false, false, false), result.value.map { it.isDefault })
    }

    @Test fun `empty list`() = runTest {
        val result = repo { emptyList() }.listAvatars() as ApiResult.Success
        assertEquals(0, result.value.size)
    }

    @Test fun `offline`() = runTest {
        assertEquals(ApiResult.Failure(ApiError.NetworkUnavailable), repo { throw IOException("x") }.listAvatars())
    }

    @Test fun `a real server answer parses, extra fields are ignored`() {
        val json = """[{"id":"6f1c","name":"Me","gender":"male","status":"ready","is_default":true,
            "height_cm":"180.0","measurements":{"chest_circumference":"100.0"},"morph_params":{"chest":0.2},
            "created_at":"2026-12-01T10:00:00Z","photos":[]}]"""
        val dtos = ApiClient.json.decodeFromString(ListSerializer(AvatarSummaryDto.serializer()), json)
        assertEquals(listOf(AvatarSummaryDto("6f1c", "ready", true)), dtos)
    }
}
