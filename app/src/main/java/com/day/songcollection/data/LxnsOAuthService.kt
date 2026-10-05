package com.day.songcollection.data

import com.day.songcollection.BuildConfig
import com.day.songcollection.data.model.LxnsOAuth
import com.day.songcollection.data.model.LxnsPendingAuthorization
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URI
import java.net.URL
import java.net.URLDecoder
import java.net.URLEncoder
import java.security.MessageDigest
import java.security.SecureRandom
import java.util.Base64

private class OAuthFailure(val error: String, message: String) : IllegalStateException(message)

class LxnsOAuthService(private val prefs: AppPreferences) {
    private val mutex = Mutex()

    suspend fun authorizationUrl(): String = mutex.withLock {
        check(BuildConfig.LXNS_OAUTH_CLIENT_ID.isNotBlank()) { "请配置落雪 OAuth 应用 ID" }
        val verifier = random(64)
        val state = random(32)
        prefs.setPendingLxnsAuthorization(LxnsPendingAuthorization(verifier, state, System.currentTimeMillis()))
        val challenge = Base64.getUrlEncoder().withoutPadding().encodeToString(
            MessageDigest.getInstance("SHA-256").digest(verifier.toByteArray(Charsets.US_ASCII))
        )
        "https://maimai.lxns.net/oauth/authorize?" + encode(mapOf(
            "response_type" to "code", "client_id" to BuildConfig.LXNS_OAUTH_CLIENT_ID,
            "redirect_uri" to BuildConfig.LXNS_OAUTH_REDIRECT_URI, "scope" to "read_player",
            "state" to state, "code_challenge" to challenge, "code_challenge_method" to "S256"
        ))
    }

    suspend fun exchange(input: String): Result<LxnsOAuth> = mutex.withLock {
        try {
            val pending = prefs.pendingLxnsAuthorization
            val age = System.currentTimeMillis() - (pending?.createdAt ?: 0)
            if (pending == null || age !in 0 until 30 * 60 * 1000L ||
                !pending.verifier.matches(Regex("[A-Za-z0-9_-]{43,128}")) || pending.state.isBlank()) {
                prefs.setPendingLxnsAuthorization(null)
                throw IllegalStateException("授权会话不存在或已过期，请重新授权")
            }
            var code = input.trim()
            if (code.startsWith("https://", true) || code.startsWith("http://", true)) {
                val callback = URI(code)
                val redirect = URI(BuildConfig.LXNS_OAUTH_REDIRECT_URI)
                val query = callback.rawQuery.orEmpty().split("&").associate {
                    val pair = it.split("=", limit = 2)
                    decode(pair[0]) to decode(pair.getOrElse(1) { "" })
                }
                check(callback.scheme == redirect.scheme && callback.host == redirect.host &&
                    callback.port == redirect.port && callback.path == redirect.path && query["state"] == pending.state) {
                    "OAuth 回调地址或 state 不匹配，请重新授权"
                }
                check(query["error"] == null) { query["error_description"] ?: "落雪授权被拒绝" }
                code = query["code"].orEmpty()
            }
            require(code.isNotBlank()) { "授权码不能为空" }
            val token = postToken(mapOf(
                "client_id" to BuildConfig.LXNS_OAUTH_CLIENT_ID, "grant_type" to "authorization_code",
                "code" to code, "redirect_uri" to BuildConfig.LXNS_OAUTH_REDIRECT_URI,
                "code_verifier" to pending.verifier
            ))
            prefs.setLxnsOAuth(token)
            prefs.setPendingLxnsAuthorization(null)
            Result.success(token)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (e is OAuthFailure && e.error == "invalid_grant") prefs.setPendingLxnsAuthorization(null)
            Result.failure(e)
        }
    }

    suspend fun validOrRefresh(): Result<LxnsOAuth?> = mutex.withLock {
        try {
            val current = prefs.lxnsOAuth
            if (current.accessToken.isBlank()) return@withLock Result.success(null)
            if (current.version != 1) {
                prefs.setLxnsOAuth(LxnsOAuth())
                return@withLock Result.success(null)
            }
            if (current.accessTokenExpired > System.currentTimeMillis() + 30_000) return@withLock Result.success(current)
            if (current.refreshToken.isBlank()) {
                prefs.setLxnsOAuth(LxnsOAuth())
                return@withLock Result.success(null)
            }
            val refreshed = postToken(mapOf(
                "client_id" to BuildConfig.LXNS_OAUTH_CLIENT_ID,
                "grant_type" to "refresh_token", "refresh_token" to current.refreshToken
            ), current)
            prefs.setLxnsOAuth(refreshed)
            Result.success(refreshed)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (e is OAuthFailure && e.error in setOf("invalid_grant", "invalid_token")) {
                prefs.setLxnsOAuth(LxnsOAuth())
            }
            Result.failure(e)
        }
    }

    suspend fun clear() = mutex.withLock {
        prefs.setLxnsOAuth(LxnsOAuth())
        prefs.setPendingLxnsAuthorization(null)
        prefs.setCredentials(prefs.credentials.copy(lxns = ""))
    }

    suspend fun usePersonalToken() = mutex.withLock {
        prefs.setLxnsOAuth(LxnsOAuth())
        prefs.setPendingLxnsAuthorization(null)
    }

    private suspend fun postToken(values: Map<String, String>, previous: LxnsOAuth? = null): LxnsOAuth =
        withContext(Dispatchers.IO) {
            val conn = URL("https://maimai.lxns.net/api/v0/oauth/token").openConnection() as HttpURLConnection
            try {
                conn.connectTimeout = 15000
                conn.readTimeout = 30000
                conn.requestMethod = "POST"
                conn.instanceFollowRedirects = false
                conn.doOutput = true
                conn.setRequestProperty("Content-Type", "application/json")
                conn.setRequestProperty("Accept", "application/json")
                conn.outputStream.use { it.write(JSONObject(values).toString().toByteArray(Charsets.UTF_8)) }
                val status = conn.responseCode
                val body = (if (status in 200..299) conn.inputStream else conn.errorStream)
                    ?.bufferedReader(Charsets.UTF_8)?.use { it.readText() }.orEmpty()
                val obj = runCatching { JSONObject(body) }.getOrNull()
                if (status !in 200..299 || obj?.has("error") == true) {
                    val error = obj?.optString("error").orEmpty()
                    throw OAuthFailure(error, obj?.optString("error_description")?.ifBlank { null }
                        ?: obj?.optString("message")?.ifBlank { null } ?: "OAuth 请求失败 (HTTP $status)")
                }
                check(obj != null) { "无效的 OAuth 响应" }
                val access = obj.optString("access_token")
                val expires = obj.optLong("expires_in")
                check(access.isNotBlank() && expires in 1..Long.MAX_VALUE / 1000 &&
                    obj.optString("token_type", "Bearer").equals("Bearer", true)) { "无效的 OAuth 令牌" }
                val refresh = obj.optString("refresh_token").ifBlank { previous?.refreshToken.orEmpty() }
                val now = System.currentTimeMillis()
                LxnsOAuth(access, now + expires * 1000, refresh, version = 1)
            } finally {
                conn.disconnect()
            }
        }

    private fun random(size: Int): String {
        val bytes = ByteArray(size)
        SecureRandom().nextBytes(bytes)
        return Base64.getUrlEncoder().withoutPadding().encodeToString(bytes)
    }

    private fun encode(values: Map<String, String>) = values.entries.joinToString("&") {
        "${URLEncoder.encode(it.key, "UTF-8")}=${URLEncoder.encode(it.value, "UTF-8")}"
    }

    private fun decode(value: String) = URLDecoder.decode(value, "UTF-8")
}
