package com.day.songcollection.data

import com.day.songcollection.model.VersionItem

data class HistoricalLevel(
    val versionName: String,
    val displayName: String,
    val imagePath: String,
    val value: Double
)

object DxRatingLevelHistory {
    private data class Release(
        val name: String,
        val image: String,
        val versionId: Int?,
        val sameGenerationPlus: Boolean = false
    )

    // Release order matters: older PLUS releases have their own historical values.
    private val releases = listOf(
        Release("maimaiでらっくす", "maimaidx.png", 20000),
        Release("maimaiでらっくす PLUS", "maimaidx-plus.png", 20000, true),
        Release("Splash", "splash.png", 21000),
        Release("Splash PLUS", "splash-plus.png", 21000, true),
        Release("UNiVERSE", "universe.png", 22000),
        Release("UNiVERSE PLUS", "universe-plus.png", 22000, true),
        Release("FESTiVAL", "festival.png", 23000),
        Release("FESTiVAL PLUS", "festival-plus.png", 23000, true),
        Release("BUDDiES", "buddies.png", 24000),
        Release("BUDDiES PLUS", "buddies-plus.png", 24000, true),
        Release("PRiSM", "prism.png", 25000),
        Release("PRiSM PLUS", "prism-plus.png", 25500),
        Release("CiRCLE", "circle.png", 26000),
        Release("CiRCLE PLUS", "circle-plus.png", null),
        Release("MAGiCAL", "magical.webp", null)
    )

    fun entries(values: Map<String, Double>, versions: List<VersionItem>): List<HistoricalLevel> {
        val byId = versions.associateBy { it.versionId }
        val latest = releases.indexOfLast { !it.sameGenerationPlus && it.versionId != null && it.versionId in byId }
        return releases.take(latest + 1).asReversed().mapNotNull { release ->
            val version = byId[release.versionId ?: return@mapNotNull null] ?: return@mapNotNull null
            val value = values[release.name] ?: return@mapNotNull null
            HistoricalLevel(
                versionName = release.name,
                displayName = if (release.sameGenerationPlus) release.name else version.labelFull,
                imagePath = "resource/version-title/${release.image}",
                value = value
            )
        }
    }
}
