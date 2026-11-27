package com.day.songcollection.model

enum class SourceStatus(val label: String) {
    UP_TO_DATE("最新"),
    CONNECTED("已绑定"),
    BINDING("可绑定"),
}

data class DataSourceItem(
    val id: String,
    val icon: String,
    val name: String,
    val status: SourceStatus,
    val description: String,
    val updateTime: String,
    val actionText: String,
    val hasSavedCredential: Boolean = false
)
