package com.day.songcollection.ui.sharing

import android.content.ClipData
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.graphics.Typeface
import android.text.Layout
import android.text.StaticLayout
import android.text.TextPaint
import android.text.TextUtils
import androidx.compose.ui.graphics.toArgb
import androidx.core.content.FileProvider
import androidx.core.graphics.ColorUtils
import com.day.songcollection.data.songCoverAssetPaths
import com.day.songcollection.model.Chart
import com.day.songcollection.model.ChartType
import com.day.songcollection.model.Difficulty
import com.day.songcollection.model.Song
import com.day.songcollection.model.UserScore
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.IOException
import java.util.Locale
import java.util.concurrent.TimeUnit

class SongCardFileProvider : FileProvider()

internal suspend fun shareSongCard(
    context: Context,
    song: Song,
    chartType: ChartType,
    difficulty: Difficulty,
    chart: Chart?,
    score: UserScore?
) {
    val uri = withContext(Dispatchers.IO) {
        val directory = File(context.cacheDir, "song-share").apply { mkdirs() }
        val cutoff = System.currentTimeMillis() - TimeUnit.DAYS.toMillis(1)
        directory.listFiles()?.forEach { file ->
            if (file.extension == "png" && file.lastModified() < cutoff) file.delete()
        }
        val file = File.createTempFile("song-card-", ".png", directory)
        try {
            val card = renderSongCard(context, song, chartType, difficulty, chart, score?.takeIf { it.isPlayed })
            try {
                file.outputStream().buffered().use { output ->
                    if (!card.compress(Bitmap.CompressFormat.PNG, 100, output)) {
                        throw IOException("Could not encode song card")
                    }
                }
            } finally {
                card.recycle()
            }
            FileProvider.getUriForFile(context, "${context.packageName}.songcards", file)
        } catch (error: Exception) {
            file.delete()
            throw error
        }
    }

    val sendIntent = Intent(Intent.ACTION_SEND).apply {
        type = "image/png"
        putExtra(Intent.EXTRA_STREAM, uri)
        clipData = ClipData.newRawUri(song.title, uri)
        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
    }
    context.startActivity(Intent.createChooser(sendIntent, "分享曲目图片"))
}

private const val CARD_WIDTH = 960
private const val INSET = 48f
private const val HEADER_TEXT_LEFT = 284f
private const val COVER_SIZE = 200f
private val Ink = Color.rgb(24, 29, 48)
private val MutedInk = Color.rgb(83, 91, 114)

private fun renderSongCard(
    context: Context,
    song: Song,
    chartType: ChartType,
    difficulty: Difficulty,
    chart: Chart?,
    score: UserScore?
): Bitmap {
    val accent = difficulty.color.toArgb()
    val accentInk = ColorUtils.blendARGB(accent, Ink, 0.72f)
    val headerTextWidth = (CARD_WIDTH - HEADER_TEXT_LEFT - INSET).toInt()
    val title = cardText(song.title, headerTextWidth, 52f, Ink, bold = true, maxLines = 3)
    val metaLabelWidth = 80
    val metaColumnGap = 16
    val metaRowGap = 4f
    val titleGap = 12f
    val metaRows = listOf(
        "类别" to song.genre,
        "BPM" to song.bpm.toString(),
        "版本" to song.version,
        "曲师" to song.artist
    ).map { (label, value) ->
        val labelLayout = cardText(label, metaLabelWidth, 26f, MutedInk)
        val valueLayout = cardText(
            value.ifBlank { "—" }, headerTextWidth - metaLabelWidth - metaColumnGap, 28f, Ink, maxLines = 2
        )
        labelLayout to valueLayout
    }
    val metaHeight = metaRows.sumOf { (label, value) -> maxOf(label.height, value.height) } +
        metaRowGap * (metaRows.size - 1)
    val headerTextHeight = title.height + titleGap + metaHeight
    val headerHeight = maxOf(COVER_SIZE, headerTextHeight)
    val chartTop = INSET + headerHeight + 34f
    val scoreTop = chartTop + 176f
    val cardBottom = if (score == null) chartTop + 152f else scoreTop + 148f
    val card = Bitmap.createBitmap(CARD_WIDTH, (cardBottom + INSET).toInt(), Bitmap.Config.ARGB_8888)
    val canvas = Canvas(card)
    val paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
    canvas.drawColor(ColorUtils.blendARGB(Color.WHITE, accent, 0.09f))

    val coverTop = INSET + (headerHeight - COVER_SIZE) / 2f
    val coverBounds = RectF(INSET, coverTop, INSET + COVER_SIZE, coverTop + COVER_SIZE)
    val cover = songCoverAssetPaths(song.id).firstNotNullOfOrNull { path ->
        try {
            context.assets.open(path).use { BitmapFactory.decodeStream(it) }
        } catch (_: IOException) {
            null
        }
    }
    if (cover == null) {
        paint.color = song.jacketBgColor.toArgb()
        canvas.drawRoundRect(coverBounds, 24f, 24f, paint)
        paint.color = Color.WHITE
        paint.textAlign = Paint.Align.CENTER
        paint.textSize = 74f
        canvas.drawText("♪", coverBounds.centerX(), coverBounds.centerY() - (paint.ascent() + paint.descent()) / 2, paint)
    } else {
        val cropSize = minOf(cover.width, cover.height)
        val cropLeft = (cover.width - cropSize) / 2
        val cropTop = (cover.height - cropSize) / 2
        val crop = android.graphics.Rect(cropLeft, cropTop, cropLeft + cropSize, cropTop + cropSize)
        val shape = Path().apply { addRoundRect(coverBounds, 24f, 24f, Path.Direction.CW) }
        canvas.save()
        canvas.clipPath(shape)
        canvas.drawBitmap(cover, crop, coverBounds, paint)
        canvas.restore()
        cover.recycle()
    }

    val headerTextTop = INSET + (headerHeight - headerTextHeight) / 2f
    canvas.drawLayout(title, HEADER_TEXT_LEFT, headerTextTop)
    var metaTop = headerTextTop + title.height + titleGap
    val metaValueLeft = HEADER_TEXT_LEFT + metaLabelWidth + metaColumnGap
    for ((label, value) in metaRows) {
        canvas.drawLayout(label, HEADER_TEXT_LEFT, metaTop + value.getLineBaseline(0) - label.getLineBaseline(0))
        canvas.drawLayout(value, metaValueLeft, metaTop)
        metaTop += maxOf(label.height, value.height) + metaRowGap
    }

    val panelRight = CARD_WIDTH - INSET
    paint.color = ColorUtils.blendARGB(Color.WHITE, accent, 0.22f)
    canvas.drawRoundRect(INSET, chartTop, panelRight, chartTop + 152f, 24f, 24f, paint)
    paint.color = accent
    canvas.drawRoundRect(70f, chartTop + 24f, 80f, chartTop + 128f, 5f, 5f, paint)
    canvas.drawLayout(cardText("${chartType.label}  /  ${difficulty.fullName}", 560, 28f, accentInk), 104f, chartTop + 20f)
    canvas.drawLayout(cardText("Lv. ${chart?.level ?: "—"}", 560, 54f, Ink, bold = true), 104f, chartTop + 58f)
    canvas.drawLayout(cardText("定数", 190, 28f, accentInk), 696f, chartTop + 20f)
    canvas.drawLayout(cardText(chart?.officialConstant?.toString() ?: "—", 190, 54f, Ink, bold = true), 696f, chartTop + 58f)

    score?.let {
        paint.color = Color.WHITE
        canvas.drawRoundRect(INSET, scoreTop, panelRight, scoreTop + 148f, 24f, 24f, paint)
        val achievement = String.format(Locale.US, "%.4f%%", it.achievement)
        canvas.drawLayout(cardText("达成率", 330, 26f, MutedInk), 80f, scoreTop + 22f)
        canvas.drawLayout(cardText(achievement, 330, 48f, Ink, bold = true), 80f, scoreTop + 58f)
        canvas.drawLayout(cardText("评级", 146, 26f, MutedInk), 440f, scoreTop + 22f)
        canvas.drawLayout(cardText(it.rank.label, 146, 48f, accentInk, bold = true), 440f, scoreTop + 58f)
        canvas.drawLayout(cardText("DX 分", 252, 26f, MutedInk), 628f, scoreTop + 22f)
        canvas.drawLayout(cardText("${it.dxScore} / ${it.maxDxScore}", 252, 38f, Ink, bold = true), 628f, scoreTop + 65f)
    }
    return card
}

private fun cardText(
    text: String,
    width: Int,
    size: Float,
    color: Int,
    bold: Boolean = false,
    maxLines: Int = 1
): StaticLayout {
    val paint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
        this.color = color
        textSize = size
        typeface = if (bold) Typeface.DEFAULT_BOLD else Typeface.DEFAULT
    }
    return StaticLayout.Builder.obtain(text, 0, text.length, paint, width)
        .setBreakStrategy(Layout.BREAK_STRATEGY_HIGH_QUALITY)
        .setMaxLines(maxLines)
        .setEllipsize(TextUtils.TruncateAt.END)
        .build()
}

private fun Canvas.drawLayout(layout: StaticLayout, left: Float, top: Float) {
    save()
    translate(left, top)
    layout.draw(this)
    restore()
}
