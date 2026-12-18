package com.day.songcollection.ui.components

import android.graphics.BitmapFactory
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.day.songcollection.R
import com.day.songcollection.model.*
import com.day.songcollection.theme.DiffMaster
import com.day.songcollection.theme.SongTheme

private val assetBitmapCache = mutableMapOf<String, ImageBitmap>()

@Composable
fun AssetImageBadge(
    assetPath: String,
    contentDescription: String?,
    modifier: Modifier = Modifier,
    contentScale: ContentScale = ContentScale.Fit,
    fallback: @Composable () -> Unit = {}
) {
    val context = LocalContext.current
    val imageBitmap = remember(assetPath) {
        assetBitmapCache[assetPath] ?: try {
            context.assets.open(assetPath).use { stream ->
                BitmapFactory.decodeStream(stream)?.asImageBitmap()?.also { bmp ->
                    assetBitmapCache[assetPath] = bmp
                }
            }
        } catch (e: Exception) {
            null
        }
    }

    if (imageBitmap != null) {
        Image(
            bitmap = imageBitmap,
            contentDescription = contentDescription,
            contentScale = contentScale,
            modifier = modifier
        )
    } else {
        fallback()
    }
}

@Composable
fun SongCoverImage(
    songId: String,
    modifier: Modifier = Modifier,
    contentScale: ContentScale = ContentScale.Crop,
    shape: androidx.compose.ui.graphics.Shape = RoundedCornerShape(10.dp),
    fallbackColor: Color = DiffMaster,
    fallbackText: String = "🎵",
    disabled: Boolean = false
) {
    val context = LocalContext.current
    val imageBitmap = remember(songId) {
        val paths = com.day.songcollection.data.songCoverAssetPaths(songId)
        paths.firstNotNullOfOrNull { path ->
            assetBitmapCache[path] ?: try {
                context.assets.open(path).use { stream ->
                    BitmapFactory.decodeStream(stream)?.asImageBitmap()?.also { bmp ->
                        assetBitmapCache[path] = bmp
                    }
                }
            } catch (_: Exception) {
                null
            }
        }
    }

    Box(modifier = modifier.clip(shape), propagateMinConstraints = true) {
        if (imageBitmap != null) {
            Image(
                bitmap = imageBitmap,
                contentDescription = "Cover for $songId",
                contentScale = contentScale
            )
        } else {
            Box(
                modifier = Modifier.background(fallbackColor),
                contentAlignment = Alignment.Center
            ) {
                Text(text = fallbackText, fontSize = 24.sp)
            }
        }

        if (disabled) {
            Box(
                modifier = Modifier.matchParentSize().background(
                    Brush.verticalGradient(
                        0.35f to Color.Transparent,
                        1f to Color(0xFFF13A38)
                    )
                ),
                contentAlignment = Alignment.BottomCenter
            ) {
                Row(
                    modifier = Modifier.padding(bottom = 4.dp),
                    horizontalArrangement = Arrangement.spacedBy(2.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Delete,
                        contentDescription = null,
                        modifier = Modifier.size(12.dp),
                        tint = Color.White
                    )
                    Text(
                        text = stringResource(R.string.song_removed),
                        color = Color.White,
                        fontSize = 10.sp,
                        lineHeight = 12.sp,
                        maxLines = 1
                    )
                }
            }
        }
    }
}

@Composable
fun AssetRankBadge(
    rank: Rank,
    modifier: Modifier = Modifier
) {
    val fileName = when (rank) {
        Rank.SSS_PLUS -> "UI_TTR_Rank_SSSp.png"
        Rank.SSS -> "UI_TTR_Rank_SSS.png"
        Rank.SS_PLUS -> "UI_TTR_Rank_SSp.png"
        Rank.SS -> "UI_TTR_Rank_SS.png"
        Rank.S_PLUS -> "UI_TTR_Rank_Sp.png"
        Rank.S -> "UI_TTR_Rank_S.png"
        Rank.A -> "UI_TTR_Rank_A.png"
        Rank.B -> "UI_TTR_Rank_B.png"
        Rank.C -> "UI_TTR_Rank_C.png"
        Rank.D -> "UI_TTR_Rank_D.png"
    }
    AssetImageBadge(
        assetPath = "resource/$fileName",
        contentDescription = rank.label,
        modifier = modifier
    ) {
        RankBadge(rank = rank)
    }
}

@Composable
fun AssetFcMedalBadge(
    medal: ComboMedal,
    modifier: Modifier = Modifier
) {
    if (medal == ComboMedal.NONE) return
    val fileName = when (medal) {
        ComboMedal.AP_PLUS -> "UI_CHR_PlayBonus_APp.png"
        ComboMedal.AP -> "UI_CHR_PlayBonus_AP.png"
        ComboMedal.FC_PLUS -> "UI_CHR_PlayBonus_FCp.png"
        ComboMedal.FC -> "UI_CHR_PlayBonus_FC.png"
        ComboMedal.NONE -> return
    }
    AssetImageBadge(
        assetPath = "resource/$fileName",
        contentDescription = medal.label,
        modifier = modifier
    ) {
        FcMedalBadge(medal = medal)
    }
}

@Composable
fun AssetSyncMedalBadge(
    medal: SyncMedal,
    modifier: Modifier = Modifier
) {
    if (medal == SyncMedal.NONE) return
    val fileName = when (medal) {
        SyncMedal.FDX_PLUS -> "UI_CHR_PlayBonus_FSDp.png"
        SyncMedal.FDX -> "UI_CHR_PlayBonus_FSD.png"
        SyncMedal.FS_PLUS -> "UI_CHR_PlayBonus_FSp.png"
        SyncMedal.FS -> "UI_CHR_PlayBonus_FS.png"
        SyncMedal.SYNC -> "UI_CHR_PlayBonus_Sync.png"
        SyncMedal.NONE -> return
    }
    AssetImageBadge(
        assetPath = "resource/$fileName",
        contentDescription = medal.label,
        modifier = modifier
    ) {
        SyncMedalBadge(medal = medal)
    }
}

@Composable
fun AssetDxStarsBadge(
    stars: Int,
    modifier: Modifier = Modifier
) {
    if (stars <= 0) return
    val fileName = "UI_GAM_DXScoreIcon_$stars.png"
    AssetImageBadge(
        assetPath = "resource/$fileName",
        contentDescription = "$stars stars",
        modifier = modifier
    ) {
        DxStarsView(stars = stars)
    }
}

@Composable
fun AssetChartTypeBadge(
    type: ChartType,
    modifier: Modifier = Modifier
) {
    val fileName = when (type) {
        ChartType.DX -> "DX.png"
        ChartType.STANDARD -> "SD.png"
        ChartType.UTAGE -> null
    }
    if (fileName != null) {
        AssetImageBadge(
            assetPath = "resource/$fileName",
            contentDescription = type.label,
            modifier = modifier
        ) {
            TypeTag(type = type)
        }
    } else {
        TypeTag(type = type, modifier = modifier)
    }
}

@Composable
fun DifficultyTag(
    difficulty: Difficulty,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(4.dp))
            .background(difficulty.color)
            .padding(horizontal = 4.dp, vertical = 1.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = difficulty.shortName,
            color = Color.White,
            fontSize = 9.sp,
            fontWeight = FontWeight.Bold
        )
    }
}

@Composable
fun TypeTag(
    type: ChartType,
    modifier: Modifier = Modifier
) {
    val bgColor = if (type == ChartType.DX) Color(0xFF3B82F6) else Color(0xFF64748B)
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(4.dp))
            .background(bgColor)
            .padding(horizontal = 4.dp, vertical = 1.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = type.label,
            color = Color.White,
            fontSize = 9.sp,
            fontWeight = FontWeight.Bold
        )
    }
}

@Composable
fun RankBadge(
    rank: Rank,
    modifier: Modifier = Modifier
) {
    val gradient = when (rank) {
        Rank.SSS_PLUS -> Brush.linearGradient(listOf(Color(0xFFFFD700), Color(0xFFF59E0B)))
        Rank.SSS -> Brush.linearGradient(listOf(Color(0xFFFBBF24), Color(0xFFD97706)))
        Rank.SS_PLUS, Rank.SS -> Brush.linearGradient(listOf(Color(0xFFFB7185), Color(0xFFE11D48)))
        Rank.S_PLUS, Rank.S -> Brush.linearGradient(listOf(Color(0xFFA78BFA), Color(0xFF7C3AED)))
        else -> Brush.linearGradient(listOf(Color(0xFF94A3B8), Color(0xFF64748B)))
    }

    Box(
        modifier = modifier
            .clip(RoundedCornerShape(4.dp))
            .background(gradient)
            .padding(horizontal = 4.dp, vertical = 1.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = rank.label,
            color = Color.White,
            fontSize = 10.sp,
            fontWeight = FontWeight.Black
        )
    }
}

@Composable
fun FcMedalBadge(
    medal: ComboMedal,
    modifier: Modifier = Modifier
) {
    if (medal == ComboMedal.NONE) return

    val (bgGradient, textColor) = when (medal) {
        ComboMedal.AP_PLUS -> Brush.linearGradient(listOf(Color(0xFFFFDF00), Color(0xFFF59E0B))) to Color(0xFF78350F)
        ComboMedal.AP -> Brush.linearGradient(listOf(Color(0xFFFDE047), Color(0xFFEAB308))) to Color(0xFF713F12)
        ComboMedal.FC_PLUS -> Brush.linearGradient(listOf(Color(0xFF86EFAC), Color(0xFF22C55E))) to Color(0xFF14532D)
        ComboMedal.FC -> Brush.linearGradient(listOf(Color(0xFFBBF7D0), Color(0xFF16A34A))) to Color(0xFF14532D)
        ComboMedal.NONE -> Brush.linearGradient(listOf(Color.Transparent, Color.Transparent)) to Color.Transparent
    }

    Box(
        modifier = modifier
            .clip(RoundedCornerShape(4.dp))
            .background(bgGradient)
            .padding(horizontal = 4.dp, vertical = 1.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = medal.label,
            color = textColor,
            fontSize = 9.sp,
            fontWeight = FontWeight.ExtraBold
        )
    }
}

@Composable
fun SyncMedalBadge(
    medal: SyncMedal,
    modifier: Modifier = Modifier
) {
    if (medal == SyncMedal.NONE) return

    val (bgGradient, textColor) = when (medal) {
        SyncMedal.FDX_PLUS, SyncMedal.FDX -> Brush.linearGradient(listOf(Color(0xFFE9D5FF), Color(0xFFA855F7))) to Color(0xFF581C87)
        SyncMedal.FS_PLUS, SyncMedal.FS -> Brush.linearGradient(listOf(Color(0xFFBAE6FD), Color(0xFF0EA5E9))) to Color(0xFF0C4A6E)
        SyncMedal.SYNC -> Brush.linearGradient(listOf(Color(0xFFE0F2FE), Color(0xFF38BDF8))) to Color(0xFF075985)
        SyncMedal.NONE -> Brush.linearGradient(listOf(Color.Transparent, Color.Transparent)) to Color.Transparent
    }

    Box(
        modifier = modifier
            .clip(RoundedCornerShape(4.dp))
            .background(bgGradient)
            .padding(horizontal = 4.dp, vertical = 1.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = medal.label,
            color = textColor,
            fontSize = 9.sp,
            fontWeight = FontWeight.ExtraBold
        )
    }
}

@Composable
fun DxStarsView(
    stars: Int,
    modifier: Modifier = Modifier
) {
    if (stars <= 0) return
    Row(
        modifier = modifier,
        horizontalArrangement = Arrangement.spacedBy(1.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        repeat(stars) {
            Text(
                text = "★",
                color = Color(0xFFF59E0B),
                fontSize = 9.sp,
                lineHeight = 9.sp
            )
        }
    }
}
