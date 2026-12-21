package com.balloon.vault.ui.screens

import androidx.compose.foundation.Image
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.Cancel
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Popup
import androidx.compose.ui.window.PopupProperties
import com.balloon.vault.data.local.FolderWithCount
import com.balloon.vault.data.local.PrepromptEntity
import com.balloon.vault.ui.components.FolderStyleCatalog
import com.balloon.vault.ui.components.FrostedGlassFolderCard
import com.balloon.vault.ui.components.MiniFrostedFolderIcon
import com.balloon.vault.ui.components.MinimalGlyphIcon
import com.balloon.vault.ui.components.StickerImage
import com.balloon.vault.ui.components.StickerPack
import com.balloon.vault.ui.components.StickerPackRepository
import com.balloon.vault.ui.theme.BalloonColors
import com.balloon.vault.ui.theme.BalloonShapes
import java.text.NumberFormat
import java.util.Locale
import kotlin.math.roundToInt

/**
 * Screen 5A: Compact, narrow, pure-dark (`#141518`) extra-rounded Anchored Popup
 * right above the `Save to folder` button.
 */
@Composable
fun SaveToFolderAnchoredPopup(
    folders: List<FolderWithCount>,
    offset: IntOffset,
    onDismiss: () -> Unit,
    onSelectFolder: (FolderWithCount) -> Unit,
    onCreateNewFolderClick: () -> Unit
) {
    Popup(
        alignment = Alignment.TopStart,
        offset = offset,
        properties = PopupProperties(focusable = true),
        onDismissRequest = onDismiss
    ) {
        Column(
            modifier = Modifier
                .width(218.dp)
                .clip(BalloonShapes.CompactPopup)
                .background(BalloonColors.SurfacePopover)
                .border(1.dp, BalloonColors.BorderHairline, BalloonShapes.CompactPopup)
                .padding(vertical = 10.dp)
        ) {
            // Header: "Save to Folder" + X
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp, vertical = 4.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Save to Folder",
                    color = BalloonColors.TextPrimary,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.SemiBold
                )
                Icon(
                    imageVector = Icons.Outlined.Close,
                    contentDescription = "Close",
                    tint = BalloonColors.TextSecondary,
                    modifier = Modifier
                        .size(16.dp)
                        .clickable { onDismiss() }
                )
            }

            Spacer(modifier = Modifier.height(4.dp))

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 230.dp)
                    .verticalScroll(rememberScrollState())
            ) {
                folders.forEach { item ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { onSelectFolder(item) }
                            .padding(horizontal = 14.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        MiniFrostedFolderIcon(
                            stickerKey = item.folder.stickerKey,
                            glassTintKey = item.folder.glassTintKey,
                            width = 28.dp,
                            height = 22.dp
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = item.folder.name,
                                color = BalloonColors.TextPrimary,
                                fontSize = 13.sp,
                                fontWeight = FontWeight.Medium,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = "${item.itemCount} items",
                                color = BalloonColors.TextSecondary,
                                fontSize = 11.sp
                            )
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(4.dp))
            HorizontalDivider(color = BalloonColors.DividerSubtle, thickness = 1.dp)

            // Bottom `+ Create New Folder` row
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { onCreateNewFolderClick() }
                    .padding(horizontal = 14.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Icon(
                    imageVector = Icons.Outlined.Add,
                    contentDescription = null,
                    tint = BalloonColors.AccentBlueLight,
                    modifier = Modifier.size(15.dp)
                )
                Text(
                    text = "Create New Folder",
                    color = BalloonColors.AccentBlueLight,
                    fontSize = 12.5.sp,
                    fontWeight = FontWeight.Medium
                )
            }
        }
    }
}

/**
 * Screen 5B: Create Folder Extra-Rounded Modal Bottom Sheet (Telegram-Style Sticker Picker + 7 Folder Themes):
 * - NO `Inner Card Theme` section.
 * - Top bar: `Cancel` (left), `New Folder` (center), blue pill `Create` (upper right).
 * - Live frosted folder preview + extra-rounded pill `Folder name`.
 * - `Sticker`: 2 stacked `LazyRow` strips (Pack Selector strip + single horizontal Sticker strip).
 * - `Folder Theme`: 7 glossy translucent circular swatches with outer ring + white checkmark.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CreateFolderModalSheet(
    onDismiss: () -> Unit,
    onCreate: (name: String, stickerKey: String, folderThemeKey: String) -> Unit
) {
    val context = LocalContext.current
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    var folderName by rememberSaveable { mutableStateOf("") }
    var selectedSticker by rememberSaveable { mutableStateOf("atom") }
    var selectedThemeKey by rememberSaveable { mutableStateOf("smoke") }
    var activePackId by rememberSaveable { mutableStateOf("builtin_icons") }

    var stickerPacks by remember {
        mutableStateOf(
            listOf(
                StickerPack(
                    id = "builtin_icons",
                    title = "Icons",
                    isBuiltInIconsPack = true,
                    coverSticker = FolderStyleCatalog.builtInStickers.first(),
                    stickers = FolderStyleCatalog.builtInStickers
                )
            )
        )
    }

    LaunchedEffect(Unit) {
        stickerPacks = StickerPackRepository.loadPacks(context)
    }

    val activePack = remember(stickerPacks, activePackId) {
        stickerPacks.firstOrNull { it.id == activePackId } ?: stickerPacks.first()
    }
    val activeTheme = remember(selectedThemeKey) {
        FolderStyleCatalog.resolveFolderTheme(selectedThemeKey)
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        shape = BalloonShapes.BottomSheet,
        containerColor = BalloonColors.SurfaceDark,
        scrimColor = Color.Black.copy(alpha = 0.72f),
        dragHandle = { SheetDragHandle() }
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .imePadding()
                .padding(vertical = 6.dp)
                .verticalScroll(rememberScrollState())
        ) {
            // Top bar: Cancel | New Folder | Create (blue pill)
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp)
                    .padding(bottom = 16.dp)
            ) {
                Text(
                    text = "Cancel",
                    color = BalloonColors.TextSecondary,
                    fontSize = 15.sp,
                    modifier = Modifier
                        .align(Alignment.CenterStart)
                        .clickable { onDismiss() }
                        .padding(vertical = 6.dp)
                )

                Text(
                    text = "New Folder",
                    color = BalloonColors.TextPrimary,
                    fontSize = 16.5.sp,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.align(Alignment.Center)
                )

                Box(
                    modifier = Modifier
                        .align(Alignment.CenterEnd)
                        .clip(CircleShape)
                        .background(
                            if (folderName.isNotBlank()) BalloonColors.AccentBlue
                            else BalloonColors.AccentBlue.copy(alpha = 0.45f)
                        )
                        .clickable(enabled = folderName.isNotBlank()) {
                            onCreate(folderName.trim(), selectedSticker, selectedThemeKey)
                        }
                        .padding(horizontal = 18.dp, vertical = 8.dp)
                ) {
                    Text(
                        text = "Create",
                        color = Color.White,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }

            // Centered Live Frosted Folder Preview
            Box(
                modifier = Modifier.fillMaxWidth(),
                contentAlignment = Alignment.Center
            ) {
                FrostedGlassFolderCard(
                    name = folderName.ifBlank { "Preview" },
                    itemCount = 0,
                    stickerKey = selectedSticker,
                    glassTintKey = selectedThemeKey,
                    isPreviewOnly = true,
                    modifier = Modifier.width(146.dp)
                )
            }

            Spacer(modifier = Modifier.height(18.dp))

            // Extra-rounded pill `Folder name` text field
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp)
                    .height(52.dp)
                    .clip(BalloonShapes.PillInput)
                    .background(BalloonColors.SurfaceSheetInput)
                    .border(1.dp, BalloonColors.BorderHairline, BalloonShapes.PillInput)
                    .padding(horizontal = 18.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(modifier = Modifier.weight(1f)) {
                    if (folderName.isEmpty()) {
                        Text(
                            text = "Folder name",
                            color = BalloonColors.TextMuted,
                            fontSize = 15.sp
                        )
                    }
                    BasicTextField(
                        value = folderName,
                        onValueChange = { folderName = it },
                        singleLine = true,
                        textStyle = TextStyle(color = BalloonColors.TextPrimary, fontSize = 15.sp),
                        cursorBrush = SolidColor(BalloonColors.AccentBlue),
                        modifier = Modifier.fillMaxWidth()
                    )
                }
                if (folderName.isNotEmpty()) {
                    Icon(
                        imageVector = Icons.Outlined.Cancel,
                        contentDescription = "Clear",
                        tint = BalloonColors.TextMuted,
                        modifier = Modifier
                            .size(18.dp)
                            .clickable { folderName = "" }
                    )
                }
            }

            Spacer(modifier = Modifier.height(20.dp))

            // 1. Native Telegram-Style 2-Row Sticker Picker
            Text(
                text = "Sticker",
                color = BalloonColors.TextPrimary,
                fontSize = 14.sp,
                fontWeight = FontWeight.SemiBold,
                modifier = Modifier.padding(horizontal = 20.dp)
            )
            Spacer(modifier = Modifier.height(10.dp))

            // Row 1: Pack Selector Strip (40.dp squircle thumbnails, 10.dp gap, accent indicator bar underneath)
            LazyRow(
                contentPadding = PaddingValues(horizontal = 20.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                items(
                    items = stickerPacks,
                    key = { "pack_tab_${it.id}" },
                    contentType = { "pack_tab" }
                ) { pack ->
                    val isPackSelected = pack.id == activePack.id
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(40.dp)
                                .graphicsLayer()
                                .clip(RoundedCornerShape(12.dp))
                                .background(
                                    if (isPackSelected) Color(0xFF262830) else Color(0xFF191B21)
                                )
                                .border(
                                    width = 1.dp,
                                    color = if (isPackSelected) Color.White.copy(alpha = 0.16f) else Color.Transparent,
                                    shape = RoundedCornerShape(12.dp)
                                )
                                .clickable { activePackId = pack.id },
                            contentAlignment = Alignment.Center
                        ) {
                            if (pack.isBuiltInIconsPack) {
                                // Compact 2x2 icons grid badge for Built-in Icons pack
                                Column(
                                    verticalArrangement = Arrangement.spacedBy(2.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally
                                ) {
                                    Row(horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                                        MinimalGlyphIcon("terminal", tint = Color(0xFFD1D5DB), size = 11.dp)
                                        MinimalGlyphIcon("atom", tint = Color(0xFFD1D5DB), size = 11.dp)
                                    }
                                    Row(horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                                        MinimalGlyphIcon("star", tint = Color(0xFFD1D5DB), size = 11.dp)
                                        MinimalGlyphIcon("book", tint = Color(0xFFD1D5DB), size = 11.dp)
                                    }
                                }
                            } else {
                                StickerImage(
                                    stickerKey = pack.coverSticker.key,
                                    contentDescription = pack.title,
                                    modifier = Modifier.size(30.dp)
                                )
                            }
                        }

                        // Small accent indicator bar underneath active pack
                        Box(
                            modifier = Modifier
                                .width(18.dp)
                                .height(3.dp)
                                .clip(CircleShape)
                                .background(
                                    if (isPackSelected) activeTheme.accentColor else Color.Transparent
                                )
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(8.dp))

            // Row 2: Single Horizontal Sticker Strip (56.dp items, 12.dp gap, 2.dp circular theme accent ring)
            LazyRow(
                contentPadding = PaddingValues(horizontal = 20.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                items(
                    items = activePack.stickers,
                    key = { "sticker_item_${it.key}" },
                    contentType = { "sticker_item" }
                ) { sticker ->
                    val isSelected = selectedSticker == sticker.key
                    Box(
                        modifier = Modifier
                            .size(56.dp)
                            .graphicsLayer()
                            .clip(CircleShape)
                            .background(
                                if (isSelected) activeTheme.accentColor.copy(alpha = 0.14f)
                                else Color.Transparent
                            )
                            .then(
                                if (isSelected) {
                                    Modifier.border(
                                        width = 2.dp,
                                        color = activeTheme.accentColor,
                                        shape = CircleShape
                                    )
                                } else {
                                    Modifier
                                }
                            )
                            .clickable { selectedSticker = sticker.key }
                            .padding(5.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        StickerImage(
                            stickerKey = sticker.key,
                            modifier = Modifier.size(44.dp)
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(20.dp))

            // 2. Folder Theme (7 glossy translucent circular swatches, 40.dp, 12.dp gap)
            Text(
                text = "Folder Theme",
                color = BalloonColors.TextPrimary,
                fontSize = 14.sp,
                fontWeight = FontWeight.SemiBold,
                modifier = Modifier.padding(horizontal = 20.dp)
            )
            Spacer(modifier = Modifier.height(12.dp))

            LazyRow(
                contentPadding = PaddingValues(horizontal = 20.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                items(
                    items = FolderStyleCatalog.folderThemes,
                    key = { "folder_theme_${it.key}" },
                    contentType = { "theme_swatch" }
                ) { themeOpt ->
                    val isSelected = selectedThemeKey == themeOpt.key
                    val swatchBrush = remember(themeOpt.key) {
                        Brush.verticalGradient(listOf(themeOpt.swatchTop, themeOpt.swatchBottom))
                    }
                    val specularRim = remember {
                        Brush.verticalGradient(
                            listOf(
                                Color.White.copy(alpha = 0.55f),
                                Color.White.copy(alpha = 0.12f),
                                Color.White.copy(alpha = 0.25f)
                            )
                        )
                    }

                    Box(
                        modifier = Modifier
                            .size(44.dp)
                            .graphicsLayer()
                            .clip(CircleShape)
                            .then(
                                if (isSelected) {
                                    Modifier.border(
                                        width = 2.dp,
                                        color = themeOpt.accentColor.copy(alpha = 0.92f),
                                        shape = CircleShape
                                    )
                                } else {
                                    Modifier
                                }
                            )
                            .padding(3.dp)
                            .clip(CircleShape)
                            .background(swatchBrush)
                            .border(width = 1.dp, brush = specularRim, shape = CircleShape)
                            .clickable { selectedThemeKey = themeOpt.key },
                        contentAlignment = Alignment.Center
                    ) {
                        if (isSelected) {
                            Icon(
                                imageVector = Icons.Rounded.Check,
                                contentDescription = themeOpt.label,
                                tint = Color.White,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(22.dp))
        }
    }
}

/**
 * Screen 6: Three-Dots (`•••`) Context & Preprompt Anchored Popover
 * - Token Limit (Answer) slider (`2,048 / 8,192 tokens`)
 * - Persistent Context toggle (`ON/OFF`)
 * - Preprompt Scripts inner scrollable list
 * - ONLY a single `More...` button at the bottom (no adjacent `+ Add` button!)
 */
@Composable
fun ContextAndPrepromptPopover(
    chatContextTokensUsed: Long,
    maxOutputTokens: Int,
    persistentContext: Boolean,
    attachedFolderName: String?,
    preprompts: List<PrepromptEntity>,
    activePrepromptId: Long?,
    offset: IntOffset,
    onDismiss: () -> Unit,
    onTokenLimitChange: (Int) -> Unit,
    onPersistentContextChange: (Boolean) -> Unit,
    onSelectPreprompt: (Long) -> Unit,
    onMorePrepromptsClick: () -> Unit
) {
    val numberFormat = NumberFormat.getIntegerInstance(Locale.US)
    val contextLimit = 1_000_000L
    val clampedUsed = chatContextTokensUsed.coerceIn(0L, contextLimit)
    val usageFraction = (clampedUsed.toFloat() / contextLimit.toFloat()).coerceIn(0f, 1f)
    val percentLabel = when {
        clampedUsed == 0L -> "0%"
        usageFraction < 0.01f -> "<1%"
        else -> "${(usageFraction * 100f).roundToInt()}%"
    }
    val compactUsed = when {
        clampedUsed >= 1_000_000L -> String.format(Locale.US, "%.1fM", clampedUsed / 1_000_000.0)
        clampedUsed >= 1_000L -> String.format(Locale.US, "%.1fk", clampedUsed / 1_000.0)
        else -> numberFormat.format(clampedUsed)
    }

    Popup(
        alignment = Alignment.TopEnd,
        offset = offset,
        properties = PopupProperties(focusable = true),
        onDismissRequest = onDismiss
    ) {
        Column(
            modifier = Modifier
                .width(292.dp)
                .clip(BalloonShapes.AnchoredPopover)
                .background(BalloonColors.SurfacePopover)
                .border(1.dp, BalloonColors.BorderHairline, BalloonShapes.AnchoredPopover)
                .padding(vertical = 14.dp)
        ) {
            // 0. Per-Chat 1M Context Window Ring
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Box(
                    modifier = Modifier.size(44.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Canvas(modifier = Modifier.fillMaxSize()) {
                        val strokePx = 4.2.dp.toPx()
                        val sweep = if (clampedUsed > 0L) (usageFraction * 360f).coerceAtLeast(10f) else 0f
                        drawArc(
                            color = Color(0xFF252834),
                            startAngle = -90f,
                            sweepAngle = 360f,
                            useCenter = false,
                            style = Stroke(width = strokePx, cap = StrokeCap.Round)
                        )
                        if (sweep > 0f) {
                            drawArc(
                                brush = Brush.sweepGradient(
                                    colors = listOf(Color(0xFF3B82F6), Color(0xFFA855F7), Color(0xFF3B82F6))
                                ),
                                startAngle = -90f,
                                sweepAngle = sweep,
                                useCenter = false,
                                style = Stroke(width = strokePx, cap = StrokeCap.Round)
                            )
                        }
                    }
                    Text(
                        text = percentLabel,
                        color = Color.White,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                }

                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    Text(
                        text = "Chat Context Window",
                        color = BalloonColors.TextPrimary,
                        fontSize = 13.5.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                    Text(
                        text = "$compactUsed / 1M tokens",
                        color = Color(0xFF93C5FD),
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Medium
                    )
                    Text(
                        text = "Per-chat Gemini Helium memory",
                        color = BalloonColors.TextMuted,
                        fontSize = 11.sp
                    )
                }
            }

            HorizontalDivider(
                color = BalloonColors.DividerSubtle,
                modifier = Modifier.padding(vertical = 10.dp)
            )

            // 1. Token Limit (Answer)
            Column(modifier = Modifier.padding(horizontal = 16.dp)) {
                Text(
                    text = "Token Limit (Answer)",
                    color = BalloonColors.TextPrimary,
                    fontSize = 13.5.sp,
                    fontWeight = FontWeight.SemiBold
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = "${numberFormat.format(maxOutputTokens)} / 8,192 tokens",
                    color = BalloonColors.TextSecondary,
                    fontSize = 12.sp
                )
                Slider(
                    value = maxOutputTokens.toFloat(),
                    onValueChange = { raw ->
                        val snapped = ((raw / 256f).roundToInt() * 256).coerceIn(256, 8192)
                        onTokenLimitChange(snapped)
                    },
                    valueRange = 256f..8192f,
                    colors = SliderDefaults.colors(
                        thumbColor = Color.White,
                        activeTrackColor = BalloonColors.AccentBlue,
                        inactiveTrackColor = Color(0xFF282B34)
                    ),
                    modifier = Modifier.height(32.dp)
                )
            }

            HorizontalDivider(
                color = BalloonColors.DividerSubtle,
                modifier = Modifier.padding(vertical = 8.dp)
            )

            // 2. Persistent Context Toggle
            Column(modifier = Modifier.padding(horizontal = 16.dp)) {
                Text(
                    text = "Persistent Context",
                    color = BalloonColors.TextPrimary,
                    fontSize = 13.5.sp,
                    fontWeight = FontWeight.SemiBold
                )
                Spacer(modifier = Modifier.height(4.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Always include attached folder",
                            color = Color(0xFFD1D5DB),
                            fontSize = 12.sp
                        )
                        Text(
                            text = if (attachedFolderName != null) {
                                "Injects $attachedFolderName cards automatically"
                            } else {
                                "Tap header above to attach a folder"
                            },
                            color = BalloonColors.TextMuted,
                            fontSize = 11.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }

                    Switch(
                        checked = persistentContext,
                        onCheckedChange = onPersistentContextChange,
                        colors = SwitchDefaults.colors(
                            checkedThumbColor = Color.White,
                            checkedTrackColor = BalloonColors.AccentBlue,
                            uncheckedThumbColor = BalloonColors.TextSecondary,
                            uncheckedTrackColor = Color(0xFF282A33),
                            uncheckedBorderColor = Color.Transparent
                        )
                    )
                }
            }

            HorizontalDivider(
                color = BalloonColors.DividerSubtle,
                modifier = Modifier.padding(vertical = 8.dp)
            )

            // 3. Preprompt Scripts (Inner Scrollable List)
            Text(
                text = "Preprompt Scripts",
                color = BalloonColors.TextPrimary,
                fontSize = 13.5.sp,
                fontWeight = FontWeight.SemiBold,
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp)
            )

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 198.dp)
                    .verticalScroll(rememberScrollState())
            ) {
                preprompts.forEach { preprompt ->
                    val isActive = preprompt.id == activePrepromptId
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { onSelectPreprompt(preprompt.id) }
                            .padding(horizontal = 16.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        MinimalGlyphIcon(
                            iconKey = preprompt.iconKey,
                            tint = if (isActive) BalloonColors.AccentBlueLight else BalloonColors.TextSecondary,
                            size = 16.dp
                        )
                        Text(
                            text = preprompt.title,
                            color = if (isActive) Color.White else Color(0xFFD1D5DB),
                            fontSize = 13.sp,
                            fontWeight = if (isActive) FontWeight.SemiBold else FontWeight.Normal,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f)
                        )
                        if (isActive) {
                            Icon(
                                imageVector = Icons.Outlined.Check,
                                contentDescription = "Active",
                                tint = BalloonColors.AccentBlueLight,
                                modifier = Modifier.size(16.dp)
                            )
                        }
                    }
                }
            }

            HorizontalDivider(
                color = BalloonColors.DividerSubtle,
                modifier = Modifier.padding(top = 6.dp, bottom = 8.dp)
            )

            // Bottom: ONLY a single `More...` button (no adjacent + Add button)
            Text(
                text = "More...",
                color = BalloonColors.AccentBlueLight,
                fontSize = 13.sp,
                fontWeight = FontWeight.Medium,
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { onMorePrepromptsClick() }
                    .padding(horizontal = 16.dp, vertical = 4.dp)
            )
        }
    }
}

/**
 * Screen 7A: Preprompts Selection Modal Sheet (opened via `More...`)
 * Full extra-rounded modal sheet over dimmed chat (NO `Ask Gemini` bar visible),
 * circular `+` button in upper right, full scrollable list of preprompts + blue checkmark on active.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PrepromptsSelectionModalSheet(
    preprompts: List<PrepromptEntity>,
    activePrepromptId: Long?,
    onDismiss: () -> Unit,
    onSelectPreprompt: (Long) -> Unit,
    onOpenCreatePreprompt: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        shape = BalloonShapes.BottomSheet,
        containerColor = BalloonColors.SurfaceDark,
        scrimColor = Color.Black.copy(alpha = 0.80f),
        dragHandle = { SheetDragHandle() }
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(max = 640.dp)
                .navigationBarsPadding()
                .padding(horizontal = 18.dp)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 14.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Preprompts",
                    color = BalloonColors.TextPrimary,
                    fontSize = 21.sp,
                    fontWeight = FontWeight.Bold
                )

                // Circular `+` button in upper right
                Box(
                    modifier = Modifier
                        .size(34.dp)
                        .clip(CircleShape)
                        .background(BalloonColors.SurfaceButtonSubtle)
                        .border(1.dp, BalloonColors.BorderHairline, CircleShape)
                        .clickable { onOpenCreatePreprompt() },
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Add,
                        contentDescription = "Create new preprompt",
                        tint = BalloonColors.TextPrimary,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }

            LazyColumn(
                contentPadding = PaddingValues(bottom = 24.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                items(
                    items = preprompts,
                    key = { "sheet_preprompt_${it.id}" },
                    contentType = { "preprompt_card" }
                ) { preprompt ->
                    val isActive = preprompt.id == activePrepromptId
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(BalloonShapes.PrepromptRow)
                            .background(Color(0xFF181920))
                            .border(
                                width = 1.dp,
                                color = if (isActive) BalloonColors.AccentBlue.copy(alpha = 0.65f)
                                else BalloonColors.BorderHairline,
                                shape = BalloonShapes.PrepromptRow
                            )
                            .clickable {
                                onSelectPreprompt(preprompt.id)
                                onDismiss()
                            }
                            .padding(horizontal = 14.dp, vertical = 13.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        MinimalGlyphIcon(
                            iconKey = preprompt.iconKey,
                            tint = if (isActive) BalloonColors.AccentBlueLight else BalloonColors.TextSecondary,
                            size = 20.dp
                        )

                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(2.dp)
                        ) {
                            Text(
                                text = preprompt.title,
                                color = BalloonColors.TextPrimary,
                                fontSize = 14.5.sp,
                                fontWeight = FontWeight.SemiBold
                            )
                            Text(
                                text = preprompt.subtitle.ifBlank {
                                    preprompt.systemScript.lineSequence().firstOrNull().orEmpty()
                                },
                                color = BalloonColors.TextSecondary,
                                fontSize = 12.sp,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis,
                                lineHeight = 16.sp
                            )
                        }

                        if (isActive) {
                            Box(
                                modifier = Modifier
                                    .size(20.dp)
                                    .clip(CircleShape)
                                    .background(BalloonColors.AccentBlue),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.Check,
                                    contentDescription = "Active",
                                    tint = Color.White,
                                    modifier = Modifier.size(13.dp)
                                )
                            }
                        } else {
                            Icon(
                                imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                                contentDescription = null,
                                tint = BalloonColors.TextMuted,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                }

                // Bottom `+ Add custom prompt` row matching reference screenshot
                item(key = "add_custom_preprompt_footer") {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(BalloonShapes.PrepromptRow)
                            .background(Color(0xFF15161C))
                            .border(1.dp, BalloonColors.BorderHairline, BalloonShapes.PrepromptRow)
                            .clickable { onOpenCreatePreprompt() }
                            .padding(horizontal = 14.dp, vertical = 13.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Add,
                            contentDescription = null,
                            tint = BalloonColors.TextSecondary,
                            modifier = Modifier.size(20.dp)
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Add custom prompt",
                                color = BalloonColors.TextPrimary,
                                fontSize = 14.5.sp,
                                fontWeight = FontWeight.SemiBold
                            )
                            Text(
                                text = "More options...",
                                color = BalloonColors.TextMuted,
                                fontSize = 12.sp
                            )
                        }
                    }
                }
            }
        }
    }
}

/**
 * Screen 7B: Create New Preprompt Modal Sheet (opened via `+`)
 * Top bar: `Cancel` (left), `New Preprompt` (center), blue pill `Save` (right).
 * Extra-rounded `Prompt title` pill field, horizontal `Select Icon` row,
 * extra-rounded multi-line `System prompt / script` text area, and `Set as default for this chat` toggle.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CreatePrepromptModalSheet(
    onDismiss: () -> Unit,
    onSave: (title: String, iconKey: String, systemScript: String, setForChat: Boolean) -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var title by rememberSaveable { mutableStateOf("") }
    var selectedIcon by rememberSaveable { mutableStateOf("atom") }
    var systemScript by rememberSaveable { mutableStateOf("") }
    var setAsDefaultForChat by rememberSaveable { mutableStateOf(true) }

    val canSave = title.isNotBlank() && systemScript.isNotBlank()

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        shape = BalloonShapes.BottomSheet,
        containerColor = BalloonColors.SurfaceDark,
        scrimColor = Color.Black.copy(alpha = 0.78f),
        dragHandle = { SheetDragHandle() }
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .imePadding()
                .padding(horizontal = 20.dp, vertical = 6.dp)
                .verticalScroll(rememberScrollState())
        ) {
            // Top bar: Cancel | New Preprompt | Save (blue pill)
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 18.dp)
            ) {
                Text(
                    text = "Cancel",
                    color = BalloonColors.TextSecondary,
                    fontSize = 15.sp,
                    modifier = Modifier
                        .align(Alignment.CenterStart)
                        .clickable { onDismiss() }
                        .padding(vertical = 6.dp)
                )

                Text(
                    text = "New Preprompt",
                    color = BalloonColors.TextPrimary,
                    fontSize = 16.sp,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.align(Alignment.Center)
                )

                Box(
                    modifier = Modifier
                        .align(Alignment.CenterEnd)
                        .clip(CircleShape)
                        .background(
                            if (canSave) BalloonColors.AccentBlue
                            else BalloonColors.AccentBlue.copy(alpha = 0.42f)
                        )
                        .clickable(enabled = canSave) {
                            onSave(title.trim(), selectedIcon, systemScript.trim(), setAsDefaultForChat)
                        }
                        .padding(horizontal = 18.dp, vertical = 7.dp)
                ) {
                    Text(
                        text = "Save",
                        color = Color.White,
                        fontSize = 13.5.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }

            // 1. Prompt title (extra-rounded pill)
            Text(
                text = "Prompt title",
                color = BalloonColors.TextSecondary,
                fontSize = 13.sp,
                fontWeight = FontWeight.Medium
            )
            Spacer(modifier = Modifier.height(8.dp))
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(50.dp)
                    .clip(BalloonShapes.PillInput)
                    .background(BalloonColors.SurfaceSheetInput)
                    .border(1.dp, BalloonColors.BorderHairline, BalloonShapes.PillInput)
                    .padding(horizontal = 18.dp),
                contentAlignment = Alignment.CenterStart
            ) {
                if (title.isEmpty()) {
                    Text(
                        text = "Physics Tutor",
                        color = BalloonColors.TextMuted,
                        fontSize = 14.5.sp
                    )
                }
                BasicTextField(
                    value = title,
                    onValueChange = { title = it },
                    singleLine = true,
                    textStyle = TextStyle(color = BalloonColors.TextPrimary, fontSize = 14.5.sp),
                    cursorBrush = SolidColor(BalloonColors.AccentBlue),
                    modifier = Modifier.fillMaxWidth()
                )
            }

            Spacer(modifier = Modifier.height(18.dp))

            // 2. Select Icon row
            Text(
                text = "Select Icon",
                color = BalloonColors.TextSecondary,
                fontSize = 13.sp,
                fontWeight = FontWeight.Medium
            )
            Spacer(modifier = Modifier.height(8.dp))
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                FolderStyleCatalog.prepromptIcons.forEach { iconOpt ->
                    val isSelected = selectedIcon == iconOpt.key
                    Box(
                        modifier = Modifier
                            .size(40.dp)
                            .clip(BalloonShapes.SwatchSquare)
                            .background(
                                if (isSelected) BalloonColors.AccentBlue.copy(alpha = 0.16f)
                                else BalloonColors.SurfaceSheetInput
                            )
                            .border(
                                width = if (isSelected) 1.6.dp else 1.dp,
                                color = if (isSelected) BalloonColors.AccentBlue else BalloonColors.BorderHairline,
                                shape = BalloonShapes.SwatchSquare
                            )
                            .clickable { selectedIcon = iconOpt.key },
                        contentAlignment = Alignment.Center
                    ) {
                        MinimalGlyphIcon(
                            iconKey = iconOpt.key,
                            tint = if (isSelected) BalloonColors.AccentBlueLight else BalloonColors.TextSecondary,
                            size = 19.dp
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(18.dp))

            // 3. System prompt / script (extra-rounded multi-line text area)
            Text(
                text = "System prompt / script",
                color = BalloonColors.TextSecondary,
                fontSize = 13.sp,
                fontWeight = FontWeight.Medium
            )
            Spacer(modifier = Modifier.height(8.dp))
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 136.dp, max = 220.dp)
                    .clip(RoundedCornerShape(24.dp))
                    .background(BalloonColors.SurfaceSheetInput)
                    .border(1.dp, BalloonColors.BorderHairline, RoundedCornerShape(24.dp))
                    .padding(16.dp)
            ) {
                if (systemScript.isEmpty()) {
                    Text(
                        text = "Always break down physics problems into given variables, relevant laws in LaTeX, step-by-step derivation, and final sanity check.",
                        color = BalloonColors.TextMuted,
                        fontSize = 14.sp,
                        lineHeight = 20.sp
                    )
                }
                BasicTextField(
                    value = systemScript,
                    onValueChange = { systemScript = it },
                    textStyle = TextStyle(
                        color = BalloonColors.TextPrimary,
                        fontSize = 14.sp,
                        lineHeight = 20.sp
                    ),
                    cursorBrush = SolidColor(BalloonColors.AccentBlue),
                    modifier = Modifier.fillMaxWidth()
                )
            }

            Spacer(modifier = Modifier.height(16.dp))

            // 4. Set as default for this chat toggle row
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(24.dp))
                    .background(BalloonColors.SurfaceSheetInput)
                    .border(1.dp, BalloonColors.BorderHairline, RoundedCornerShape(24.dp))
                    .padding(horizontal = 18.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = "Set as default for this chat",
                    color = BalloonColors.TextPrimary,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Medium
                )
                Switch(
                    checked = setAsDefaultForChat,
                    onCheckedChange = { setAsDefaultForChat = it },
                    colors = SwitchDefaults.colors(
                        checkedThumbColor = Color.White,
                        checkedTrackColor = BalloonColors.AccentBlue,
                        uncheckedThumbColor = BalloonColors.TextSecondary,
                        uncheckedTrackColor = Color(0xFF282A33),
                        uncheckedBorderColor = Color.Transparent
                    )
                )
            }

            Spacer(modifier = Modifier.height(22.dp))
        }
    }
}

@Composable
private fun SheetDragHandle() {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 10.dp, bottom = 6.dp),
        contentAlignment = Alignment.Center
    ) {
        Box(
            modifier = Modifier
                .width(38.dp)
                .height(4.dp)
                .clip(CircleShape)
                .background(Color(0xFF343741))
        )
    }
}
