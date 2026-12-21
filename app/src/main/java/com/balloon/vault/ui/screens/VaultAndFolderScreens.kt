package com.balloon.vault.ui.screens

import android.graphics.BitmapFactory
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.animateContentSize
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
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.outlined.ChatBubbleOutline
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.KeyboardArrowDown
import androidx.compose.material.icons.outlined.Menu
import androidx.compose.material.icons.outlined.MoreVert
import androidx.compose.material.icons.outlined.OpenInBrowser
import androidx.compose.material.icons.outlined.Palette
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import coil.compose.AsyncImage
import coil.request.ImageRequest
import java.io.File
import kotlinx.coroutines.launch
import kotlin.math.roundToInt
import com.balloon.vault.data.local.SavedCardWithChat
import com.balloon.vault.ui.components.AmbientThemeBackground
import com.balloon.vault.ui.components.BalloonBrandIcon
import com.balloon.vault.ui.components.FolderStyleCatalog
import com.balloon.vault.ui.components.FolderTheme
import com.balloon.vault.ui.components.FrostedGlassFolderCard
import com.balloon.vault.ui.components.LatexMathView
import com.balloon.vault.ui.components.MiniFrostedFolderIcon
import com.balloon.vault.ui.components.openInChromeCustomTab
import com.balloon.vault.ui.theme.BalloonColors
import com.balloon.vault.ui.theme.BalloonShapes
import com.balloon.vault.ui.viewmodel.VaultViewModel

/**
 * Gemini-style Vault / Categories + Recent Chats Sidebar Panel!
 * Accessible via touch-drag from the Active Chat screen or tapping `≡`.
 * - NO extra invented nested drawer!
 * - NO redundant top-right Account/Profile button (only bottom-left Settings gear opens Settings!).
 */
@Composable
fun VaultSidebarPanel(
    viewModel: VaultViewModel,
    onCloseSidebar: () -> Unit,
    onOpenFolder: (Long) -> Unit,
    onSelectChat: (chatId: Long, scrollToMessageId: Long?) -> Unit,
    onStartNewChat: (attachedFolderId: Long?) -> Unit,
    onOpenSettings: () -> Unit
) {
    val folders by viewModel.foldersWithCounts.collectAsState()
    val recentChats by viewModel.recentChats.collectAsState()
    val isExpanded by viewModel.isCategoriesExpanded.collectAsState()
    val searchQuery by viewModel.searchQuery.collectAsState()
    val searchChats by viewModel.searchChatsResult.collectAsState()
    val searchCards by viewModel.searchCardsResult.collectAsState()

    var isSearchBarVisible by rememberSaveable { mutableStateOf(false) }
    var showCreateFolderSheet by rememberSaveable { mutableStateOf(false) }

    val chevronRotation by animateFloatAsState(
        targetValue = if (isExpanded) 90f else 0f,
        animationSpec = tween(durationMillis = 220, easing = FastOutSlowInEasing),
        label = "categories_chevron_rotation"
    )

    val displayedFolders = remember(folders, isExpanded) {
        if (isExpanded) folders else folders.take(4)
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(BalloonColors.OledBlack)
            .statusBarsPadding()
            .navigationBarsPadding()
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            // Top Bar: Hamburger (`≡` closes sidebar back to chat), centered 3D Balloon + "Balloon", right Search ONLY (no Account icon!)
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(56.dp)
                    .padding(horizontal = 12.dp)
            ) {
                IconButton(
                    onClick = onCloseSidebar,
                    modifier = Modifier.align(Alignment.CenterStart)
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Menu,
                        contentDescription = "Return to Chat",
                        tint = BalloonColors.TextPrimary,
                        modifier = Modifier.size(23.dp)
                    )
                }

                Row(
                    modifier = Modifier.align(Alignment.Center),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(7.dp)
                ) {
                    BalloonBrandIcon(size = 22.dp)
                    Text(
                        text = "Balloon",
                        color = BalloonColors.TextPrimary,
                        fontSize = 18.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                }

                IconButton(
                    onClick = {
                        isSearchBarVisible = !isSearchBarVisible
                        if (!isSearchBarVisible) viewModel.updateSearchQuery("")
                    },
                    modifier = Modifier.align(Alignment.CenterEnd)
                ) {
                    Icon(
                        imageVector = if (isSearchBarVisible) Icons.Outlined.Close else Icons.Outlined.Search,
                        contentDescription = "Search vault",
                        tint = BalloonColors.TextSecondary,
                        modifier = Modifier.size(22.dp)
                    )
                }
            }

            HorizontalDivider(color = BalloonColors.DividerSubtle, thickness = 1.dp)

            AnimatedVisibility(visible = isSearchBarVisible) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 18.dp, vertical = 10.dp)
                        .height(48.dp)
                        .clip(BalloonShapes.PillInput)
                        .background(BalloonColors.SurfaceInput)
                        .border(1.dp, BalloonColors.BorderHairline, BalloonShapes.PillInput)
                        .padding(horizontal = 16.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Search,
                        contentDescription = null,
                        tint = BalloonColors.TextSecondary,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(10.dp))
                    Box(modifier = Modifier.weight(1f)) {
                        if (searchQuery.isEmpty()) {
                            Text(
                                text = "Search folders, formulas, or chats...",
                                color = BalloonColors.TextMuted,
                                fontSize = 14.sp
                            )
                        }
                        BasicTextField(
                            value = searchQuery,
                            onValueChange = viewModel::updateSearchQuery,
                            singleLine = true,
                            textStyle = TextStyle(color = BalloonColors.TextPrimary, fontSize = 14.sp),
                            cursorBrush = SolidColor(BalloonColors.AccentBlue),
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                    if (searchQuery.isNotEmpty()) {
                        Icon(
                            imageVector = Icons.Outlined.Close,
                            contentDescription = "Clear search",
                            tint = BalloonColors.TextSecondary,
                            modifier = Modifier
                                .size(18.dp)
                                .clickable { viewModel.updateSearchQuery("") }
                        )
                    }
                }
            }

            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(
                    start = 18.dp,
                    end = 18.dp,
                    top = 16.dp,
                    bottom = 96.dp
                )
            ) {
                if (isSearchBarVisible && searchQuery.isNotBlank()) {
                    item(key = "search_results_header", contentType = "header") {
                        Text(
                            text = "Search Results",
                            color = BalloonColors.TextPrimary,
                            fontSize = 16.sp,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.padding(bottom = 10.dp)
                        )
                    }
                    items(
                        items = searchCards,
                        key = { "search_card_${it.card.id}" },
                        contentType = { "search_card" }
                    ) { item ->
                        SavedListRow(
                            item = item,
                            onClick = {
                                onSelectChat(item.card.sourceChatId, item.card.sourceMessageId)
                            }
                        )
                        HorizontalDivider(color = BalloonColors.DividerSubtle, thickness = 1.dp)
                    }
                    items(
                        items = searchChats,
                        key = { "search_chat_${it.id}" },
                        contentType = { "recent_chat" }
                    ) { chat ->
                        Text(
                            text = chat.title,
                            color = BalloonColors.TextPrimary,
                            fontSize = 15.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { onSelectChat(chat.id, null) }
                                .padding(vertical = 15.dp)
                        )
                        HorizontalDivider(color = BalloonColors.DividerSubtle, thickness = 1.dp)
                    }
                } else {
                    // Categories Section Header
                    item(key = "categories_header", contentType = "header") {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .clickable { viewModel.toggleCategoriesExpanded() }
                                .padding(vertical = 4.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                Text(
                                    text = "Categories",
                                    color = BalloonColors.TextPrimary,
                                    fontSize = 21.sp,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    text = "Your inflated knowledge folders",
                                    color = BalloonColors.TextSecondary,
                                    fontSize = 13.sp
                                )
                            }

                            Icon(
                                imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                                contentDescription = if (isExpanded) "Collapse categories" else "Expand categories",
                                tint = BalloonColors.TextSecondary,
                                modifier = Modifier
                                    .size(22.dp)
                                    .rotate(chevronRotation)
                            )
                        }

                        Spacer(modifier = Modifier.height(14.dp))
                    }

                    // Collapsible 2x2 Frosted-Glass Sticker Folder Grid (or clean empty-vault CTA)
                    item(key = "categories_grid", contentType = "folder_grid") {
                        if (displayedFolders.isEmpty()) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .graphicsLayer()
                                    .clip(RoundedCornerShape(22.dp))
                                    .background(LiquidGlassPillFill)
                                    .border(1.dp, LiquidGlassPillRim, RoundedCornerShape(22.dp))
                                    .clickable { showCreateFolderSheet = true }
                                    .padding(horizontal = 20.dp, vertical = 22.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = "+ Create your first folder",
                                    color = BalloonColors.TextSecondary,
                                    fontSize = 14.5.sp,
                                    fontWeight = FontWeight.Medium
                                )
                            }
                        } else {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .animateContentSize(
                                        animationSpec = spring(
                                            dampingRatio = Spring.DampingRatioNoBouncy,
                                            stiffness = Spring.StiffnessMediumLow
                                        )
                                    ),
                                verticalArrangement = Arrangement.spacedBy(14.dp)
                            ) {
                                val rows = displayedFolders.chunked(2)
                                rows.forEach { rowItems ->
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.spacedBy(14.dp)
                                    ) {
                                        rowItems.forEach { folderWithCount ->
                                            FrostedGlassFolderCard(
                                                name = folderWithCount.folder.name,
                                                itemCount = folderWithCount.itemCount,
                                                stickerKey = folderWithCount.folder.stickerKey,
                                                cardThemeKey = folderWithCount.folder.cardThemeKey,
                                                glassTintKey = folderWithCount.folder.glassTintKey,
                                                modifier = Modifier.weight(1f),
                                                onClick = { onOpenFolder(folderWithCount.folder.id) },
                                                onLongClick = { onStartNewChat(folderWithCount.folder.id) }
                                            )
                                        }
                                        if (rowItems.size == 1) {
                                            Spacer(modifier = Modifier.weight(1f))
                                        }
                                    }
                                }
                            }
                        }

                        Spacer(modifier = Modifier.height(26.dp))
                    }

                    // Recent Chats Section
                    item(key = "recent_chats_header", contentType = "header") {
                        Text(
                            text = "Recent Chats",
                            color = BalloonColors.TextPrimary,
                            fontSize = 16.sp,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.padding(bottom = 6.dp)
                        )
                    }

                    items(
                        items = recentChats,
                        key = { "recent_chat_${it.id}" },
                        contentType = { "recent_chat" }
                    ) { chat ->
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { onSelectChat(chat.id, null) }
                        ) {
                            Text(
                                text = chat.title,
                                color = Color(0xFFE5E7EB),
                                fontSize = 15.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.padding(vertical = 15.dp)
                            )
                            HorizontalDivider(
                                color = BalloonColors.DividerSubtle,
                                thickness = 1.dp
                            )
                        }
                    }
                }
            }
        }

        // Bottom OLED Black Fade Scrim so scrolling Recent Chats never clashes with bottom controls
        Box(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .height(92.dp)
                .background(
                    Brush.verticalGradient(
                        colors = listOf(
                            Color.Transparent,
                            Color(0xD9000000),
                            Color(0xFF000000)
                        )
                    )
                )
        )

        // Bottom-left Dark Liquid Glass Settings Button (clearly visible over scrolling text!)
        Box(
            modifier = Modifier
                .align(Alignment.BottomStart)
                .padding(start = 18.dp, bottom = 16.dp)
                .size(48.dp)
                .graphicsLayer()
                .clip(androidx.compose.foundation.shape.CircleShape)
                .background(
                    Brush.verticalGradient(
                        colors = listOf(Color(0xD920222C), Color(0xEC111218))
                    )
                )
                .border(
                    width = 1.dp,
                    brush = Brush.verticalGradient(
                        colors = listOf(
                            Color.White.copy(alpha = 0.28f),
                            Color.White.copy(alpha = 0.08f),
                            Color.White.copy(alpha = 0.16f)
                        )
                    ),
                    shape = androidx.compose.foundation.shape.CircleShape
                )
                .clickable { onOpenSettings() },
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = Icons.Outlined.Settings,
                contentDescription = "Settings",
                tint = Color(0xFFE5E7EB),
                modifier = Modifier.size(22.dp)
            )
        }

        // Bottom-right Floating Blue Liquid Glass Pill "Chat" Button
        Box(
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(end = 18.dp, bottom = 16.dp)
                .height(48.dp)
                .graphicsLayer()
                .clip(BalloonShapes.PillInput)
                .background(
                    Brush.verticalGradient(
                        colors = listOf(Color(0xE04F94FF), Color(0xE82563EB), Color(0xF01D4ED8))
                    )
                )
                .background(
                    Brush.verticalGradient(
                        colors = listOf(
                            Color.White.copy(alpha = 0.24f),
                            Color.Transparent
                        )
                    )
                )
                .border(
                    width = 1.dp,
                    brush = Brush.verticalGradient(
                        colors = listOf(
                            Color.White.copy(alpha = 0.54f),
                            Color(0xFF93C5FD).copy(alpha = 0.20f),
                            Color.White.copy(alpha = 0.24f)
                        )
                    ),
                    shape = BalloonShapes.PillInput
                )
                .clickable { onStartNewChat(null) }
                .padding(horizontal = 20.dp),
            contentAlignment = Alignment.Center
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(
                    imageVector = Icons.Outlined.ChatBubbleOutline,
                    contentDescription = null,
                    tint = Color.White,
                    modifier = Modifier.size(18.dp)
                )
                Text(
                    text = "Chat",
                    color = Color.White,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.SemiBold
                )
            }
        }
    }

    if (showCreateFolderSheet) {
        CreateFolderModalSheet(
            onDismiss = { showCreateFolderSheet = false },
            onCreate = { name, sticker, folderTheme ->
                showCreateFolderSheet = false
                viewModel.createFolder(name, sticker, folderTheme, folderTheme)
            }
        )
    }
}

/**
 * Screen 3: Adaptive Folder Contents View
 * - Interactive horizontal touch-drag (swipe right) anywhere on screen to slide back to Vault sidebar.
 * - Non-formula folders: Full-pill dark Liquid Glass capsules on pure OLED black (`#000000`),
 *   no leading chat icon, no flat horizontal dividers, 2-mode conditional content (Quote-Only vs Topic-Selected).
 * - Formula-only folders: Clean 2-column native LaTeX grid.
 */
@Composable
fun FolderContentsScreen(
    folderId: Long,
    viewModel: VaultViewModel,
    onBack: () -> Unit,
    onOpenFolderDetails: () -> Unit,
    onOpenSourceChat: (chatId: Long, sourceMessageId: Long?, highlightSnippet: String?) -> Unit
) {
    val folder by remember(folderId) { viewModel.observeFolder(folderId) }.collectAsState(initial = null)
    val savedCards by remember(folderId) { viewModel.observeFolderCards(folderId) }.collectAsState(initial = emptyList())
    val pendingFocusSearch by viewModel.pendingFocusFolderSearch.collectAsState()

    val folderTheme = remember(folder?.glassTintKey) {
        FolderTheme.fromKey(folder?.glassTintKey)
    }

    var isSearchOpen by rememberSaveable { mutableStateOf(false) }
    var filterQuery by rememberSaveable { mutableStateOf("") }
    var activeClipDetail by remember { mutableStateOf<SavedCardWithChat?>(null) }

    LaunchedEffect(pendingFocusSearch) {
        if (pendingFocusSearch) {
            isSearchOpen = true
            viewModel.consumeFocusFolderSearch()
        }
    }

    val filteredCards = remember(savedCards, filterQuery) {
        if (filterQuery.isBlank()) {
            savedCards
        } else {
            val q = filterQuery.trim().lowercase()
            savedCards.filter {
                it.card.content.lowercase().contains(q) ||
                    it.card.title.lowercase().contains(q) ||
                    it.chatTitle.orEmpty().lowercase().contains(q)
            }
        }
    }

    val isFormulaGrid = folder?.layoutType == "formula_grid"
    val scope = rememberCoroutineScope()
    val density = LocalDensity.current
    val dragOffsetPx = remember { Animatable(0f) }

    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .background(BalloonColors.OledBlack)
    ) {
        val screenWidthPx = with(density) { maxWidth.toPx() }.coerceAtLeast(1f)
        val dragState = rememberDraggableState { delta ->
            // Gentle damped pull feedback (no black void exposed!)
            val next = (dragOffsetPx.value + delta * 0.42f).coerceIn(0f, screenWidthPx * 0.24f)
            scope.launch { dragOffsetPx.snapTo(next) }
        }

        AmbientThemeBackground(
            theme = folderTheme,
            topAlpha = 0.18f,
            bottomAlpha = 0.22f,
            modifier = Modifier
                .fillMaxSize()
                .offset { IntOffset(dragOffsetPx.value.roundToInt(), 0) }
                .draggable(
                    state = dragState,
                    orientation = Orientation.Horizontal,
                    onDragStopped = { velocity ->
                        if (velocity > 550f || dragOffsetPx.value > screenWidthPx * 0.11f) {
                            // Pop immediately so NavHost slides smoothly over Vault sidebar with ZERO black flash!
                            onBack()
                        } else {
                            scope.launch {
                                dragOffsetPx.animateTo(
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
        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
        ) {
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

                // Clickable header title (`[mini folder icon] <folder name> ⌄`) opens Telegram-style Folder Description Page!
                Row(
                    modifier = Modifier
                        .align(Alignment.Center)
                        .clip(RoundedCornerShape(14.dp))
                        .clickable { onOpenFolderDetails() }
                        .padding(horizontal = 10.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    MiniFrostedFolderIcon(
                        stickerKey = folder?.stickerKey ?: "terminal",
                        glassTintKey = folder?.glassTintKey ?: "smoke",
                        width = 28.dp,
                        height = 22.dp
                    )
                    Text(
                        text = folder?.name ?: "Folder",
                        color = BalloonColors.TextPrimary,
                        fontSize = 18.sp,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Icon(
                        imageVector = Icons.Outlined.KeyboardArrowDown,
                        contentDescription = "Folder details",
                        tint = BalloonColors.TextSecondary,
                        modifier = Modifier.size(18.dp)
                    )
                }

                IconButton(
                    onClick = {
                        isSearchOpen = !isSearchOpen
                        if (!isSearchOpen) filterQuery = ""
                    },
                    modifier = Modifier.align(Alignment.CenterEnd)
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Search,
                        contentDescription = "Filter folder items",
                        tint = BalloonColors.TextSecondary,
                        modifier = Modifier.size(22.dp)
                    )
                }
            }

            HorizontalDivider(color = BalloonColors.DividerSubtle, thickness = 1.dp)

            AnimatedVisibility(visible = isSearchOpen) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 10.dp)
                        .height(46.dp)
                        .clip(BalloonShapes.PillInput)
                        .background(BalloonColors.SurfaceInput)
                        .border(1.dp, BalloonColors.BorderHairline, BalloonShapes.PillInput)
                        .padding(horizontal = 16.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Search,
                        contentDescription = null,
                        tint = BalloonColors.TextSecondary,
                        modifier = Modifier.size(17.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Box(modifier = Modifier.weight(1f)) {
                        if (filterQuery.isEmpty()) {
                            Text(
                                text = "Filter inside ${folder?.name ?: "folder"}...",
                                color = BalloonColors.TextMuted,
                                fontSize = 13.5.sp
                            )
                        }
                        BasicTextField(
                            value = filterQuery,
                            onValueChange = { filterQuery = it },
                            singleLine = true,
                            textStyle = TextStyle(color = BalloonColors.TextPrimary, fontSize = 14.sp),
                            cursorBrush = SolidColor(BalloonColors.AccentBlue),
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                    if (filterQuery.isNotEmpty()) {
                        Icon(
                            imageVector = Icons.Outlined.Close,
                            contentDescription = "Clear",
                            tint = BalloonColors.TextSecondary,
                            modifier = Modifier
                                .size(17.dp)
                                .clickable { filterQuery = "" }
                        )
                    }
                }
            }

            // Pluralization fix: "1 item saved" vs "$count items saved"
            val itemWord = if (filteredCards.size == 1) "item" else "items"
            val countText = if (isFormulaGrid) {
                "${filteredCards.size} $itemWord saved • Formulas"
            } else {
                "${filteredCards.size} $itemWord saved"
            }
            Text(
                text = countText,
                color = BalloonColors.TextSecondary,
                fontSize = 13.sp,
                modifier = Modifier.padding(horizontal = 18.dp, vertical = 14.dp)
            )

            if (isFormulaGrid) {
                LazyVerticalGrid(
                    columns = GridCells.Fixed(2),
                    contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 28.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                    modifier = Modifier.fillMaxSize()
                ) {
                    items(
                        items = filteredCards,
                        key = { "formula_card_${it.card.id}" },
                        contentType = { "formula_card" }
                    ) { item ->
                        FormulaGridCard(
                            latex = item.card.content,
                            theme = folderTheme,
                            onClick = {
                                onOpenSourceChat(item.card.sourceChatId, item.card.sourceMessageId, item.card.content)
                            }
                        )
                    }
                }
            } else {
                LazyColumn(
                    contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 28.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp),
                    modifier = Modifier.fillMaxSize()
                ) {
                    items(
                        items = filteredCards,
                        key = { "saved_row_${it.card.id}" },
                        contentType = {
                            if (!it.card.imagePath.isNullOrBlank()) "saved_clip_card" else "saved_liquid_pill"
                        }
                    ) { item ->
                        SavedListRow(
                            item = item,
                            theme = folderTheme,
                            onClick = {
                                if (!item.card.imagePath.isNullOrBlank()) {
                                    activeClipDetail = item
                                } else {
                                    onOpenSourceChat(
                                        item.card.sourceChatId,
                                        item.card.sourceMessageId,
                                        item.card.content
                                    )
                                }
                            }
                        )
                    }
                }
            }
        }
        }
    }

    activeClipDetail?.let { clipItem ->
        ClipDetailDialog(
            item = clipItem,
            onDismiss = { activeClipDetail = null },
            onJumpToSourceChat = {
                val targetChatId = clipItem.card.sourceChatId
                val targetMsgId = clipItem.card.sourceMessageId
                val needle = clipItem.card.title.ifBlank { clipItem.card.content }
                activeClipDetail = null
                if (targetChatId > 0L) {
                    onOpenSourceChat(targetChatId, targetMsgId, needle)
                }
            }
        )
    }
}

@Composable
private fun FormulaGridCard(
    latex: String,
    theme: FolderTheme = FolderTheme.Smoke,
    onClick: () -> Unit
) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .aspectRatio(1.06f)
            .graphicsLayer()
            .clip(BalloonShapes.FormulaCard)
            .background(theme.cardFillBrush)
            .border(1.dp, theme.rimBrush, BalloonShapes.FormulaCard)
            .clickable(onClick = onClick)
            .padding(14.dp)
    ) {
        Icon(
            imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
            contentDescription = "Open source chat",
            tint = BalloonColors.TextMuted,
            modifier = Modifier
                .align(Alignment.TopEnd)
                .size(16.dp)
        )

        LatexMathView(
            latex = latex,
            fontSize = 18.sp,
            color = Color.White,
            centerHorizontally = true,
            modifier = Modifier
                .align(Alignment.Center)
                .fillMaxWidth()
                .padding(horizontal = 4.dp, vertical = 10.dp)
        )
    }
}

// Pre-cached Liquid Glass pill brushes (zero per-frame allocation during LazyColumn scroll!)
private val LiquidGlassPillFill = Brush.verticalGradient(
    colors = listOf(
        Color(0xBF1C1E26),
        Color(0xD9101116)
    )
)

private val LiquidGlassPillTopSheen = Brush.verticalGradient(
    colors = listOf(
        Color.White.copy(alpha = 0.06f),
        Color.Transparent
    )
)

private val LiquidGlassPillRim = Brush.verticalGradient(
    colors = listOf(
        Color.White.copy(alpha = 0.28f),
        Color.White.copy(alpha = 0.08f),
        Color.White.copy(alpha = 0.16f)
    )
)

private val LiquidGlassPillShape = RoundedCornerShape(36.dp)
private val LiquidGlassClipCardShape = RoundedCornerShape(26.dp)

/**
 * Adaptive Folder Item Row:
 * - Image Clip (`card.imagePath != null`): Unified dark Liquid Glass card with full-width
 *   cropped/annotated clip image on top + bold white title, 2-line OCR text preview & chevron below.
 * - Text-Only Item (`card.imagePath == null`): Full-pill dark Liquid Glass capsule (Mode 1 Quote-Only
 *   vs Mode 2 Topic-Selected).
 */
@Composable
fun SavedListRow(
    item: SavedCardWithChat,
    theme: FolderTheme = FolderTheme.Smoke,
    onClick: () -> Unit
) {
    val imagePath = item.card.imagePath
    if (!imagePath.isNullOrBlank()) {
        SavedClipImageCard(
            item = item,
            imagePath = imagePath,
            theme = theme,
            onClick = onClick
        )
        return
    }

    val topicTitle = item.card.title.trim()
    val hasTopic = topicTitle.isNotEmpty()
    val isFormulaCard = remember(item.card.type, item.card.content) {
        item.card.type == "formula" ||
            item.card.content.contains("\\frac") ||
            item.card.content.contains("\\partial") ||
            item.card.content.contains("\\hbar") ||
            item.card.content.contains("\\hat{") ||
            item.card.content.contains("\\sum") ||
            item.card.content.contains("\\int") ||
            item.card.content.contains("\\psi") ||
            item.card.content.contains("\\Psi") ||
            item.card.content.contains("\\sqrt")
    }
    val cleanedContent = remember(item.card.content) {
        item.card.content
            .replace(Regex("```[a-zA-Z0-9_-]*"), "")
            .replace("```", "")
            .replace("$$", "")
            .replace(Regex("\\s+"), " ")
            .trim()
    }

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .graphicsLayer()
            .clip(LiquidGlassPillShape)
            .background(theme.cardFillBrush)
            .background(theme.subtleSheenBrush)
            .border(width = 1.dp, brush = theme.rimBrush, shape = LiquidGlassPillShape)
            .clickable(onClick = onClick)
            .heightIn(min = 72.dp)
            .padding(horizontal = 22.dp, vertical = 18.dp),
        contentAlignment = Alignment.CenterStart
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            if (isFormulaCard) {
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    if (hasTopic) {
                        Text(
                            text = topicTitle,
                            color = BalloonColors.TextPrimary,
                            fontSize = 15.5.sp,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    LatexMathView(
                        latex = item.card.content,
                        fontSize = 16.sp,
                        color = Color.White,
                        centerHorizontally = false,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            } else if (hasTopic) {
                // Mode 2: Topic-Selected Item
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Text(
                        text = topicTitle,
                        color = BalloonColors.TextPrimary,
                        fontSize = 16.sp,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = cleanedContent,
                        color = BalloonColors.TextSecondary,
                        fontSize = 14.sp,
                        lineHeight = 19.sp,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            } else {
                // Mode 1: Quote / Text-Only Item (no bold header above it)
                Text(
                    text = cleanedContent,
                    color = BalloonColors.TextPrimary,
                    fontSize = 16.sp,
                    fontWeight = FontWeight.Normal,
                    lineHeight = 22.sp,
                    maxLines = 3,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
            }

            Icon(
                imageVector = Icons.Rounded.ChevronRight,
                contentDescription = "Open source chat",
                tint = BalloonColors.TextMuted,
                modifier = Modifier.size(20.dp)
            )
        }
    }
}

@Composable
private fun SavedClipImageCard(
    item: SavedCardWithChat,
    imagePath: String,
    theme: FolderTheme = FolderTheme.Smoke,
    onClick: () -> Unit
) {
    val context = LocalContext.current
    val title = item.card.title.trim().ifEmpty { "Web Clip" }
    val ocrPreview = remember(item.card.content) {
        item.card.content.replace(Regex("\\s+"), " ").trim()
    }
    val imageAspectRatio = remember(imagePath) {
        readImageAspectRatio(imagePath)
    }
    val isPortrait = imageAspectRatio < 0.95f

    val imageRequest = remember(imagePath) {
        ImageRequest.Builder(context)
            .data(File(imagePath))
            .crossfade(true)
            .build()
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .graphicsLayer()
            .clip(LiquidGlassClipCardShape)
            .background(theme.cardFillBrush)
            .background(theme.subtleSheenBrush)
            .border(width = 1.dp, brush = theme.rimBrush, shape = LiquidGlassClipCardShape)
            .clickable(onClick = onClick)
    ) {
        if (isPortrait) {
            // Portrait / tall crop (e.g. book cover): scale cleanly centered with full visibility — zero slicing!
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(248.dp)
                    .background(Color(0xFF0C0E13))
                    .padding(vertical = 12.dp, horizontal = 16.dp),
                contentAlignment = Alignment.Center
            ) {
                AsyncImage(
                    model = imageRequest,
                    contentDescription = title,
                    contentScale = ContentScale.Fit,
                    modifier = Modifier
                        .height(224.dp)
                        .aspectRatio(imageAspectRatio.coerceIn(0.45f, 0.95f))
                        .clip(RoundedCornerShape(12.dp))
                        .border(1.dp, Color.White.copy(alpha = 0.12f), RoundedCornerShape(12.dp))
                )
            }
        } else {
            // Landscape or square crop: natural aspect ratio edge-to-edge without clipping top/bottom
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(Color(0xFF0C0E13)),
                contentAlignment = Alignment.Center
            ) {
                AsyncImage(
                    model = imageRequest,
                    contentDescription = title,
                    contentScale = ContentScale.Fit,
                    modifier = Modifier
                        .fillMaxWidth()
                        .aspectRatio(imageAspectRatio.coerceIn(0.95f, 2.5f))
                        .heightIn(max = 260.dp)
                )
            }
        }

        HorizontalDivider(color = Color.White.copy(alpha = 0.08f), thickness = 1.dp)

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 16.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Text(
                    text = title,
                    color = BalloonColors.TextPrimary,
                    fontSize = 17.sp,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = ocrPreview,
                    color = BalloonColors.TextSecondary,
                    fontSize = 14.sp,
                    lineHeight = 19.sp,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }

            Icon(
                imageVector = Icons.Rounded.ChevronRight,
                contentDescription = "Open clip details",
                tint = BalloonColors.TextMuted,
                modifier = Modifier.size(20.dp)
            )
        }
    }
}

private fun readImageAspectRatio(imagePath: String): Float {
    return runCatching {
        val opts = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeFile(imagePath, opts)
        if (opts.outWidth > 0 && opts.outHeight > 0) {
            opts.outWidth.toFloat() / opts.outHeight.toFloat()
        } else {
            1.6f
        }
    }.getOrDefault(1.6f)
}

@Composable
private fun ClipDetailDialog(
    item: SavedCardWithChat,
    onDismiss: () -> Unit,
    onJumpToSourceChat: () -> Unit
) {
    val context = LocalContext.current
    val clipboard = LocalClipboardManager.current
    val title = item.card.title.trim().ifEmpty { "Web Clip" }
    val imagePath = item.card.imagePath
    val sourceUrl = item.card.sourceUrl

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(
            usePlatformDefaultWidth = false,
            decorFitsSystemWindows = false
        )
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .background(BalloonColors.OledBlack)
                .statusBarsPadding()
                .navigationBarsPadding()
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(60.dp)
                    .padding(horizontal = 16.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                // Circular dark Liquid Glass Close button
                Box(
                    modifier = Modifier
                        .size(40.dp)
                        .graphicsLayer()
                        .clip(CircleShape)
                        .background(LiquidGlassPillFill)
                        .background(LiquidGlassPillTopSheen)
                        .border(1.dp, LiquidGlassPillRim, CircleShape)
                        .clickable(onClick = onDismiss),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Close,
                        contentDescription = "Close",
                        tint = Color.White,
                        modifier = Modifier.size(19.dp)
                    )
                }
                Text(
                    text = title,
                    color = Color.White,
                    fontSize = 18.sp,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                if (!sourceUrl.isNullOrBlank()) {
                    // Circular dark Liquid Glass Open-in-Google/Browser button
                    Box(
                        modifier = Modifier
                            .size(40.dp)
                            .graphicsLayer()
                            .clip(CircleShape)
                            .background(LiquidGlassPillFill)
                            .background(LiquidGlassPillTopSheen)
                            .border(1.dp, LiquidGlassPillRim, CircleShape)
                            .clickable { openInChromeCustomTab(context, sourceUrl) },
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.OpenInBrowser,
                            contentDescription = "Open source link",
                            tint = Color(0xFF93C5FD),
                            modifier = Modifier.size(19.dp)
                        )
                    }
                }
            }

            HorizontalDivider(color = BalloonColors.DividerSubtle, thickness = 1.dp)

            Column(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 16.dp, vertical = 16.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                if (!imagePath.isNullOrBlank()) {
                    val detailAspect = remember(imagePath) { readImageAspectRatio(imagePath) }
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(20.dp))
                            .background(Color(0xFF0C0E13))
                            .border(1.dp, LiquidGlassPillRim, RoundedCornerShape(20.dp))
                            .padding(if (detailAspect < 0.95f) 10.dp else 0.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        AsyncImage(
                            model = ImageRequest.Builder(context)
                                .data(File(imagePath))
                                .crossfade(true)
                                .build(),
                            contentDescription = title,
                            contentScale = ContentScale.Fit,
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(max = 460.dp)
                                .clip(RoundedCornerShape(14.dp))
                        )
                    }
                }

                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(22.dp))
                        .background(LiquidGlassPillFill)
                        .border(1.dp, LiquidGlassPillRim, RoundedCornerShape(22.dp))
                        .padding(18.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Extracted Text (OCR)",
                            color = BalloonColors.TextSecondary,
                            fontSize = 12.5.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                        Row(
                            modifier = Modifier
                                .clip(CircleShape)
                                .background(Color(0xFF232630))
                                .clickable {
                                    clipboard.setText(AnnotatedString(item.card.content))
                                }
                                .padding(horizontal = 10.dp, vertical = 5.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.ContentCopy,
                                contentDescription = "Copy OCR text",
                                tint = Color(0xFFD1D5DB),
                                modifier = Modifier.size(13.dp)
                            )
                            Text(
                                text = "Copy",
                                color = Color(0xFFD1D5DB),
                                fontSize = 11.5.sp,
                                fontWeight = FontWeight.Medium
                            )
                        }
                    }

                    SelectionContainer {
                        Text(
                            text = item.card.content,
                            color = Color(0xFFECEEF2),
                            fontSize = 15.sp,
                            lineHeight = 23.sp
                        )
                    }
                }

                if (item.card.sourceChatId > 0L) {
                    // Blue Liquid Glass Pill matching the Vault Sidebar "Chat" button!
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(50.dp)
                            .graphicsLayer()
                            .clip(CircleShape)
                            .background(
                                Brush.verticalGradient(
                                    colors = listOf(Color(0xE04F94FF), Color(0xE82563EB), Color(0xF01D4ED8))
                                )
                            )
                            .background(
                                Brush.verticalGradient(
                                    colors = listOf(
                                        Color.White.copy(alpha = 0.24f),
                                        Color.Transparent
                                    )
                                )
                            )
                            .border(
                                width = 1.dp,
                                brush = Brush.verticalGradient(
                                    colors = listOf(
                                        Color.White.copy(alpha = 0.54f),
                                        Color(0xFF93C5FD).copy(alpha = 0.20f),
                                        Color.White.copy(alpha = 0.24f)
                                    )
                                ),
                                shape = CircleShape
                            )
                            .clickable(onClick = onJumpToSourceChat),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = "Open Source Chat",
                            color = Color.White,
                            fontSize = 15.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }
            }
        }
    }
}

/**
 * Telegram-Style Folder Description Page (`FolderDetailScreen`):
 * - Wrapped in `AmbientThemeBackground(folderTheme)` (top 0.28f / bottom 0.22f glow on pure OLED #000000).
 * - Top bar: circular tinted-glass Back (`←`) & Overflow (`⋮`) buttons.
 * - Hero: 114.dp translucent Liquid Glass folder + bold title + item count & theme subtitle.
 * - 3-Button Action Row: `Edit` | `Theme` | `Search`.
 * - Description & Theme Card: editable description + `"Color Theme"` row with glowing accent dot.
 * - Segmented Pill Tabs: `Saved Items` | `Clips & Media` + theme-tinted Liquid Glass preview list.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun FolderDetailScreen(
    folderId: Long,
    viewModel: VaultViewModel,
    onBack: () -> Unit,
    onFolderDeleted: () -> Unit,
    onSearchInFolder: () -> Unit,
    onOpenSourceChat: (chatId: Long, sourceMessageId: Long?, highlightSnippet: String?) -> Unit
) {
    val folder by remember(folderId) { viewModel.observeFolder(folderId) }.collectAsState(initial = null)
    val savedCards by remember(folderId) { viewModel.observeFolderCards(folderId) }.collectAsState(initial = emptyList())

    val folderTheme = remember(folder?.glassTintKey) {
        FolderTheme.fromKey(folder?.glassTintKey)
    }

    var selectedTab by rememberSaveable { mutableIntStateOf(0) } // 0 = Saved Items, 1 = Clips & Media
    var showEditSheet by rememberSaveable { mutableStateOf(false) }
    var showThemeSheet by rememberSaveable { mutableStateOf(false) }
    var showOverflowMenu by remember { mutableStateOf(false) }
    var activeClipDetail by remember { mutableStateOf<SavedCardWithChat?>(null) }

    val displayedCards = remember(savedCards, selectedTab) {
        if (selectedTab == 0) {
            savedCards
        } else {
            savedCards.filter { !it.card.imagePath.isNullOrBlank() }
        }
    }

    val scope = rememberCoroutineScope()
    val density = LocalDensity.current
    val detailDragOffset = remember { Animatable(0f) }

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val screenW = with(density) { maxWidth.toPx() }.coerceAtLeast(1f)
        val detailDragState = rememberDraggableState { delta ->
            val next = (detailDragOffset.value + delta * 0.42f).coerceIn(0f, screenW * 0.24f)
            scope.launch { detailDragOffset.snapTo(next) }
        }

    AmbientThemeBackground(
        theme = folderTheme,
        topAlpha = 0.28f,
        bottomAlpha = 0.22f,
        modifier = Modifier
            .offset { IntOffset(detailDragOffset.value.roundToInt(), 0) }
            .draggable(
                state = detailDragState,
                orientation = Orientation.Horizontal,
                onDragStopped = { velocity ->
                    if (velocity > 550f || detailDragOffset.value > screenW * 0.11f) {
                        onBack()
                    } else {
                        scope.launch {
                            detailDragOffset.animateTo(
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
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding(),
            contentPadding = PaddingValues(bottom = 32.dp)
        ) {
            // 1. Top Bar: Circular tinted-glass Back (←) & Overflow (⋮)
            item(key = "detail_top_bar") {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 10.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier
                            .size(42.dp)
                            .graphicsLayer()
                            .clip(CircleShape)
                            .background(folderTheme.cardFillBrush)
                            .border(1.dp, folderTheme.rimBrush, CircleShape)
                            .clickable(onClick = onBack),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                            contentDescription = "Back",
                            tint = Color.White,
                            modifier = Modifier.size(20.dp)
                        )
                    }

                    Box {
                        Box(
                            modifier = Modifier
                                .size(42.dp)
                                .graphicsLayer()
                                .clip(CircleShape)
                                .background(folderTheme.cardFillBrush)
                                .border(1.dp, folderTheme.rimBrush, CircleShape)
                                .clickable { showOverflowMenu = true },
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.MoreVert,
                                contentDescription = "More options",
                                tint = Color.White,
                                modifier = Modifier.size(20.dp)
                            )
                        }

                        DropdownMenu(
                            expanded = showOverflowMenu,
                            onDismissRequest = { showOverflowMenu = false },
                            containerColor = Color(0xFF1A1C23)
                        ) {
                            DropdownMenuItem(
                                text = { Text("Edit name & description", color = Color.White, fontSize = 14.sp) },
                                onClick = {
                                    showOverflowMenu = false
                                    showEditSheet = true
                                }
                            )
                            DropdownMenuItem(
                                text = { Text("Change color theme", color = Color.White, fontSize = 14.sp) },
                                onClick = {
                                    showOverflowMenu = false
                                    showThemeSheet = true
                                }
                            )
                            DropdownMenuItem(
                                text = { Text("Delete folder", color = Color(0xFFF87171), fontSize = 14.sp) },
                                onClick = {
                                    showOverflowMenu = false
                                    viewModel.deleteFolder(folderId, onDeleted = onFolderDeleted)
                                }
                            )
                        }
                    }
                }
            }

            // 2. Centered Hero Section (Large 114.dp Folder + Title + Subtitle)
            item(key = "detail_hero") {
                val itemWord = if (savedCards.size == 1) "item" else "items"
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 6.dp, bottom = 20.dp, start = 20.dp, end = 20.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    FrostedGlassFolderCard(
                        name = folder?.name ?: "Folder",
                        itemCount = savedCards.size,
                        stickerKey = folder?.stickerKey ?: "atom",
                        cardThemeKey = folder?.cardThemeKey ?: folderTheme.key,
                        glassTintKey = folder?.glassTintKey ?: folderTheme.key,
                        isPreviewOnly = true,
                        modifier = Modifier.width(122.dp)
                    )

                    Spacer(modifier = Modifier.height(14.dp))

                    Text(
                        text = folder?.name ?: "Folder",
                        color = Color.White,
                        fontSize = 24.sp,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )

                    Spacer(modifier = Modifier.height(4.dp))

                    Text(
                        text = "${savedCards.size} $itemWord · ${folderTheme.displayName} theme",
                        color = BalloonColors.TextSecondary,
                        fontSize = 13.5.sp
                    )
                }
            }

            // 3. 3-Button Action Row: Edit | Theme | Search
            item(key = "detail_actions") {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    FolderActionPill(
                        label = "Edit",
                        icon = Icons.Outlined.Edit,
                        theme = folderTheme,
                        modifier = Modifier.weight(1f),
                        onClick = { showEditSheet = true }
                    )
                    FolderActionPill(
                        label = "Theme",
                        icon = Icons.Outlined.Palette,
                        theme = folderTheme,
                        modifier = Modifier.weight(1f),
                        onClick = { showThemeSheet = true }
                    )
                    FolderActionPill(
                        label = "Search",
                        icon = Icons.Outlined.Search,
                        theme = folderTheme,
                        modifier = Modifier.weight(1f),
                        onClick = onSearchInFolder
                    )
                }

                Spacer(modifier = Modifier.height(16.dp))
            }

            // 4. Description & Theme Card (Rounded 22.dp tinted-glass)
            item(key = "detail_desc_card") {
                val descShape = RoundedCornerShape(22.dp)
                val descriptionText = folder?.description?.trim().orEmpty()
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp)
                        .graphicsLayer()
                        .clip(descShape)
                        .background(folderTheme.cardFillBrush)
                        .background(folderTheme.subtleSheenBrush)
                        .border(1.dp, folderTheme.rimBrush, descShape)
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { showEditSheet = true }
                            .padding(horizontal = 18.dp, vertical = 16.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(
                            text = "Description",
                            color = folderTheme.accentColor.copy(alpha = 0.78f),
                            fontSize = 12.5.sp,
                            fontWeight = FontWeight.Medium
                        )
                        Text(
                            text = descriptionText.ifEmpty { "Tap to add a description..." },
                            color = if (descriptionText.isEmpty()) BalloonColors.TextMuted else Color(0xFFECEEF2),
                            fontSize = 15.sp,
                            lineHeight = 22.sp
                        )
                    }

                    HorizontalDivider(
                        color = Color.White.copy(alpha = 0.08f),
                        thickness = 1.dp,
                        modifier = Modifier.padding(horizontal = 18.dp)
                    )

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { showThemeSheet = true }
                            .padding(horizontal = 18.dp, vertical = 14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = "Color Theme",
                            color = folderTheme.accentColor.copy(alpha = 0.78f),
                            fontSize = 13.5.sp,
                            fontWeight = FontWeight.Medium
                        )
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text(
                                text = "${folderTheme.displayName} · ${folderTheme.glowLabel}",
                                color = Color(0xFFECEEF2),
                                fontSize = 13.5.sp,
                                fontWeight = FontWeight.Medium
                            )
                            Box(
                                modifier = Modifier
                                    .size(10.dp)
                                    .clip(CircleShape)
                                    .background(folderTheme.accentColor)
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(18.dp))
            }

            // 5. Segmented Pill Tabs: Saved Items | Clips & Media
            item(key = "detail_tabs") {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 28.dp)
                        .graphicsLayer()
                        .clip(CircleShape)
                        .background(folderTheme.cardFillBrush)
                        .border(1.dp, folderTheme.rimBrush, CircleShape)
                        .padding(4.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    listOf("Saved Items", "Clips & Media").forEachIndexed { idx, tabTitle ->
                        val isActive = selectedTab == idx
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .clip(CircleShape)
                                .background(if (isActive) folderTheme.activeTabFill else Color.Transparent)
                                .clickable { selectedTab = idx }
                                .padding(vertical = 10.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = tabTitle,
                                color = if (isActive) Color.White else BalloonColors.TextSecondary,
                                fontSize = 13.5.sp,
                                fontWeight = if (isActive) FontWeight.SemiBold else FontWeight.Medium
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(16.dp))
            }

            // 6. Filtered Preview List
            if (displayedCards.isEmpty()) {
                item(key = "detail_empty_tab") {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 24.dp, vertical = 28.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = if (selectedTab == 0) "No saved items in this folder yet."
                            else "No clipped images in this folder yet.",
                            color = BalloonColors.TextMuted,
                            fontSize = 14.sp
                        )
                    }
                }
            } else {
                items(
                    items = displayedCards,
                    key = { "detail_card_${it.card.id}" },
                    contentType = {
                        if (!it.card.imagePath.isNullOrBlank()) "saved_clip_card" else "saved_liquid_pill"
                    }
                ) { item ->
                    Box(modifier = Modifier.padding(horizontal = 16.dp, vertical = 7.dp)) {
                        SavedListRow(
                            item = item,
                            theme = folderTheme,
                            onClick = {
                                if (!item.card.imagePath.isNullOrBlank()) {
                                    activeClipDetail = item
                                } else {
                                    onOpenSourceChat(
                                        item.card.sourceChatId,
                                        item.card.sourceMessageId,
                                        item.card.content
                                    )
                                }
                            }
                        )
                    }
                }
            }
        }
    }
    }

    // Inline Edit Name & Description Sheet
    if (showEditSheet) {
        val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        var draftName by remember(folder?.name) { mutableStateOf(folder?.name.orEmpty()) }
        var draftDesc by remember(folder?.description) { mutableStateOf(folder?.description.orEmpty()) }

        ModalBottomSheet(
            onDismissRequest = { showEditSheet = false },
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
                    text = "Edit Folder",
                    color = Color.White,
                    fontSize = 17.sp,
                    fontWeight = FontWeight.Bold
                )

                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(50.dp)
                        .clip(BalloonShapes.PillInput)
                        .background(BalloonColors.SurfaceSheetInput)
                        .border(1.dp, BalloonColors.BorderHairline, BalloonShapes.PillInput)
                        .padding(horizontal = 16.dp),
                    contentAlignment = Alignment.CenterStart
                ) {
                    if (draftName.isEmpty()) {
                        Text("Folder name", color = BalloonColors.TextMuted, fontSize = 14.5.sp)
                    }
                    BasicTextField(
                        value = draftName,
                        onValueChange = { draftName = it },
                        singleLine = true,
                        textStyle = TextStyle(color = Color.White, fontSize = 15.sp),
                        cursorBrush = SolidColor(folderTheme.accentColor),
                        modifier = Modifier.fillMaxWidth()
                    )
                }

                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 104.dp, max = 180.dp)
                        .clip(RoundedCornerShape(22.dp))
                        .background(BalloonColors.SurfaceSheetInput)
                        .border(1.dp, BalloonColors.BorderHairline, RoundedCornerShape(22.dp))
                        .padding(16.dp)
                ) {
                    if (draftDesc.isEmpty()) {
                        Text(
                            "Add a description for this collection...",
                            color = BalloonColors.TextMuted,
                            fontSize = 14.5.sp
                        )
                    }
                    BasicTextField(
                        value = draftDesc,
                        onValueChange = { draftDesc = it },
                        textStyle = TextStyle(
                            color = Color.White,
                            fontSize = 14.5.sp,
                            lineHeight = 21.sp
                        ),
                        cursorBrush = SolidColor(folderTheme.accentColor),
                        modifier = Modifier.fillMaxWidth()
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Button(
                        onClick = { showEditSheet = false },
                        shape = BalloonShapes.PillInput,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = BalloonColors.SurfaceButtonSubtle,
                            contentColor = BalloonColors.TextSecondary
                        ),
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                    ) {
                        Text("Cancel", fontSize = 14.sp, fontWeight = FontWeight.Medium)
                    }

                    Button(
                        onClick = {
                            viewModel.updateFolderDetails(folderId, draftName, draftDesc)
                            showEditSheet = false
                        },
                        enabled = draftName.isNotBlank(),
                        shape = BalloonShapes.PillInput,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = BalloonColors.AccentBlue,
                            contentColor = Color.White
                        ),
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                    ) {
                        Text("Save", fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
                    }
                }

                Spacer(modifier = Modifier.height(10.dp))
            }
        }
    }

    // Live 7-Theme Picker Bottom Sheet
    if (showThemeSheet) {
        val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        ModalBottomSheet(
            onDismissRequest = { showThemeSheet = false },
            sheetState = sheetState,
            shape = BalloonShapes.BottomSheet,
            containerColor = BalloonColors.SurfaceDark,
            scrimColor = Color.Black.copy(alpha = 0.72f)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .navigationBarsPadding()
                    .padding(horizontal = 20.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                Text(
                    text = "Folder Theme",
                    color = Color.White,
                    fontSize = 17.sp,
                    fontWeight = FontWeight.Bold
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    FolderStyleCatalog.folderThemes.forEach { themeOpt ->
                        val isSelected = FolderTheme.fromKey(themeOpt.key) == folderTheme
                        val swatchBrush = remember(themeOpt.key) {
                            Brush.verticalGradient(listOf(themeOpt.swatchTop, themeOpt.swatchBottom))
                        }
                        Box(
                            modifier = Modifier
                                .size(42.dp)
                                .clip(CircleShape)
                                .then(
                                    if (isSelected) Modifier.border(2.dp, themeOpt.accentColor, CircleShape)
                                    else Modifier
                                )
                                .padding(3.dp)
                                .clip(CircleShape)
                                .background(swatchBrush)
                                .border(1.dp, Color.White.copy(alpha = 0.35f), CircleShape)
                                .clickable {
                                    viewModel.updateFolderTheme(folderId, themeOpt.key)
                                },
                            contentAlignment = Alignment.Center
                        ) {
                            if (isSelected) {
                                Icon(
                                    imageVector = Icons.Rounded.Check,
                                    contentDescription = themeOpt.label,
                                    tint = Color.White,
                                    modifier = Modifier.size(16.dp)
                                )
                            }
                        }
                    }
                }

                Text(
                    text = "${folderTheme.displayName} · ${folderTheme.glowLabel}",
                    color = BalloonColors.TextSecondary,
                    fontSize = 13.sp,
                    modifier = Modifier.padding(bottom = 14.dp)
                )
            }
        }
    }

    activeClipDetail?.let { clipItem ->
        ClipDetailDialog(
            item = clipItem,
            onDismiss = { activeClipDetail = null },
            onJumpToSourceChat = {
                val targetChatId = clipItem.card.sourceChatId
                val targetMsgId = clipItem.card.sourceMessageId
                val needle = clipItem.card.title.ifBlank { clipItem.card.content }
                activeClipDetail = null
                if (targetChatId > 0L) {
                    onOpenSourceChat(targetChatId, targetMsgId, needle)
                }
            }
        )
    }
}

@Composable
private fun FolderActionPill(
    label: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    theme: FolderTheme,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    Row(
        modifier = modifier
            .height(46.dp)
            .graphicsLayer()
            .clip(CircleShape)
            .background(theme.cardFillBrush)
            .background(theme.subtleSheenBrush)
            .border(1.dp, theme.rimBrush, CircleShape)
            .clickable(onClick = onClick),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Center
    ) {
        Icon(
            imageVector = icon,
            contentDescription = label,
            tint = theme.accentColor,
            modifier = Modifier.size(16.dp)
        )
        Spacer(modifier = Modifier.width(6.dp))
        Text(
            text = label,
            color = Color(0xFFECEEF2),
            fontSize = 13.5.sp,
            fontWeight = FontWeight.Medium
        )
    }
}
