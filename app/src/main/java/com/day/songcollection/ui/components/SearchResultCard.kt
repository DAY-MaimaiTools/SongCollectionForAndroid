package com.day.songcollection.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.day.songcollection.model.Song
import com.day.songcollection.theme.SongTheme

@Composable
fun SearchResultCard(
    song: Song,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val versionBg = if (SongTheme.colors.isDark) {
        SongTheme.colors.primary.copy(alpha = 0.15f)
    } else {
        Color(0xFFEFF6FF)
    }

    Row(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(SongTheme.colors.bgCard)
            .border(1.dp, SongTheme.colors.border, RoundedCornerShape(14.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        // Left Jacket Box (58x58)
        SongCoverImage(
            songId = song.id,
            disabled = song.disabled,
            modifier = Modifier.size(58.dp),
            fallbackColor = song.jacketBgColor,
            fallbackText = "🎵"
        )

        Spacer(modifier = Modifier.width(10.dp))

        // Center Info Column
        Column(
            modifier = Modifier
                .weight(1f)
                .padding(end = 6.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            // ID & Title
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(5.dp)
            ) {
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(4.dp))
                        .background(SongTheme.colors.bgCardSub)
                        .padding(horizontal = 4.dp, vertical = 1.dp)
                ) {
                    Text(
                        text = "#${song.id}",
                        fontSize = 9.sp,
                        fontWeight = FontWeight.Bold,
                        color = SongTheme.colors.textMuted
                    )
                }
                Text(
                    text = song.title,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Bold,
                    color = SongTheme.colors.textMain,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            // Artist
            Text(
                text = song.artist,
                fontSize = 11.sp,
                fontWeight = FontWeight.Normal,
                color = SongTheme.colors.textMuted,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )

            // Meta line: BPM + Genre
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Text(
                    text = "BPM ${song.bpm}",
                    fontSize = 10.sp,
                    color = SongTheme.colors.textSubtle
                )
                Text(
                    text = "· ${song.genre}",
                    fontSize = 10.sp,
                    color = SongTheme.colors.textSubtle
                )
            }
        }

        // Right Tags Column
        Column(
            horizontalAlignment = Alignment.End,
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            // Version Tag
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(6.dp))
                    .background(versionBg)
                    .padding(horizontal = 6.dp, vertical = 2.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = song.version,
                    fontSize = 10.sp,
                    fontWeight = FontWeight.Bold,
                    color = SongTheme.colors.primary
                )
            }

            // Chevron Pill
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(6.dp))
                    .background(SongTheme.colors.bgCardSub)
                    .padding(horizontal = 6.dp, vertical = 2.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = "›",
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Bold,
                    color = SongTheme.colors.textMuted
                )
            }
        }
    }
}
