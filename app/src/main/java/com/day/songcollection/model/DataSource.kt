package com.day.songcollection.model

import androidx.annotation.DrawableRes

enum class SourceStatus(val label: String) {
    UP_TO_DATE("最新"),
    CONNECTED("已绑定"),
    BINDING("可绑定"),
}

data class DataSourceItem(
    val id: String,
    val name: String,
    val status: SourceStatus,
    val description: String,
    val updateTime: String,
    val actionText: String,
    val hasSavedCredential: Boolean = false,
    @field:DrawableRes val iconRes: Int? = null
)
