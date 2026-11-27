package com.day.songcollection.model

data class ConstantRange(val min: Double, val max: Double)

data class CollectionImportFilter(
    val difficulties: Set<Int>,
    val ranges: List<ConstantRange>
) {
    fun matches(chart: BatchImportChartItem): Boolean =
        chart.diffIndex in difficulties && ranges.any { chart.levelValue in it.min..it.max }
}
