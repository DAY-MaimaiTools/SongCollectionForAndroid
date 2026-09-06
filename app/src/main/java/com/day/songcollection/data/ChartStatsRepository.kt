package com.day.songcollection.data

import com.day.songcollection.data.model.CURRENT_CHART_STATS_VERSION
import com.day.songcollection.data.model.DEFAULT_SCORE_UPDATE_TIME
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private const val CHART_STATS_FILE = "chart_stats.json"
private const val UPDATE_INTERVAL_MS = 1000L * 3600 * 24
private const val FISH_CHART_STATS_URL = "https://www.diving-fish.com/api/maimaidxprober/chart_stats"

data class ChartStat(val fitDiff: Double, val avg: Double = 0.0)

fun interface ChartStatsApi {
    fun fetch(): Result<JSONObject>
}

class HttpChartStatsApi(
    private val url: String = FISH_CHART_STATS_URL
) : ChartStatsApi {
    override fun fetch(): Result<JSONObject> {
        return try {
            val conn = URL(url).openConnection() as HttpURLConnection
            conn.connectTimeout = 15000
            conn.readTimeout = 60000
            conn.requestMethod = "GET"
            conn.setRequestProperty("Accept", "application/json")
            conn.inputStream.bufferedReader().use { reader ->
                val obj = JSONObject(reader.readText())
                val charts = obj.optJSONObject("charts")
                if (charts == null || charts.length() == 0) {
                    Result.failure(IllegalStateException("水鱼api错误:返回为空"))
                } else {
                    Result.success(obj)
                }
            }
        } catch (e: Exception) {
            Result.failure(e)
        }
    }
}

class ChartStatsRepository(
    private val store: LocalJsonStore,
    private val api: ChartStatsApi = HttpChartStatsApi(),
    private val now: () -> Long = { System.currentTimeMillis() }
) {
    @Volatile private var charts: JSONObject? = null
    @Volatile var updateTime: String = DEFAULT_SCORE_UPDATE_TIME
        private set

    val count: Int get() = charts?.length() ?: 0
    val hasData: Boolean get() = count > 0

    fun ensureLoaded() {
        val obj = store.readObjectOrNull(CHART_STATS_FILE) ?: return
        if (obj.optInt("version", CURRENT_CHART_STATS_VERSION) != CURRENT_CHART_STATS_VERSION) return
        charts = obj.optJSONObject("charts")
        updateTime = obj.optString("update_time", DEFAULT_SCORE_UPDATE_TIME)
    }

    fun get(fishId: Int, levelIndex: Int): ChartStat? {
        val arr = charts?.optJSONArray(fishId.toString()) ?: return null
        val o = arr.optJSONObject(levelIndex) ?: return null
        if (!o.has("fit_diff") || o.isNull("fit_diff")) return null
        return ChartStat(fitDiff = o.optDouble("fit_diff"), avg = o.optDouble("avg"))
    }

    fun checkNeedUpdate(): Boolean {
        if (!hasData) return true
        val parsed = try {
            SimpleDateFormat("yyyy/MM/dd HH:mm", Locale.CHINA).parse(updateTime)?.time
        } catch (_: Exception) {
            null
        } ?: return true
        return now() - parsed >= UPDATE_INTERVAL_MS
    }

    suspend fun updateFromApi(): Result<Int> = withContext(Dispatchers.IO) {
        val payload = api.fetch().getOrElse { return@withContext Result.failure(it) }
        val next = payload.optJSONObject("charts")
            ?: return@withContext Result.failure(IllegalStateException("水鱼api错误:返回为空"))
        if (next.length() == 0) {
            return@withContext Result.failure(IllegalStateException("水鱼api错误:返回为空"))
        }
        val time = formatDate(Date(now()))
        payload.put("update_time", time)
        payload.put("version", CURRENT_CHART_STATS_VERSION)
        payload.remove("diff_data")
        store.write(CHART_STATS_FILE, payload.toString())
        charts = next
        updateTime = time
        Result.success(next.length())
    }

    private fun formatDate(date: Date): String =
        SimpleDateFormat("yyyy/MM/dd HH:mm", Locale.CHINA).format(date)
}
