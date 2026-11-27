package com.day.songcollection.model

data class RankDistributionItem(
    val rank: String,
    val count: Int,
    val percentage: String,
    val percentValue: Float = 0f
)

data class MedalCountItem(
    val tag: String,
    val count: Int,
    val percentage: String = "",
    val percentValue: Float = 0f
)

data class AnalyticsOverview(
    val collectionName: String = "14+ 推分单 (142)",
    val songCount: Int = 48,
    val avgAchievement: Double = 100.4182,
    val totalPlayCount: Int? = null,
    val sssPlusRate: String = "45.8%",
    val rankDistribution: List<RankDistributionItem> = listOf(
        RankDistributionItem("SSS+", 22, "45.8%", 45.8f),
        RankDistributionItem("SSS", 14, "29.2%", 29.2f),
        RankDistributionItem("SS+", 6, "12.5%", 12.5f),
        RankDistributionItem("SS", 4, "8.3%", 8.3f),
        RankDistributionItem("S+", 2, "4.2%", 4.2f),
        RankDistributionItem("S以下", 0, "0.0%", 0.0f)
    ),
    val apFcStats: List<MedalCountItem> = listOf(
        MedalCountItem("AP+", 8, "16.7%", 16.7f),
        MedalCountItem("AP", 14, "29.2%", 29.2f),
        MedalCountItem("FC+", 12, "25.0%", 25.0f),
        MedalCountItem("FC", 10, "20.8%", 20.8f),
        MedalCountItem("未FC", 4, "8.3%", 8.3f)
    ),
    val syncStats: List<MedalCountItem> = listOf(
        MedalCountItem("FDX+", 6, "12.5%", 12.5f),
        MedalCountItem("FDX", 10, "20.8%", 20.8f),
        MedalCountItem("FS+", 12, "25.0%", 25.0f),
        MedalCountItem("FS", 14, "29.2%", 29.2f),
        MedalCountItem("Sync", 6, "12.5%", 12.5f)
    ),
    val dxStarStats: List<MedalCountItem> = listOf(
        MedalCountItem("5★", 12, "25.0%", 25.0f),
        MedalCountItem("4★", 16, "33.3%", 33.3f),
        MedalCountItem("3★", 11, "22.9%", 22.9f),
        MedalCountItem("2★", 6, "12.5%", 12.5f),
        MedalCountItem("1★", 3, "6.3%", 6.3f)
    )
)
