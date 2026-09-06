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
    return AnalyticsOverview(
        collectionName = "$name ($total)",
        songCount = total,
        avgAchievement = avg,
        totalPlayCount = played.sumOf { it.playCount },
        sssPlusRate = pct(played.count { it.rank == Rank.SSS_PLUS }).first,
        rankDistribution = listOf(
            rankItem("SSS+", played.count { it.rank == Rank.SSS_PLUS }),
            rankItem("SSS", played.count { it.rank == Rank.SSS }),
            rankItem("SS+", played.count { it.rank == Rank.SS_PLUS }),
            rankItem("SS", played.count { it.rank == Rank.SS }),
            rankItem("S+", played.count { it.rank == Rank.S_PLUS || it.rank == Rank.S }),
            rankItem("S以下", played.count { it.rank in setOf(Rank.A, Rank.B, Rank.C, Rank.D) })
        ),
        apFcStats = listOf(
            medalItem("AP+", played.count { it.comboMedal == ComboMedal.AP_PLUS }),
            medalItem("AP", played.count { it.comboMedal == ComboMedal.AP }),
            medalItem("FC+", played.count { it.comboMedal == ComboMedal.FC_PLUS }),
            medalItem("FC", played.count { it.comboMedal == ComboMedal.FC }),
            medalItem("未FC", songs.count { it.userScore?.comboMedal == ComboMedal.NONE || it.userScore == null })
        ),
        syncStats = listOf(
            medalItem("FDX+", played.count { it.syncMedal == SyncMedal.FDX_PLUS }),
            medalItem("FDX", played.count { it.syncMedal == SyncMedal.FDX }),
            medalItem("FS+", played.count { it.syncMedal == SyncMedal.FS_PLUS }),
            medalItem("FS", played.count { it.syncMedal == SyncMedal.FS }),
            medalItem("Sync", played.count { it.syncMedal == SyncMedal.SYNC })
        ),
        dxStarStats = listOf(
            medalItem("5★", played.count { it.dxStars == 5 }),
            medalItem("4★", played.count { it.dxStars == 4 }),
            medalItem("3★", played.count { it.dxStars == 3 }),
            medalItem("2★", played.count { it.dxStars == 2 }),
            medalItem("1★", played.count { it.dxStars == 1 })
        )
    )
}
