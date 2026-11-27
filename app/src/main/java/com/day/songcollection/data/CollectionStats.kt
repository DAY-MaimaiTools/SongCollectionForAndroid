package com.day.songcollection.data

import com.day.songcollection.model.AnalyticsOverview
import com.day.songcollection.model.CollectionSummary
import com.day.songcollection.model.ComboMedal
import com.day.songcollection.model.MedalCountItem
import com.day.songcollection.model.Rank
import com.day.songcollection.model.RankDistributionItem
import com.day.songcollection.model.Song
import com.day.songcollection.model.SyncMedal

fun summarizeCollection(name: String, icon: String, songs: List<Song>): CollectionSummary {
    val played = songs.mapNotNull { it.userScore }.filter { it.isPlayed }
    val avg = if (played.isEmpty()) 0.0 else played.map { it.achievement }.average()
    return CollectionSummary(
        id = name,
        name = name,
        icon = icon,
        songCount = songs.size,
        avgAchievement = avg,
        apCount = played.count { it.comboMedal == ComboMedal.AP || it.comboMedal == ComboMedal.AP_PLUS },
        fcCount = played.count { it.comboMedal != ComboMedal.NONE },
        dxRating = played.sumOf { it.rating },
        sssPlusCount = played.count { it.rank == Rank.SSS_PLUS },
        sssCount = played.count { it.rank == Rank.SSS || it.rank == Rank.SSS_PLUS }
    )
}

fun analyticsOf(name: String, songs: List<Song>): AnalyticsOverview {
    val total = songs.size
    val played = songs.mapNotNull { it.userScore }.filter { it.isPlayed }
    val recordedPlayCounts = songs.mapNotNull { it.userScore?.playCount }
    fun pct(count: Int): Pair<String, Float> {
        if (total == 0) return "0.0%" to 0f
        val v = count * 100f / total
        return String.format("%.1f%%", v) to v
    }
    fun rankItem(label: String, count: Int): RankDistributionItem {
        val (p, v) = pct(count)
        return RankDistributionItem(label, count, p, v)
    }
    fun medalItem(label: String, count: Int): MedalCountItem {
        val (p, v) = pct(count)
        return MedalCountItem(label, count, p, v)
    }
    val avg = if (played.isEmpty()) 0.0 else played.map { it.achievement }.average()
    // ponytail: cumulative or-better; exclusive buckets if a histogram is needed
    fun rankAtLeast(min: Rank) = played.count { it.rank.ordinal <= min.ordinal }
    fun comboAtLeast(min: ComboMedal) = played.count { it.comboMedal.ordinal >= min.ordinal }
    fun syncAtLeast(min: SyncMedal) = played.count { it.syncMedal.ordinal >= min.ordinal }
    fun starsAtLeast(n: Int) = played.count { it.dxStars >= n }
    return AnalyticsOverview(
        collectionName = "$name ($total)",
        songCount = total,
        avgAchievement = avg,
        totalPlayCount = recordedPlayCounts.takeIf { it.isNotEmpty() }?.sum(),
        sssPlusRate = pct(rankAtLeast(Rank.SSS_PLUS)).first,
        rankDistribution = listOf(
            rankItem("SSS+", rankAtLeast(Rank.SSS_PLUS)),
            rankItem("SSS", rankAtLeast(Rank.SSS)),
            rankItem("SS+", rankAtLeast(Rank.SS_PLUS)),
            rankItem("SS", rankAtLeast(Rank.SS)),
            rankItem("S+", rankAtLeast(Rank.S)),
            rankItem("S以下", played.count { it.rank.ordinal > Rank.S.ordinal })
        ),
        apFcStats = listOf(
            medalItem("AP+", comboAtLeast(ComboMedal.AP_PLUS)),
            medalItem("AP", comboAtLeast(ComboMedal.AP)),
            medalItem("FC+", comboAtLeast(ComboMedal.FC_PLUS)),
            medalItem("FC", comboAtLeast(ComboMedal.FC)),
            medalItem("未FC", songs.count { it.userScore?.comboMedal == ComboMedal.NONE || it.userScore == null })
        ),
        syncStats = listOf(
            medalItem("FDX+", syncAtLeast(SyncMedal.FDX_PLUS)),
            medalItem("FDX", syncAtLeast(SyncMedal.FDX)),
            medalItem("FS+", syncAtLeast(SyncMedal.FS_PLUS)),
            medalItem("FS", syncAtLeast(SyncMedal.FS)),
            medalItem("Sync", syncAtLeast(SyncMedal.SYNC))
        ),
        dxStarStats = listOf(
            medalItem("5★", starsAtLeast(5)),
            medalItem("4★", starsAtLeast(4)),
            medalItem("3★", starsAtLeast(3)),
            medalItem("2★", starsAtLeast(2)),
            medalItem("1★", starsAtLeast(1))
        )
    )
}
