package com.balloon.vault.ui.screens

import android.content.Intent
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.draggable
import androidx.compose.foundation.gestures.rememberDraggableState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.IntOffset
import androidx.compose.runtime.rememberCoroutineScope
import kotlinx.coroutines.launch
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.outlined.Description
import androidx.compose.material.icons.outlined.FileDownload
import androidx.compose.material.icons.outlined.KeyboardArrowDown
import androidx.compose.material.icons.outlined.Visibility
import androidx.compose.material.icons.outlined.VisibilityOff
import androidx.compose.material.icons.outlined.VpnKey
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.balloon.vault.data.remote.TokenValidationResult
import com.balloon.vault.ui.theme.BalloonColors
import com.balloon.vault.ui.theme.BalloonShapes
import com.balloon.vault.ui.viewmodel.SettingsViewModel
import java.util.Locale
import kotlin.math.roundToInt

/**
 * Pixel-accurate Settings Screen matching the attached SETTINGS reference (`media_1797789737894_0248e076.jpg`):
 * - API & MODEL card (`Gemini API Key` masked + green `● Connected` + `>`, `Default Model` `Gemini Helium ⌄` pill)
 * - CONTEXT & MEMORY card (`Rolling History Window` + `<N> messages` in blue + blue slider + helper caption)
 * - USAGE & COST card (`This Month • <X>k tokens • Est. $Y` + segmented Blue Input / Purple Output progress bar + `Input: ... • Output: ...`)
 * - DATA & BACKUP card (`Export Vault as JSON` + `>`, `Export Vault as Markdown` + `>`)
 * - Footer: `Balloon v1.0 • Stored locally in Android Keystore`
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(
    viewModel: SettingsViewModel,
    onBack: () -> Unit
) {
    val apiKey by viewModel.apiKeyField.collectAsState()
    val validation by viewModel.validationResult.collectAsState()
    val rollingTurns by viewModel.rollingWindowTurns.collectAsState()
    val usage by viewModel.tokenUsageSummary.collectAsState()

    var showEditApiKeySheet by rememberSaveable { mutableStateOf(false) }
    val context = LocalContext.current

    val maskedKeyPreview = remember(apiKey) {
        val clean = apiKey.trim()
        when {
            clean.length >= 10 -> "${clean.take(10)}••••••••"
            clean.isNotEmpty() -> "${clean.take(4)}••••••"
            else -> "Tap to connect"
        }
    }

    val isConnected = validation is TokenValidationResult.Valid ||
        validation is TokenValidationResult.RateLimited ||
        (apiKey.trim().length >= 14 && validation !is TokenValidationResult.Invalid)

    val totalTok = usage.totalTokens.coerceAtLeast(0L)
    val inTok = usage.inputTokens.coerceAtLeast(0L)
    val outTok = usage.outputTokens.coerceAtLeast(0L)
    val splitDenom = (inTok + outTok).coerceAtLeast(1L).toFloat()
    val inputFrac = if (inTok + outTok > 0L) (inTok.toFloat() / splitDenom).coerceIn(0f, 1f) else 0f
    val outputFrac = if (inTok + outTok > 0L) (outTok.toFloat() / splitDenom).coerceIn(0f, 1f - inputFrac) else 0f
    val estUsd = (totalTok.toDouble() / 1_000_000.0) * 0.35

    val glassCardFill = remember {
        Brush.verticalGradient(listOf(Color(0xBF1A1C24), Color(0xDF101116)))
    }
    val glassCardRim = remember {
        Brush.verticalGradient(
            listOf(
                Color.White.copy(alpha = 0.24f),
                Color.White.copy(alpha = 0.08f),
                Color.White.copy(alpha = 0.14f)
            )
        )
    }

    val scope = rememberCoroutineScope()
    val density = LocalDensity.current
    val settingsDragOffset = remember { Animatable(0f) }

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val screenW = with(density) { maxWidth.toPx() }.coerceAtLeast(1f)
        val settingsDragState = rememberDraggableState { delta ->
            val next = (settingsDragOffset.value + delta * 0.42f).coerceIn(0f, screenW * 0.24f)
            scope.launch { settingsDragOffset.snapTo(next) }
        }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .offset { IntOffset(settingsDragOffset.value.roundToInt(), 0) }
            .background(BalloonColors.OledBlack)
            .statusBarsPadding()
            .navigationBarsPadding()
            .draggable(
                state = settingsDragState,
                orientation = Orientation.Horizontal,
                onDragStopped = { velocity ->
                    if (velocity > 550f || settingsDragOffset.value > screenW * 0.11f) {
                        onBack()
                    } else {
                        scope.launch {
                            settingsDragOffset.animateTo(
                                targetValue = 0f,
                                animationSpec = spring(
                                    dampingRatio = Spring.DampingRatioNoBouncy,
                                    stiffness = Spring.StiffnessMedium
                                )
                            )
                        }
                    }
                }
            )
    ) {
        // Clean borderless Top Bar: `<` left, `Settings` center
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(56.dp)
                .padding(horizontal = 10.dp)
        ) {
            IconButton(
                onClick = onBack,
                modifier = Modifier.align(Alignment.CenterStart)
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowLeft,
                    contentDescription = "Back",
                    tint = BalloonColors.TextPrimary,
                    modifier = Modifier.size(28.dp)
                )
            }
            Text(
                text = "Settings",
                color = BalloonColors.TextPrimary,
                fontSize = 18.sp,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.align(Alignment.Center)
            )
        }

        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 10.dp)
        ) {
            // --- 1. API & MODEL ---
            SectionLabel("API & MODEL")
            Spacer(modifier = Modifier.height(8.dp))
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .graphicsLayer()
                    .clip(RoundedCornerShape(22.dp))
                    .background(glassCardFill)
                    .border(1.dp, glassCardRim, RoundedCornerShape(22.dp))
            ) {
                // Row 1: Gemini API Key
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { showEditApiKeySheet = true }
                        .padding(horizontal = 16.dp, vertical = 14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = "Gemini API Key",
                        color = BalloonColors.TextPrimary,
                        fontSize = 15.sp,
                        fontWeight = FontWeight.Medium
                    )

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Column(horizontalAlignment = Alignment.End) {
                            Text(
                                text = maskedKeyPreview,
                                color = Color(0xFFE5E7EB),
                                fontSize = 13.5.sp
                            )
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(5.dp)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(6.dp)
                                        .clip(CircleShape)
                                        .background(
                                            if (isConnected) BalloonColors.ValidatedGreen
                                            else BalloonColors.WarningAmber
                                        )
                                )
                                Text(
                                    text = when (validation) {
                                        is TokenValidationResult.Validating -> "Validating..."
                                        is TokenValidationResult.Invalid -> "Invalid key"
                                        else -> if (isConnected) "Connected" else "Tap to set"
                                    },
                                    color = if (isConnected) BalloonColors.ValidatedGreen else BalloonColors.WarningAmber,
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Medium
                                )
                            }
                        }

                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                            contentDescription = "Edit API Key",
                            tint = BalloonColors.TextMuted,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }

                HorizontalDivider(
                    color = Color(0xFF20222A),
                    thickness = 1.dp,
                    modifier = Modifier.padding(horizontal = 16.dp)
                )

                // Row 2: Default Model (Sole model: Gemini Helium)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 13.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = "Default Model",
                        color = BalloonColors.TextPrimary,
                        fontSize = 15.sp,
                        fontWeight = FontWeight.Medium
                    )

                    Row(
                        modifier = Modifier
                            .clip(CircleShape)
                            .background(Color(0xFF1F2129))
                            .border(1.dp, Color(0xFF2E313C), CircleShape)
                            .padding(horizontal = 13.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Text(
                            text = "Gemini Helium",
                            color = Color(0xFFE5E7EB),
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Medium
                        )
                        Icon(
                            imageVector = Icons.Outlined.KeyboardArrowDown,
                            contentDescription = null,
                            tint = BalloonColors.TextSecondary,
                            modifier = Modifier.size(15.dp)
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(22.dp))

            // --- 2. CONTEXT & MEMORY ---
            SectionLabel("CONTEXT & MEMORY")
            Spacer(modifier = Modifier.height(8.dp))
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .graphicsLayer()
                    .clip(RoundedCornerShape(22.dp))
                    .background(glassCardFill)
                    .border(1.dp, glassCardRim, RoundedCornerShape(22.dp))
                    .padding(horizontal = 16.dp, vertical = 15.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Rolling History Window",
                        color = BalloonColors.TextPrimary,
                        fontSize = 15.sp,
                        fontWeight = FontWeight.Medium
                    )
                    Text(
                        text = "$rollingTurns messages",
                        color = BalloonColors.AccentBlue,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                }

                Spacer(modifier = Modifier.height(4.dp))

                Slider(
                    value = rollingTurns.toFloat(),
                    onValueChange = { raw ->
                        val snapped = ((raw / 2f).roundToInt() * 2).coerceIn(4, 48)
                        viewModel.updateRollingWindow(snapped)
                    },
                    valueRange = 4f..48f,
                    colors = SliderDefaults.colors(
                        thumbColor = BalloonColors.AccentBlue,
                        activeTrackColor = BalloonColors.AccentBlue,
                        inactiveTrackColor = Color(0xFF262932)
                    ),
                    modifier = Modifier.height(34.dp)
                )

                Text(
                    text = "Limits past messages sent per request to save tokens",
                    color = Color(0xFF8E929E),
                    fontSize = 12.sp
                )
            }

            Spacer(modifier = Modifier.height(22.dp))

            // --- 3. USAGE & COST ---
            SectionLabel("USAGE & COST")
            Spacer(modifier = Modifier.height(8.dp))
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .graphicsLayer()
                    .clip(RoundedCornerShape(22.dp))
                    .background(glassCardFill)
                    .border(1.dp, glassCardRim, RoundedCornerShape(22.dp))
                    .padding(horizontal = 16.dp, vertical = 15.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = "Total Used",
                        color = BalloonColors.TextPrimary,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                    Text("·", color = BalloonColors.TextMuted, fontSize = 14.sp)
                    Text(
                        text = "${formatCompactTokens(totalTok)} tokens",
                        color = BalloonColors.TextPrimary,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Medium
                    )
                    Text("·", color = BalloonColors.TextMuted, fontSize = 14.sp)
                    Text(
                        text = String.format(Locale.US, "Est. $%.2f", estUsd),
                        color = BalloonColors.TextSecondary,
                        fontSize = 13.5.sp
                    )
                }

                // Sent vs. Replies Ratio Bar (1M context window is per-chat, shown in chat ••• menu)
                BoxWithConstraints(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(10.dp)
                        .clip(CircleShape)
                        .background(Color(0xFF23262F))
                ) {
                    val trackWidth = maxWidth
                    val minSliver = 10.dp
                    val sentWidth = if (inTok > 0L) {
                        (trackWidth * inputFrac).coerceAtLeast(minSliver).coerceAtMost(trackWidth)
                    } else 0.dp
                    val remainingAfterSent = (trackWidth - sentWidth - if (inTok > 0L && outTok > 0L) 2.dp else 0.dp)
                        .coerceAtLeast(0.dp)
                    val repliesWidth = if (outTok > 0L) {
                        (trackWidth * outputFrac).coerceAtLeast(minSliver).coerceAtMost(remainingAfterSent)
                    } else 0.dp

                    Row(modifier = Modifier.fillMaxSize()) {
                        if (sentWidth > 0.dp) {
                            Box(
                                modifier = Modifier
                                    .fillMaxHeight()
                                    .width(sentWidth)
                                    .clip(RoundedCornerShape(topStart = 5.dp, bottomStart = 5.dp, topEnd = 2.dp, bottomEnd = 2.dp))
                                    .background(Color(0xFF3B82F6))
                            )
                        }
                        if (sentWidth > 0.dp && repliesWidth > 0.dp) {
                            Spacer(modifier = Modifier.width(2.dp))
                        }
                        if (repliesWidth > 0.dp) {
                            Box(
                                modifier = Modifier
                                    .fillMaxHeight()
                                    .width(repliesWidth)
                                    .clip(RoundedCornerShape(topStart = 2.dp, bottomStart = 2.dp, topEnd = 5.dp, bottomEnd = 5.dp))
                                    .background(Color(0xFFA855F7))
                            )
                        }
                    }
                }

                // Legend Row: Left `● Sent: <val>` & `● Replies: <val>`, Right `Free tier`
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(8.dp)
                                    .clip(CircleShape)
                                    .background(Color(0xFF3B82F6))
                            )
                            Text(
                                text = "Sent: ${formatCompactTokens(inTok)}",
                                color = Color(0xFF9CA3AF),
                                fontSize = 12.5.sp
                            )
                        }
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(8.dp)
                                    .clip(CircleShape)
                                    .background(Color(0xFFA855F7))
                            )
                            Text(
                                text = "Replies: ${formatCompactTokens(outTok)}",
                                color = Color(0xFF9CA3AF),
                                fontSize = 12.5.sp
                            )
                        }
                    }

                    Text(
                        text = "All chats",
                        color = Color(0xFF8E929E),
                        fontSize = 12.5.sp
                    )
                }
            }

            Spacer(modifier = Modifier.height(22.dp))

            // --- 4. DATA & BACKUP ---
            SectionLabel("DATA & BACKUP")
            Spacer(modifier = Modifier.height(8.dp))
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .graphicsLayer()
                    .clip(RoundedCornerShape(22.dp))
                    .background(glassCardFill)
                    .border(1.dp, glassCardRim, RoundedCornerShape(22.dp))
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable {
                            viewModel.exportJson { jsonContent ->
                                val send = Intent(Intent.ACTION_SEND).apply {
                                    type = "application/json"
                                    putExtra(Intent.EXTRA_SUBJECT, "balloon_vault_export.json")
                                    putExtra(Intent.EXTRA_TEXT, jsonContent)
                                }
                                runCatching {
                                    context.startActivity(Intent.createChooser(send, "Export Vault JSON"))
                                }
                            }
                        }
                        .padding(horizontal = 16.dp, vertical = 15.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Icon(
                        imageVector = Icons.Outlined.FileDownload,
                        contentDescription = null,
                        tint = BalloonColors.TextSecondary,
                        modifier = Modifier.size(19.dp)
                    )
                    Text(
                        text = "Export Vault as JSON",
                        color = BalloonColors.TextPrimary,
                        fontSize = 15.sp,
                        fontWeight = FontWeight.Medium,
                        modifier = Modifier.weight(1f)
                    )
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                        contentDescription = null,
                        tint = BalloonColors.TextMuted,
                        modifier = Modifier.size(18.dp)
                    )
                }

                HorizontalDivider(
                    color = Color(0xFF20222A),
                    thickness = 1.dp,
                    modifier = Modifier.padding(horizontal = 16.dp)
                )

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable {
                            viewModel.exportMarkdown { mdContent ->
                                val send = Intent(Intent.ACTION_SEND).apply {
                                    type = "text/markdown"
                                    putExtra(Intent.EXTRA_SUBJECT, "balloon_vault_export.md")
                                    putExtra(Intent.EXTRA_TEXT, mdContent)
                                }
                                runCatching {
                                    context.startActivity(Intent.createChooser(send, "Export Vault Markdown"))
                                }
                            }
                        }
                        .padding(horizontal = 16.dp, vertical = 15.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Description,
                        contentDescription = null,
                        tint = BalloonColors.TextSecondary,
                        modifier = Modifier.size(19.dp)
                    )
                    Text(
                        text = "Export Vault as Markdown",
                        color = BalloonColors.TextPrimary,
                        fontSize = 15.sp,
                        fontWeight = FontWeight.Medium,
                        modifier = Modifier.weight(1f)
                    )
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                        contentDescription = null,
                        tint = BalloonColors.TextMuted,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }

            Spacer(modifier = Modifier.height(28.dp))

            Text(
                text = "Balloon v1.0 • Stored locally in Android Keystore",
                color = BalloonColors.TextMuted,
                fontSize = 12.sp,
                textAlign = TextAlign.Center,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 16.dp)
            )
        }
    }
    }

    // Extra-rounded bottom sheet for editing/pasting & validating API Key
    if (showEditApiKeySheet) {
        val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        var keyVisible by rememberSaveable { mutableStateOf(false) }
        val clipboard = LocalClipboardManager.current

        ModalBottomSheet(
            onDismissRequest = { showEditApiKeySheet = false },
            sheetState = sheetState,
            shape = BalloonShapes.BottomSheet,
            containerColor = BalloonColors.SurfaceDark,
            scrimColor = Color.Black.copy(alpha = 0.78f)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .navigationBarsPadding()
                    .imePadding()
                    .padding(horizontal = 20.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                Text(
                    text = "Update Gemini API Key",
                    color = BalloonColors.TextPrimary,
                    fontSize = 17.sp,
                    fontWeight = FontWeight.Bold
                )

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(52.dp)
                        .clip(BalloonShapes.PillInput)
                        .background(BalloonColors.SurfaceSheetInput)
                        .border(1.dp, BalloonColors.BorderHairline, BalloonShapes.PillInput)
                        .padding(start = 16.dp, end = 8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.Outlined.VpnKey,
                        contentDescription = null,
                        tint = BalloonColors.TextSecondary,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(10.dp))
                    Box(modifier = Modifier.weight(1f)) {
                        if (apiKey.isEmpty()) {
                            Text("AIzaSy... or AQ...", color = BalloonColors.TextMuted, fontSize = 14.sp)
                        }
                        BasicTextField(
                            value = apiKey,
                            onValueChange = viewModel::onApiKeyEdited,
                            singleLine = true,
                            textStyle = TextStyle(color = BalloonColors.TextPrimary, fontSize = 14.sp),
                            cursorBrush = SolidColor(BalloonColors.AccentBlue),
                            visualTransformation = if (keyVisible) VisualTransformation.None else PasswordVisualTransformation(),
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                    IconButton(onClick = { keyVisible = !keyVisible }, modifier = Modifier.size(36.dp)) {
                        Icon(
                            imageVector = if (keyVisible) Icons.Outlined.VisibilityOff else Icons.Outlined.Visibility,
                            contentDescription = null,
                            tint = BalloonColors.TextSecondary,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                    Box(
                        modifier = Modifier
                            .clip(CircleShape)
                            .background(BalloonColors.SurfaceButtonSubtle)
                            .border(1.dp, BalloonColors.BorderHairline, CircleShape)
                            .clickable {
                                val clip = clipboard.getText()?.text?.trim().orEmpty()
                                if (clip.isNotEmpty()) viewModel.onApiKeyEdited(clip)
                            }
                            .padding(horizontal = 12.dp, vertical = 6.dp)
                    ) {
                        Text("Paste", color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                    }
                }

                TokenValidationCard(validation = validation)

                Button(
                    onClick = {
                        viewModel.testAndSaveKey {
                            showEditApiKeySheet = false
                        }
                    },
                    shape = BalloonShapes.PillInput,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = BalloonColors.AccentBlue,
                        contentColor = Color.White
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(50.dp)
                ) {
                    Text("Validate & Save Key", fontSize = 14.5.sp, fontWeight = FontWeight.SemiBold)
                }

                Spacer(modifier = Modifier.height(8.dp))
            }
        }
    }
}

@Composable
private fun SectionLabel(text: String) {
    Text(
        text = text,
        color = Color(0xFF8E929E),
        fontSize = 11.5.sp,
        fontWeight = FontWeight.SemiBold,
        letterSpacing = 0.8.sp,
        modifier = Modifier.padding(start = 4.dp)
    )
}

private fun formatCompactTokens(tokens: Long): String {
    return when {
        tokens >= 1_000_000L && tokens % 1_000_000L == 0L -> "${tokens / 1_000_000L}M"
        tokens >= 1_000_000L -> String.format(Locale.US, "%.1fM", tokens / 1_000_000.0)
        tokens >= 1_000L -> String.format(Locale.US, "%.1fk", tokens / 1_000.0)
        else -> tokens.toString()
    }
}
