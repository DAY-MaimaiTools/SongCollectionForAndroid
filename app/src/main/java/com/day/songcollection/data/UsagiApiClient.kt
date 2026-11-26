package com.day.songcollection.data

import com.day.songcollection.BuildConfig
import org.json.JSONArray
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder

class UsagiApiClient(
    private val baseUrl: String = BuildConfig.USAGI_API_BASE_URL,
    private val developerToken: String = BuildConfig.USAGI_DEV_TOKEN,
    private val openConnection: (URL) -> HttpURLConnection = { it.openConnection() as HttpURLConnection }
) {
    fun getArray(path: String, query: Map<String, String> = emptyMap()): Result<JSONArray> = runCatching {
        check(baseUrl.isNotBlank()) { "请配置 USAGI_API_BASE_URL" }
        check(developerToken.isNotBlank()) { "请在 local.properties 或环境变量中配置 USAGI_DEV_TOKEN" }
        val queryString = query.entries.joinToString("&") { (key, value) ->
            "${encode(key)}=${encode(value)}"
        }
        val url = baseUrl.trimEnd('/') + "/" + path.trimStart('/') +
            if (queryString.isEmpty()) "" else "?$queryString"
        val connection = openConnection(URL(url))
        try {
            connection.connectTimeout = 15000
            connection.readTimeout = 60000
            connection.requestMethod = "GET"
            connection.instanceFollowRedirects = false
            connection.setRequestProperty("Accept", "application/json")
            connection.setRequestProperty("x-developer-token", developerToken.trim())
            val status = connection.responseCode
            val stream = if (status == 200) connection.inputStream else connection.errorStream
            val body = stream?.bufferedReader(Charsets.UTF_8)?.use { it.readText() }.orEmpty()
            val response = runCatching { JSONObject(body) }.getOrNull()
            check(status == 200 && response?.optInt("code") == 200) {
                val message = response?.optString("message")?.takeIf { it.isNotBlank() }
                    ?: response?.optString("detail")?.takeIf { it.isNotBlank() }
                    ?: response?.optString("msg")?.takeIf { it.isNotBlank() }
                    ?: "Usagi API 请求失败（HTTP $status，code ${response?.optInt("code", -1) ?: -1}）"
                message
            }
            response?.optJSONArray("data") ?: error("invalid Usagi payload: data must be an array")
        } finally {
            connection.disconnect()
        }
    }

    private fun encode(value: String): String = URLEncoder.encode(value, Charsets.UTF_8.name())
}
