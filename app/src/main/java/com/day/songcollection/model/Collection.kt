package com.day.songcollection.model

data class CollectionSummary(
    val id: String,
    val name: String,
    val icon: String = "📑",
    val isSystem: Boolean = false,
    val songCount: Int,
    val avgAchievement: Double,
    val apCount: Int,
    val fcCount: Int,
    val dxRating: Int = 0,
    val ratingDelta: String = "",
    val sssPlusCount: Int = 0,
    val sssCount: Int = 0
)

val EMPTY_COLLECTION = CollectionSummary(
    id = "",
    name = "未选择合集",
    songCount = 0,
    avgAchievement = 0.0,
    apCount = 0,
    fcCount = 0
)
