package com.day.songcollection.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.day.songcollection.model.CollectionSummary
import com.day.songcollection.theme.DiffBasic
import com.day.songcollection.theme.DiffMaster
import com.day.songcollection.theme.SongTheme

@Composable
fun MetricSummaryStrip(
    collection: CollectionSummary,
    modifier: Modifier = Modifier
) {
    val completionRate = if (collection.songCount > 0) {
        (collection.fcCount * 100 / collection.songCount)
    } else 0

    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 4.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        MetricCard(
            label = "已收录",
            value = "${collection.songCount}",
            valueColor = SongTheme.colors.textMain,
            sub = "首曲目",
            modifier = Modifier.weight(1f)
        )

        MetricCard(
            label = "均达成率",
            value = String.format("%.2f%%", collection.avgAchievement),
            valueColor = SongTheme.colors.primary,
            sub = "SSS Avg",
            modifier = Modifier.weight(1f)
        )

        MetricCard(
            label = "AP / FC",
            value = "${collection.apCount} / ${collection.fcCount}",
            valueColor = DiffBasic,
            sub = "完成率 $completionRate%",
            modifier = Modifier.weight(1f)
        )

        MetricCard(
            label = "SSS+ / SSS",
            value = "${collection.sssPlusCount} / ${collection.sssCount}",
            valueColor = DiffMaster,
            sub = "达成数",
            modifier = Modifier.weight(1f)
        )
    }
}

@Composable
private fun MetricCard(
    label: String,
    value: String,
    valueColor: Color,
    sub: String,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(12.dp))
            .background(SongTheme.colors.bgCard)
            .border(1.dp, SongTheme.colors.border, RoundedCornerShape(12.dp))
            .padding(vertical = 8.dp, horizontal = 6.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(2.dp)
    ) {
        Text(
            text = label,
            fontSize = 10.sp,
            fontWeight = FontWeight.Medium,
            color = SongTheme.colors.textMuted
        )
        Text(
            text = value,
            fontSize = 13.sp,
            fontWeight = FontWeight.Bold,
            color = valueColor
        )
        Text(
            text = sub,
            fontSize = 9.sp,
            fontWeight = FontWeight.Normal,
            color = SongTheme.colors.textSubtle
        )
    }
}

