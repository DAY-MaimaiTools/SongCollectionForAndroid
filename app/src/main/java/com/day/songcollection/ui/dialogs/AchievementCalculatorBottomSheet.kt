package com.day.songcollection.ui.dialogs

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.day.songcollection.calculator.*
import com.day.songcollection.model.Chart
import com.day.songcollection.model.Song
import com.day.songcollection.theme.SongTheme
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.Locale
import kotlin.math.ceil
import kotlin.math.max

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AchievementCalculatorBottomSheet(
    song: Song,
    chart: Chart?,
    onDismiss: () -> Unit
) {
    val coroutineScope = rememberCoroutineScope()
    val focusManager = LocalFocusManager.current

    val notes = remember(chart) {
        NoteCounts(
            tap = chart?.notes?.tap ?: 0,
            hold = chart?.notes?.hold ?: 0,
            slide = chart?.notes?.slide ?: 0,
            touch = chart?.notes?.touch ?: 0,
            breakCount = chart?.notes?.breakCount ?: 0
        )
    }

    val totalWeight = remember(notes) { AchievementCalculator.calcTotal(notes) }
    val totalNotes = remember(notes) { notes.totalNotes }

    var selectedMode by remember { mutableStateOf(CalcMode.THEORY_LOSS) }
    var showModeDropdown by remember { mutableStateOf(false) }

    // Verification state
    var verifyInputText by remember { mutableStateOf("100.6400") }
    var verifyDone by remember { mutableStateOf(false) }
    var verifyResult by remember { mutableStateOf(false) }
    var verifyLoading by remember { mutableStateOf(false) }

    // Break Splits state
    var breakSplitsExpanded by remember { mutableStateOf(false) }

    var tapCp by remember(notes) { mutableStateOf(notes.tap.toString()) }
    var tapPf by remember(notes) { mutableStateOf("0") }
    var tapGr by remember(notes) { mutableStateOf("0") }
    var tapGd by remember(notes) { mutableStateOf("0") }
    var tapMs by remember(notes) { mutableStateOf("0") }

    var holdCp by remember(notes) { mutableStateOf(notes.hold.toString()) }
    var holdPf by remember(notes) { mutableStateOf("0") }
    var holdGr by remember(notes) { mutableStateOf("0") }
    var holdGd by remember(notes) { mutableStateOf("0") }
    var holdMs by remember(notes) { mutableStateOf("0") }

    var slideCp by remember(notes) { mutableStateOf(notes.slide.toString()) }
    var slidePf by remember(notes) { mutableStateOf("0") }
    var slideGr by remember(notes) { mutableStateOf("0") }
    var slideGd by remember(notes) { mutableStateOf("0") }
    var slideMs by remember(notes) { mutableStateOf("0") }

    var touchCp by remember(notes) { mutableStateOf(notes.touch.toString()) }
    var touchPf by remember(notes) { mutableStateOf("0") }
    var touchGr by remember(notes) { mutableStateOf("0") }
    var touchGd by remember(notes) { mutableStateOf("0") }
    var touchMs by remember(notes) { mutableStateOf("0") }

    var breakCp by remember(notes) { mutableStateOf(notes.breakCount.toString()) }
    var breakPf by remember(notes) { mutableStateOf("0") }
    var breakGr by remember(notes) { mutableStateOf("0") }
    var breakGd by remember(notes) { mutableStateOf("0") }
    var breakMs by remember(notes) { mutableStateOf("0") }

    fun resetMatrix() {
        tapCp = notes.tap.toString(); tapPf = "0"; tapGr = "0"; tapGd = "0"; tapMs = "0"
        holdCp = notes.hold.toString(); holdPf = "0"; holdGr = "0"; holdGd = "0"; holdMs = "0"
        slideCp = notes.slide.toString(); slidePf = "0"; slideGr = "0"; slideGd = "0"; slideMs = "0"
        touchCp = notes.touch.toString(); touchPf = "0"; touchGr = "0"; touchGd = "0"; touchMs = "0"
        breakCp = notes.breakCount.toString(); breakPf = "0"; breakGr = "0"; breakGd = "0"; breakMs = "0"
    }

    val matrixInput = remember(
        tapCp, tapPf, tapGr, tapGd, tapMs,
        holdCp, holdPf, holdGr, holdGd, holdMs,
        slideCp, slidePf, slideGr, slideGd, slideMs,
        touchCp, touchPf, touchGr, touchGd, touchMs,
        breakCp, breakPf, breakGr, breakGd, breakMs
    ) {
        MatrixInput(
            tap = RowJudgmentCounts(tapCp.toIntOrNull() ?: 0, tapPf.toIntOrNull() ?: 0, tapGr.toIntOrNull() ?: 0, tapGd.toIntOrNull() ?: 0, tapMs.toIntOrNull() ?: 0),
            hold = RowJudgmentCounts(holdCp.toIntOrNull() ?: 0, holdPf.toIntOrNull() ?: 0, holdGr.toIntOrNull() ?: 0, holdGd.toIntOrNull() ?: 0, holdMs.toIntOrNull() ?: 0),
            slide = RowJudgmentCounts(slideCp.toIntOrNull() ?: 0, slidePf.toIntOrNull() ?: 0, slideGr.toIntOrNull() ?: 0, slideGd.toIntOrNull() ?: 0, slideMs.toIntOrNull() ?: 0),
            touch = RowJudgmentCounts(touchCp.toIntOrNull() ?: 0, touchPf.toIntOrNull() ?: 0, touchGr.toIntOrNull() ?: 0, touchGd.toIntOrNull() ?: 0, touchMs.toIntOrNull() ?: 0),
            breakRow = RowJudgmentCounts(breakCp.toIntOrNull() ?: 0, breakPf.toIntOrNull() ?: 0, breakGr.toIntOrNull() ?: 0, breakGd.toIntOrNull() ?: 0, breakMs.toIntOrNull() ?: 0)
        )
    }

    val tapError = matrixInput.tap.total != notes.tap
    val holdError = matrixInput.hold.total != notes.hold
    val slideError = matrixInput.slide.total != notes.slide
    val touchError = matrixInput.touch.total != notes.touch
    val breakError = matrixInput.breakRow.total != notes.breakCount
    val hasMatrixError = tapError || holdError || slideError || touchError || breakError

    val breakTolerance = remember(matrixInput, notes, totalWeight) {
        if (!hasMatrixError) {
            AchievementCalculator.calcBreakMatrixTolerance(notes, matrixInput)
        } else {
            BreakToleranceResult(false, "")
        }
    }

    var targetAchievementText by remember { mutableStateOf("100.5000") }
    var calcResults by remember { mutableStateOf<List<CalcResult>>(emptyList()) }
    var calcDone by remember { mutableStateOf(false) }
    var currentPage by remember { mutableIntStateOf(1) }
    val pageSize = 10

    val totalPages = max(1, ceil(calcResults.size.toDouble() / pageSize).toInt())
    val pagedResults = remember(calcResults, currentPage) {
        val start = (currentPage - 1) * pageSize
        calcResults.drop(start).take(pageSize)
    }

    fun doVerify() {
        val achVal = verifyInputText.toDoubleOrNull() ?: return
        verifyDone = false
        verifyLoading = true
        coroutineScope.launch {
            val valid = withContext(Dispatchers.Default) {
                AchievementCalculator.verifyAchievement(achVal, notes)
            }
            verifyResult = valid
            verifyDone = true
            verifyLoading = false
        }
    }

    fun doCalcBreakSplits() {
        if (hasMatrixError) return
        val targetVal = targetAchievementText.toDoubleOrNull() ?: 100.5
        coroutineScope.launch {
            val results = withContext(Dispatchers.Default) {
                val raw = AchievementCalculator.enumerateBreakSplits(matrixInput, totalWeight, notes.breakCount)
                AchievementCalculator.sortByTarget(raw, targetVal)
            }
            calcResults = results
            calcDone = true
            currentPage = 1
        }
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = SongTheme.colors.bgApp,
        dragHandle = {
            Box(
                modifier = Modifier
                    .padding(vertical = 10.dp)
                    .width(36.dp)
                    .height(4.dp)
                    .clip(RoundedCornerShape(2.dp))
                    .background(SongTheme.colors.border)
            )
        }
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp)
                .verticalScroll(rememberScrollState())
                .padding(bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // Header
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(text = "🧮", fontSize = 16.sp)
                        Text(
                            text = "达成率与判定精密计算器",
                            fontSize = 15.sp,
                            fontWeight = FontWeight.Bold,
                            color = SongTheme.colors.textMain
                        )
                    }
                    Text(
                        text = "${song.title} · ${chart?.difficulty?.fullName ?: ""} ${chart?.level ?: ""} · 总物量 $totalNotes",
                        fontSize = 11.sp,
                        color = SongTheme.colors.textMuted,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                // Mode Selector Dropdown
                Box {
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(8.dp))
                            .background(SongTheme.colors.primary.copy(alpha = 0.12f))
                            .border(1.dp, SongTheme.colors.primary.copy(alpha = 0.3f), RoundedCornerShape(8.dp))
                            .clickable { showModeDropdown = true }
                            .padding(horizontal = 8.dp, vertical = 5.dp)
                    ) {
                        Text(
                            text = "模式: ${selectedMode.label} ▾",
                            fontSize = 10.5.sp,
                            fontWeight = FontWeight.Bold,
                            color = SongTheme.colors.primary
                        )
                    }

                    DropdownMenu(
                        expanded = showModeDropdown,
                        onDismissRequest = { showModeDropdown = false }
                    ) {
                        CalcMode.entries.forEach { mode ->
                            DropdownMenuItem(
                                text = {
                                    Text(
                                        text = mode.label,
                                        fontSize = 12.sp,
                                        fontWeight = if (selectedMode == mode) FontWeight.Bold else FontWeight.Normal,
                                        color = if (selectedMode == mode) SongTheme.colors.primary else SongTheme.colors.textMain
                                    )
                                },
                                onClick = {
                                    selectedMode = mode
                                    showModeDropdown = false
                                }
                            )
                        }
                    }
                }
            }

            // 1. Matrix Table (判定权重分布矩阵表)
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(10.dp))
                    .background(SongTheme.colors.bgCard)
                    .border(1.dp, SongTheme.colors.border, RoundedCornerShape(10.dp))
            ) {
                // Table Header
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(SongTheme.colors.bgCardSub)
                        .padding(horizontal = 8.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(text = "Note", fontSize = 10.sp, fontWeight = FontWeight.Bold, color = SongTheme.colors.textMuted, modifier = Modifier.width(48.dp))
                    Text(text = "物量", fontSize = 10.sp, fontWeight = FontWeight.Bold, color = SongTheme.colors.textMuted, textAlign = TextAlign.Center, modifier = Modifier.width(36.dp))
                    Text(text = "PERFECT", fontSize = 10.sp, fontWeight = FontWeight.Bold, color = Color(0xFFD97706), textAlign = TextAlign.Center, modifier = Modifier.weight(1.1f))
                    Text(text = "GREAT", fontSize = 10.sp, fontWeight = FontWeight.Bold, color = Color(0xFFDB2777), textAlign = TextAlign.Center, modifier = Modifier.weight(1.1f))
                    Text(text = "GOOD", fontSize = 10.sp, fontWeight = FontWeight.Bold, color = Color(0xFF059669), textAlign = TextAlign.Center, modifier = Modifier.weight(0.9f))
                    Text(text = "MISS", fontSize = 10.sp, fontWeight = FontWeight.Bold, color = Color(0xFFE11D48), textAlign = TextAlign.Center, modifier = Modifier.weight(0.9f))
                }

                HorizontalDivider(color = SongTheme.colors.borderSubtle)

                val noteRows = listOf(
                    Triple(NoteType.TAP, notes.tap, Color(0xFFEC4899)),
                    Triple(NoteType.HOLD, notes.hold, Color(0xFFF59E0B)),
                    Triple(NoteType.SLIDE, notes.slide, Color(0xFF3B82F6)),
                    Triple(NoteType.TOUCH, notes.touch, Color(0xFF0D9488)),
                    Triple(NoteType.BREAK, notes.breakCount, Color(0xFFEA580C))
                )

                noteRows.forEachIndexed { index, (nType, count, badgeColor) ->
                    if (index > 0) HorizontalDivider(color = SongTheme.colors.borderSubtle)

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 8.dp, vertical = 5.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        // Note Badge
                        Box(
                            modifier = Modifier
                                .width(48.dp)
                                .clip(RoundedCornerShape(4.dp))
                                .background(badgeColor.copy(alpha = 0.15f))
                                .padding(vertical = 2.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = nType.label,
                                fontSize = 9.5.sp,
                                fontWeight = FontWeight.Bold,
                                color = badgeColor
                            )
                        }

                        // Count
                        Text(
                            text = count.toString(),
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold,
                            fontFamily = FontFamily.Monospace,
                            color = SongTheme.colors.textMain,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.width(36.dp)
                        )

                        // PERFECT Cell
                        Box(
                            modifier = Modifier.weight(1.1f),
                            contentAlignment = Alignment.Center
                        ) {
                            val vals = AchievementCalculator.calculateCell(nType, JudgmentType.PERFECT, selectedMode, totalWeight, notes.breakCount)
                            if (nType == NoteType.TOUCH && count == 0) {
                                Text(text = "-", fontSize = 10.sp, color = SongTheme.colors.textMuted)
                            } else if (nType == NoteType.BREAK && vals.size >= 3) {
                                Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(1.dp)) {
                                    val labels = listOf("CP", "PF75", "PF50")
                                    vals.forEachIndexed { i, v ->
                                        Row(horizontalArrangement = Arrangement.spacedBy(2.dp), verticalAlignment = Alignment.CenterVertically) {
                                            Text(text = labels.getOrElse(i) { "" }, fontSize = 8.sp, color = SongTheme.colors.textSubtle)
                                            Text(text = v, fontSize = 8.5.sp, fontFamily = FontFamily.Monospace, fontWeight = if (i == 0) FontWeight.Bold else FontWeight.Normal, color = if (i == 0) Color(0xFFD97706) else SongTheme.colors.textMain)
                                        }
                                    }
                                }
                            } else {
                                Text(
                                    text = vals.firstOrNull() ?: "-",
                                    fontSize = 9.5.sp,
                                    fontFamily = FontFamily.Monospace,
                                    color = SongTheme.colors.textMain
                                )
                            }
                        }

                        // GREAT Cell
                        Box(
                            modifier = Modifier.weight(1.1f),
                            contentAlignment = Alignment.Center
                        ) {
                            val vals = AchievementCalculator.calculateCell(nType, JudgmentType.GREAT, selectedMode, totalWeight, notes.breakCount)
                            if (nType == NoteType.TOUCH && count == 0) {
                                Text(text = "-", fontSize = 10.sp, color = SongTheme.colors.textMuted)
                            } else if (nType == NoteType.BREAK && vals.size >= 3) {
                                Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(1.dp)) {
                                    val labels = listOf("2K", "1.5K", "1.2K")
                                    vals.forEachIndexed { i, v ->
                                        Row(horizontalArrangement = Arrangement.spacedBy(2.dp), verticalAlignment = Alignment.CenterVertically) {
                                            Text(text = labels.getOrElse(i) { "" }, fontSize = 8.sp, color = SongTheme.colors.textSubtle)
                                            Text(text = v, fontSize = 8.5.sp, fontFamily = FontFamily.Monospace, color = Color(0xFFDB2777))
                                        }
                                    }
                                }
                            } else {
                                Text(
                                    text = vals.firstOrNull() ?: "-",
                                    fontSize = 9.5.sp,
                                    fontFamily = FontFamily.Monospace,
                                    color = Color(0xFFDB2777)
                                )
                            }
                        }

                        // GOOD Cell
                        Box(
                            modifier = Modifier.weight(0.9f),
                            contentAlignment = Alignment.Center
                        ) {
                            val vals = AchievementCalculator.calculateCell(nType, JudgmentType.GOOD, selectedMode, totalWeight, notes.breakCount)
                            Text(
                                text = if (nType == NoteType.TOUCH && count == 0) "-" else vals.firstOrNull() ?: "-",
                                fontSize = 9.5.sp,
                                fontFamily = FontFamily.Monospace,
                                color = Color(0xFF059669)
                            )
                        }

                        // MISS Cell
                        Box(
                            modifier = Modifier.weight(0.9f),
                            contentAlignment = Alignment.Center
                        ) {
                            val vals = AchievementCalculator.calculateCell(nType, JudgmentType.MISS, selectedMode, totalWeight, notes.breakCount)
                            Text(
                                text = if (nType == NoteType.TOUCH && count == 0) "-" else vals.firstOrNull() ?: "-",
                                fontSize = 9.5.sp,
                                fontFamily = FontFamily.Monospace,
                                color = Color(0xFFE11D48)
                            )
                        }
                    }
                }
            }

            Text(
                text = "ℹ️ 表格展示各 Note 判定在当前模式下占用的达成率权重与扣分比例，结果按官方公式精确推导。",
                fontSize = 10.sp,
                color = SongTheme.colors.textMuted
            )

            // 2. Mathematical Validity Verification Box (达成率校验)
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(10.dp))
                    .background(SongTheme.colors.bgCardSub)
                    .border(1.dp, SongTheme.colors.border, RoundedCornerShape(10.dp))
                    .padding(10.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "🔍 达成率数学合法性校验",
                        fontSize = 11.5.sp,
                        fontWeight = FontWeight.Bold,
                        color = SongTheme.colors.textMain
                    )
                    Text(
                        text = "检验达成率是否存在有效判定解",
                        fontSize = 10.sp,
                        color = SongTheme.colors.textMuted
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    // Input box
                    Row(
                        modifier = Modifier
                            .weight(1f)
                            .height(36.dp)
                            .clip(RoundedCornerShape(8.dp))
                            .background(SongTheme.colors.bgCard)
                            .border(1.dp, SongTheme.colors.border, RoundedCornerShape(8.dp))
                            .padding(horizontal = 8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        BasicTextField(
                            value = verifyInputText,
                            onValueChange = { verifyInputText = it },
                            textStyle = TextStyle(
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold,
                                fontFamily = FontFamily.Monospace,
                                color = SongTheme.colors.textMain
                            ),
                            cursorBrush = SolidColor(SongTheme.colors.primary),
                            keyboardOptions = KeyboardOptions(
                                keyboardType = KeyboardType.Decimal,
                                imeAction = ImeAction.Done
                            ),
                            keyboardActions = KeyboardActions(onDone = {
                                focusManager.clearFocus()
                                doVerify()
                            }),
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                        Text(text = "%", fontSize = 12.sp, color = SongTheme.colors.textMuted)
                    }

                    // Verify button
                    Button(
                        onClick = {
                            focusManager.clearFocus()
                            doVerify()
                        },
                        enabled = !verifyLoading && verifyInputText.isNotBlank(),
                        modifier = Modifier.height(36.dp),
                        shape = RoundedCornerShape(8.dp),
                        contentPadding = PaddingValues(horizontal = 14.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = SongTheme.colors.primary)
                    ) {
                        Text(
                            text = if (verifyLoading) "验证中..." else "验证",
                            fontSize = 11.5.sp,
                            fontWeight = FontWeight.Bold,
                            color = Color.White
                        )
                    }
                }

                if (verifyDone && !verifyLoading) {
                    val resultBg = if (verifyResult) Color(0xFFECFDF5) else Color(0xFFFFF1F2)
                    val resultTextCol = if (verifyResult) Color(0xFF059669) else Color(0xFFE11D48)
                    val resultBorderCol = if (verifyResult) Color(0xFFA7F3D0) else Color(0xFFFECDD3)

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(6.dp))
                            .background(resultBg)
                            .border(1.dp, resultBorderCol, RoundedCornerShape(6.dp))
                            .padding(horizontal = 10.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(text = if (verifyResult) "✓" else "✗", fontSize = 13.sp, fontWeight = FontWeight.Bold, color = resultTextCol)
                        Text(
                            text = if (verifyResult) {
                                "合法：该达成率在数学上存在对应的有效判定组合"
                            } else {
                                "不合法：不存在任何判定组合能在该物量下得到此达成率"
                            },
                            fontSize = 10.5.sp,
                            fontWeight = FontWeight.Medium,
                            color = resultTextCol
                        )
                    }
                }
            }

            // 3. Break Splits Box (绝赞分布精密计算)
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(10.dp))
                    .background(SongTheme.colors.bgCard)
                    .border(1.dp, SongTheme.colors.border, RoundedCornerShape(10.dp))
                    .padding(10.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                // Expand header
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { breakSplitsExpanded = !breakSplitsExpanded }
                        .padding(vertical = 2.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(text = "💥", fontSize = 14.sp)
                        Text(
                            text = "绝赞分布精密计算 (Break Splits)",
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold,
                            color = SongTheme.colors.primary
                        )
                    }

                    Text(
                        text = if (breakSplitsExpanded) "收起 ▲" else "展开 ▼",
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        color = SongTheme.colors.textMuted
                    )
                }

                AnimatedVisibility(visible = breakSplitsExpanded) {
                    Column(
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier.padding(top = 4.dp)
                    ) {
                        Text(
                            text = "填写各键型判定数量矩阵，反推达成目标分数时 BREAK 的判定细分（CP / PF 0.75 / PF 0.5 / GR 2000 / GR 1500 / GR 1250）。",
                            fontSize = 10.sp,
                            color = SongTheme.colors.textMuted,
                            lineHeight = 14.sp
                        )

                        // Quick reset button
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.End
                        ) {
                            Text(
                                text = "↺ 恢复全CP初始值",
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Medium,
                                color = SongTheme.colors.primary,
                                modifier = Modifier.clickable { resetMatrix() }
                            )
                        }

                        // Matrix Input Table
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(8.dp))
                                .background(SongTheme.colors.bgApp)
                                .border(1.dp, SongTheme.colors.border, RoundedCornerShape(8.dp))
                        ) {
                            // Table Header
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .background(SongTheme.colors.bgCardSub)
                                    .padding(horizontal = 6.dp, vertical = 5.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(text = "Note", fontSize = 9.5.sp, fontWeight = FontWeight.Bold, color = SongTheme.colors.textMain, modifier = Modifier.width(36.dp))
                                Text(text = "CP", fontSize = 9.sp, fontWeight = FontWeight.Bold, color = Color(0xFFD97706), textAlign = TextAlign.Center, modifier = Modifier.weight(1f))
                                Text(text = "PF", fontSize = 9.sp, fontWeight = FontWeight.Bold, color = Color(0xFFF97316), textAlign = TextAlign.Center, modifier = Modifier.weight(1f))
                                Text(text = "GR", fontSize = 9.sp, fontWeight = FontWeight.Bold, color = Color(0xFFDB2777), textAlign = TextAlign.Center, modifier = Modifier.weight(1f))
                                Text(text = "GD", fontSize = 9.sp, fontWeight = FontWeight.Bold, color = Color(0xFF059669), textAlign = TextAlign.Center, modifier = Modifier.weight(1f))
                                Text(text = "MS", fontSize = 9.sp, fontWeight = FontWeight.Bold, color = Color(0xFFE11D48), textAlign = TextAlign.Center, modifier = Modifier.weight(1f))
                                Text(text = "总计/物量", fontSize = 9.sp, fontWeight = FontWeight.Bold, color = SongTheme.colors.textMuted, textAlign = TextAlign.End, modifier = Modifier.width(58.dp))
                            }

                            HorizontalDivider(color = SongTheme.colors.borderSubtle)

                            // Rows: TAP, HOLD, SLIDE, TOUCH, BREAK
                            MatrixInputRow("TAP", tapCp, { tapCp = it }, tapPf, { tapPf = it }, tapGr, { tapGr = it }, tapGd, { tapGd = it }, tapMs, { tapMs = it }, matrixInput.tap.total, notes.tap)
                            HorizontalDivider(color = SongTheme.colors.borderSubtle)
                            MatrixInputRow("HOLD", holdCp, { holdCp = it }, holdPf, { holdPf = it }, holdGr, { holdGr = it }, holdGd, { holdGd = it }, holdMs, { holdMs = it }, matrixInput.hold.total, notes.hold)
                            HorizontalDivider(color = SongTheme.colors.borderSubtle)
                            MatrixInputRow("SLIDE", slideCp, { slideCp = it }, slidePf, { slidePf = it }, slideGr, { slideGr = it }, slideGd, { slideGd = it }, slideMs, { slideMs = it }, matrixInput.slide.total, notes.slide)
                            HorizontalDivider(color = SongTheme.colors.borderSubtle)
                            MatrixInputRow("TOUCH", touchCp, { touchCp = it }, touchPf, { touchPf = it }, touchGr, { touchGr = it }, touchGd, { touchGd = it }, touchMs, { touchMs = it }, matrixInput.touch.total, notes.touch)
                            HorizontalDivider(color = SongTheme.colors.borderSubtle)
                            MatrixInputRow("BREAK", breakCp, { breakCp = it }, breakPf, { breakPf = it }, breakGr, { breakGr = it }, breakGd, { breakGd = it }, breakMs, { breakMs = it }, matrixInput.breakRow.total, notes.breakCount)
                        }

                        if (hasMatrixError) {
                            Text(
                                text = "⚠️ 每行判定的数量之和必须精确等于该 Note 的谱面总物量。",
                                fontSize = 10.sp,
                                color = Color(0xFFE11D48),
                                fontWeight = FontWeight.Medium
                            )
                        } else {
                            // Tolerance Banner
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(6.dp))
                                    .background(Color(0xFFFDF2F8))
                                    .border(1.dp, Color(0xFFFBCFE8), RoundedCornerShape(6.dp))
                                    .padding(8.dp),
                                verticalArrangement = Arrangement.spacedBy(2.dp)
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Text(text = "🛡️", fontSize = 11.sp)
                                    Text(
                                        text = "根据当前绝赞判定的鸟加 (100.5000%) 容错:",
                                        fontSize = 10.sp,
                                        fontWeight = FontWeight.Medium,
                                        color = Color(0xFF1F2937)
                                    )
                                }
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Text(
                                        text = breakTolerance.text,
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = Color(0xFFDB2777)
                                    )
                                    if (breakTolerance.achievable) {
                                        Text(text = "(严格 > 100.5%)", fontSize = 9.5.sp, color = SongTheme.colors.textMuted)
                                    }
                                }
                            }
                        }

                        // Goal Input Row & Start Calc Button
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(text = "目标达成率:", fontSize = 11.sp, fontWeight = FontWeight.Bold, color = SongTheme.colors.textMain)

                            Row(
                                modifier = Modifier
                                    .weight(1f)
                                    .height(34.dp)
                                    .clip(RoundedCornerShape(6.dp))
                                    .background(SongTheme.colors.bgApp)
                                    .border(1.dp, SongTheme.colors.border, RoundedCornerShape(6.dp))
                                    .padding(horizontal = 8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                BasicTextField(
                                    value = targetAchievementText,
                                    onValueChange = { targetAchievementText = it },
                                    textStyle = TextStyle(
                                        fontSize = 11.5.sp,
                                        fontWeight = FontWeight.Bold,
                                        fontFamily = FontFamily.Monospace,
                                        color = SongTheme.colors.textMain
                                    ),
                                    cursorBrush = SolidColor(SongTheme.colors.primary),
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal, imeAction = ImeAction.Done),
                                    keyboardActions = KeyboardActions(onDone = {
                                        focusManager.clearFocus()
                                        doCalcBreakSplits()
                                    }),
                                    singleLine = true,
                                    modifier = Modifier.weight(1f)
                                )
                                Text(text = "%", fontSize = 11.sp, color = SongTheme.colors.textMuted)
                            }

                            Button(
                                onClick = {
                                    focusManager.clearFocus()
                                    doCalcBreakSplits()
                                },
                                enabled = !hasMatrixError,
                                modifier = Modifier.height(34.dp),
                                shape = RoundedCornerShape(6.dp),
                                contentPadding = PaddingValues(horizontal = 12.dp),
                                colors = ButtonDefaults.buttonColors(containerColor = SongTheme.colors.primary)
                            ) {
                                Text(text = "开始计算", fontSize = 11.sp, fontWeight = FontWeight.Bold, color = Color.White)
                            }
                        }

                        // Results Table
                        if (calcResults.isNotEmpty()) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(SongTheme.colors.bgCard)
                                    .border(1.dp, SongTheme.colors.border, RoundedCornerShape(8.dp))
                            ) {
                                // Results Header
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .background(SongTheme.colors.bgCardSub)
                                        .padding(horizontal = 6.dp, vertical = 5.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(text = "达成率", fontSize = 9.5.sp, fontWeight = FontWeight.Bold, color = SongTheme.colors.textMuted, modifier = Modifier.width(84.dp))
                                    Text(text = "鸟加容错", fontSize = 9.sp, fontWeight = FontWeight.Bold, color = Color(0xFFDB2777), textAlign = TextAlign.Center, modifier = Modifier.width(52.dp))
                                    Text(text = "P0.75", fontSize = 9.sp, fontWeight = FontWeight.Bold, color = Color(0xFFD97706), textAlign = TextAlign.Center, modifier = Modifier.weight(1f))
                                    Text(text = "P0.50", fontSize = 9.sp, fontWeight = FontWeight.Bold, color = Color(0xFFD97706), textAlign = TextAlign.Center, modifier = Modifier.weight(1f))
                                    Text(text = "G2000", fontSize = 9.sp, fontWeight = FontWeight.Bold, color = Color(0xFFDB2777), textAlign = TextAlign.Center, modifier = Modifier.weight(1f))
                                    Text(text = "G1500", fontSize = 9.sp, fontWeight = FontWeight.Bold, color = Color(0xFFDB2777), textAlign = TextAlign.Center, modifier = Modifier.weight(1f))
                                    Text(text = "G1250", fontSize = 9.sp, fontWeight = FontWeight.Bold, color = Color(0xFFDB2777), textAlign = TextAlign.Center, modifier = Modifier.weight(1f))
                                }

                                HorizontalDivider(color = SongTheme.colors.borderSubtle)

                                pagedResults.forEachIndexed { idx, res ->
                                    val isRecommended = (idx == 0 && currentPage == 1)
                                    val rowBg = if (isRecommended) Color(0xFFFFFBEB) else SongTheme.colors.bgCard

                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .background(rowBg)
                                            .padding(horizontal = 6.dp, vertical = 5.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        // Achievement
                                        Row(
                                            modifier = Modifier.width(84.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(2.dp)
                                        ) {
                                            Text(
                                                text = String.format(Locale.US, "%.4f%%", res.achievement),
                                                fontSize = 9.sp,
                                                fontFamily = FontFamily.Monospace,
                                                fontWeight = FontWeight.Bold,
                                                color = SongTheme.colors.textMain
                                            )
                                            if (isRecommended) {
                                                Box(
                                                    modifier = Modifier
                                                        .clip(RoundedCornerShape(3.dp))
                                                        .background(Color(0xFFFEF3C7))
                                                        .padding(horizontal = 2.dp, vertical = 1.dp)
                                                ) {
                                                    Text(text = "推荐", fontSize = 7.5.sp, fontWeight = FontWeight.Bold, color = Color(0xFFB45309))
                                                }
                                            }
                                        }

                                        // Tolerance
                                        val tol = AchievementCalculator.calcTapGreatTolerance(res.achievement, totalWeight)
                                        Box(
                                            modifier = Modifier.width(52.dp),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            if (tol.achievable) {
                                                Text(
                                                    text = "+${tol.tolerance}粉",
                                                    fontSize = 9.sp,
                                                    fontWeight = FontWeight.Bold,
                                                    color = Color(0xFFDB2777)
                                                )
                                            } else {
                                                Text(
                                                    text = "不可达",
                                                    fontSize = 8.5.sp,
                                                    color = SongTheme.colors.textMuted
                                                )
                                            }
                                        }

                                        // Splits
                                        Text(text = res.split.pf075.toString(), fontSize = 9.sp, fontFamily = FontFamily.Monospace, textAlign = TextAlign.Center, modifier = Modifier.weight(1f), color = SongTheme.colors.textMain)
                                        Text(text = res.split.pf050.toString(), fontSize = 9.sp, fontFamily = FontFamily.Monospace, textAlign = TextAlign.Center, modifier = Modifier.weight(1f), color = SongTheme.colors.textMain)
                                        Text(text = res.split.gr2000.toString(), fontSize = 9.sp, fontFamily = FontFamily.Monospace, textAlign = TextAlign.Center, modifier = Modifier.weight(1f), color = SongTheme.colors.textMain)
                                        Text(text = res.split.gr1500.toString(), fontSize = 9.sp, fontFamily = FontFamily.Monospace, textAlign = TextAlign.Center, modifier = Modifier.weight(1f), color = SongTheme.colors.textMain)
                                        Text(text = res.split.gr1250.toString(), fontSize = 9.sp, fontFamily = FontFamily.Monospace, textAlign = TextAlign.Center, modifier = Modifier.weight(1f), color = SongTheme.colors.textMain)
                                    }

                                    if (idx < pagedResults.lastIndex) {
                                        HorizontalDivider(color = SongTheme.colors.borderSubtle)
                                    }
                                }
                            }

                            // Pagination
                            if (totalPages > 1) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = "共 ${calcResults.size} 条，第 $currentPage/$totalPages 页",
                                        fontSize = 10.sp,
                                        color = SongTheme.colors.textMuted
                                    )

                                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                        OutlinedButton(
                                            onClick = { if (currentPage > 1) currentPage-- },
                                            enabled = currentPage > 1,
                                            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp),
                                            shape = RoundedCornerShape(4.dp),
                                            modifier = Modifier.height(26.dp)
                                        ) {
                                            Text(text = "上一页", fontSize = 10.sp)
                                        }
                                        OutlinedButton(
                                            onClick = { if (currentPage < totalPages) currentPage++ },
                                            enabled = currentPage < totalPages,
                                            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp),
                                            shape = RoundedCornerShape(4.dp),
                                            modifier = Modifier.height(26.dp)
                                        ) {
                                            Text(text = "下一页", fontSize = 10.sp)
                                        }
                                    }
                                }
                            }
                        } else if (calcDone) {
                            Text(
                                text = "未找到符合该判定组合的绝赞分布解",
                                fontSize = 11.sp,
                                color = SongTheme.colors.textMuted,
                                textAlign = TextAlign.Center,
                                modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp)
                            )
                        }
                    }
                }
            }

            // Close Button
            Button(
                onClick = onDismiss,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(44.dp),
                shape = RoundedCornerShape(12.dp),
                colors = ButtonDefaults.buttonColors(containerColor = SongTheme.colors.primary)
            ) {
                Text(text = "关闭", fontSize = 13.sp, fontWeight = FontWeight.Bold, color = Color.White)
            }
        }
    }
}

@Composable
private fun MatrixInputRow(
    name: String,
    cp: String, onCpChange: (String) -> Unit,
    pf: String, onPfChange: (String) -> Unit,
    gr: String, onGrChange: (String) -> Unit,
    gd: String, onGdChange: (String) -> Unit,
    ms: String, onMsChange: (String) -> Unit,
    sum: Int,
    target: Int
) {
    val isError = sum != target

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 6.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = name,
            fontSize = 9.5.sp,
            fontWeight = FontWeight.Bold,
            color = SongTheme.colors.textMain,
            modifier = Modifier.width(36.dp)
        )

        MatrixCellInput(value = cp, onValueChange = onCpChange, modifier = Modifier.weight(1f))
        MatrixCellInput(value = pf, onValueChange = onPfChange, modifier = Modifier.weight(1f))
        MatrixCellInput(value = gr, onValueChange = onGrChange, modifier = Modifier.weight(1f))
        MatrixCellInput(value = gd, onValueChange = onGdChange, modifier = Modifier.weight(1f))
        MatrixCellInput(value = ms, onValueChange = onMsChange, modifier = Modifier.weight(1f))

        Text(
            text = "$sum/$target",
            fontSize = 9.sp,
            fontWeight = FontWeight.Bold,
            fontFamily = FontFamily.Monospace,
            color = if (isError) Color(0xFFE11D48) else SongTheme.colors.textMain,
            textAlign = TextAlign.End,
            modifier = Modifier.width(58.dp)
        )
    }
}

@Composable
private fun MatrixCellInput(
    value: String,
    onValueChange: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier
            .padding(horizontal = 1.dp)
            .height(26.dp)
            .clip(RoundedCornerShape(4.dp))
            .background(SongTheme.colors.bgCard)
            .border(0.5.dp, SongTheme.colors.border, RoundedCornerShape(4.dp)),
        contentAlignment = Alignment.Center
    ) {
        BasicTextField(
            value = value,
            onValueChange = { newVal ->
                if (newVal.all { it.isDigit() } && newVal.length <= 5) {
                    onValueChange(newVal)
                }
            },
            textStyle = TextStyle(
                fontSize = 10.sp,
                fontFamily = FontFamily.Monospace,
                fontWeight = FontWeight.Medium,
                color = SongTheme.colors.textMain,
                textAlign = TextAlign.Center
            ),
            cursorBrush = SolidColor(SongTheme.colors.primary),
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
            singleLine = true,
            modifier = Modifier.fillMaxWidth()
        )
    }
}
