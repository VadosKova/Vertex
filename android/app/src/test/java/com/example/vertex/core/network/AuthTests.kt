package com.example.vertex.core.network

import com.example.vertex.testutil.FakeTokenStore
import java.util.concurrent.CountDownLatch
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicInteger
import okhttp3.OkHttpClient
import okhttp3.Protocol
import okhttp3.Request
import okhttp3.Response
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

private fun request(token: String? = "old") = Request.Builder().url("http://localhost/api/v1/avatars/")
    .apply { if (token != null) header("Authorization", "Bearer $token") }.build()

private fun response401(request: Request, prior: Response? = null) = Response.Builder()
    .request(request).protocol(Protocol.HTTP_1_1).code(401).message("Unauthorized")
    .priorResponse(prior).build()

class AuthInterceptorTest {
    private fun sentHeader(tokens: TokenStore): String? {
        var seen: String? = null
        val client = OkHttpClient.Builder()
            .addInterceptor(AuthInterceptor(tokens))
            .addInterceptor { chain ->
                seen = chain.request().header("Authorization")
                Response.Builder().request(chain.request()).protocol(Protocol.HTTP_1_1).code(200).message("OK").build()
            }.build()
        client.newCall(Request.Builder().url("http://localhost/x").build()).execute().close()
        return seen
    }

    @Test fun `adds the bearer token`() {
        assertEquals("Bearer abc", sentHeader(FakeTokenStore(access = "abc")))
    }

    @Test fun `no session - no header`() {
        assertNull(sentHeader(FakeTokenStore(access = null)))
    }
}

class TokenAuthenticatorTest {
    private val tokens = FakeTokenStore(access = "old", refresh = "refresh-1")
    private var refreshCalls = AtomicInteger()
    private var refreshResult: RefreshResult = RefreshResult.Success("new")
    private val authenticator = TokenAuthenticator(tokens) {
        refreshCalls.incrementAndGet(); refreshResult
    }

    @Test fun `expired access token is refreshed and the request is retried with the new one`() {
        val retry = authenticator.authenticate(null, response401(request("old")))!!
        assertEquals("Bearer new", retry.header("Authorization"))
        assertEquals(listOf("new"), tokens.updates)
        assertEquals(1, refreshCalls.get())
    }

    @Test fun `token already refreshed by another request - no second refresh`() {
        tokens.access = "newer"
        val retry = authenticator.authenticate(null, response401(request("old")))!!
        assertEquals("Bearer newer", retry.header("Authorization"))
        assertEquals(0, refreshCalls.get())
    }

    @Test fun `rejected refresh token clears the session and gives up`() {
        refreshResult = RefreshResult.Rejected
        assertNull(authenticator.authenticate(null, response401(request("old"))))
        assertTrue(tokens.cleared)
    }

    @Test fun `server unreachable - gives up but keeps the session`() {
        refreshResult = RefreshResult.Unavailable
        assertNull(authenticator.authenticate(null, response401(request("old"))))
        assertFalse(tokens.cleared)
        assertEquals("refresh-1", tokens.refresh)
    }

    @Test fun `request without a token is never refreshed`() {
        assertNull(authenticator.authenticate(null, response401(request(token = null))))
        assertEquals(0, refreshCalls.get())
    }

    @Test fun `no refresh token - gives up`() {
        tokens.refresh = null
        assertNull(authenticator.authenticate(null, response401(request("old"))))
    }

    @Test fun `second 401 in a row is not retried again (no loops)`() {
        val first = response401(request("old"))
        val second = response401(request("new"), prior = first)
        assertNull(authenticator.authenticate(null, second))
        assertEquals(0, refreshCalls.get())
    }

    @Test fun `parallel 401s trigger exactly one refresh`() {
        val slow = TokenAuthenticator(tokens) {
            refreshCalls.incrementAndGet(); Thread.sleep(150); RefreshResult.Success("fresh")
        }
        val pool = Executors.newFixedThreadPool(4)
        val start = CountDownLatch(1)
        val results = (1..4).map {
            pool.submit<String?> {
                start.await()
                slow.authenticate(null, response401(request("old")))?.header("Authorization")
            }
        }
        start.countDown()
        val headers = results.map { it.get(5, TimeUnit.SECONDS) }
        pool.shutdown()
        assertEquals(1, refreshCalls.get())
        assertTrue(headers.all { it == "Bearer fresh" })
    }
}
