package com.day.songcollection.model

enum class SourceStatus(val label: String) {
    UP_TO_DATE("最新"),
    CONNECTED("已连接"),
    BINDING("绑定中"),
    SUPPORTED("支持PC游玩次数"),
    SYNCED("已绑定云端")
}

data class DataSourceItem(
    val id: String,
    val icon: String,
    val name: String,
    val status: SourceStatus,
    val description: String,
    val updateTime: String,
    val actionText: String
)

data class CloudSyncState(
    val userId: String = "TimeMaster",
    val collectionCount: Int = 2,
    val isLinked: Boolean = true,
    val lastSyncTime: String = "今天 09:12"
)
