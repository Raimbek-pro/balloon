package com.balloon.vault.ui.screens

import android.app.Activity
import android.content.Intent
import android.graphics.Bitmap
import android.speech.RecognizerIntent
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.draggable
import androidx.compose.foundation.gestures.rememberDraggableState
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.Reply
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.ArrowUpward
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.Folder
import androidx.compose.material.icons.outlined.KeyboardArrowDown
import androidx.compose.material.icons.outlined.Menu
import androidx.compose.material.icons.outlined.MicNone
import androidx.compose.material.icons.outlined.MoreHoriz
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material.icons.outlined.Stop
import androidx.compose.material.icons.outlined.ThumbDown
import androidx.compose.material.icons.outlined.ThumbUp
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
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
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.changedToDown
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Popup
import androidx.compose.ui.window.PopupProperties
import com.balloon.vault.data.local.MessageEntity
import com.balloon.vault.ui.components.ClipAndEditModal
import com.balloon.vault.ui.components.ComposePenBoxIcon
import com.balloon.vault.ui.components.EmptyChatIntroView
import com.balloon.vault.ui.components.GoogleMiniWindowPopup
import com.balloon.vault.ui.components.MiniFrostedFolderIcon
import com.balloon.vault.ui.components.SelectableAiMessageBody
import com.balloon.vault.ui.components.StreamingAiMessageBody
import com.balloon.vault.ui.theme.BalloonColors
import com.balloon.vault.ui.theme.BalloonShapes
import com.balloon.vault.ui.viewmodel.ChatErrorBanner
import com.balloon.vault.ui.viewmodel.ChatViewModel
import com.balloon.vault.ui.viewmodel.VaultViewModel
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

private data class PendingSaveRequest(
    val content: String,
    val sourceMessageId: Long?,
    val explicitType: String?,
    val anchorOffset: IntOffset
)

private data class GoogleMiniWindowRequest(
    val query: String,
    val sourceMessageId: Long?,
    val anchorRectInRoot: Rect
)

private data class ClipEditSession(
    val bitmap: Bitmap,
    val initialQuery: String,
    val sourceUrl: String,
    val sourceMessageId: Long?
)

/**
 * Gemini-style Unified Chat + Touch-Drag Vault Sidebar Workspace:
 * - Active Chat is the main screen.
 * - Swiping/dragging horizontally from the Chat screen (or tapping `≡`) interactively slides in
 *   the full Vault / Categories + Recent Chats panel with 1:1 finger tracking and spring fling
 *   (NO extra invented left drawer, NO fade crossfade "потухание").
 */
@Composable
fun ChatWorkspaceWithSidebarScreen(
    vaultViewModel: VaultViewModel,
    chatViewModel: ChatViewModel,
    onOpenFolder: (Long) -> Unit,
    onOpenSettings: () -> Unit
) {
    val scope = rememberCoroutineScope()
    val density = LocalDensity.current
    val keyboardController = LocalSoftwareKeyboardController.current
    val focusManager = LocalFocusManager.current

    val persistedSidebarOpen by vaultViewModel.isSidebarOpen.collectAsState()
    // 0f = Chat open (sidebar hidden to the left), 1f = Vault sidebar fully open
    val sidebarProgress = remember { Animatable(if (persistedSidebarOpen) 1f else 0f) }

    LaunchedEffect(persistedSidebarOpen) {
        val target = if (persistedSidebarOpen) 1f else 0f
        if ((sidebarProgress.value - target).let { kotlin.math.abs(it) } > 0.01f) {
            sidebarProgress.animateTo(
                targetValue = target,
                animationSpec = spring(
                    dampingRatio = Spring.DampingRatioNoBouncy,
                    stiffness = Spring.StiffnessMedium
                )
            )
        }
    }

    fun animateSidebar(open: Boolean, velocityPx: Float = 0f, widthPx: Float = 1000f) {
        if (open) {
            keyboardController?.hide()
            focusManager.clearFocus()
        }
        vaultViewModel.setSidebarOpen(open)
        val normVel = if (widthPx > 0f) velocityPx / widthPx else 0f
        scope.launch {
            sidebarProgress.animateTo(
                targetValue = if (open) 1f else 0f,
                initialVelocity = normVel,
                animationSpec = spring(
                    dampingRatio = Spring.DampingRatioNoBouncy,
                    stiffness = Spring.StiffnessMedium
                )
            )
        }
    }

    BackHandler(enabled = sidebarProgress.value > 0.05f) {
        animateSidebar(open = false)
    }

    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .background(BalloonColors.OledBlack)
    ) {
        val screenWidthPx = with(density) { maxWidth.toPx() }.coerceAtLeast(1f)

        val dragState = rememberDraggableState { deltaPx ->
            val next = (sidebarProgress.value + deltaPx / screenWidthPx).coerceIn(0f, 1f)
            scope.launch { sidebarProgress.snapTo(next) }
        }

        // 1. Base Active Chat Screen (shifts subtly right with parallax as sidebar slides in, zero fade!)
        Box(
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer {
                    translationX = sidebarProgress.value * screenWidthPx * 0.26f
                }
                // Touch-grab horizontal drag anywhere across the Chat screen when not locked in vertical scroll
                .draggable(
                    state = dragState,
                    orientation = Orientation.Horizontal,
                    onDragStarted = {
                        keyboardController?.hide()
                    },
                    onDragStopped = { velocity ->
                        val shouldOpen = when {
                            velocity > 650f -> true
                            velocity < -650f -> false
                            else -> sidebarProgress.value >= 0.36f
                        }
                        animateSidebar(open = shouldOpen, velocityPx = velocity, widthPx = screenWidthPx)
                    }
                )
        ) {
            ActiveChatContent(
                viewModel = chatViewModel,
                isSidebarPartiallyOpen = sidebarProgress.value > 0.02f,
                onOpenVaultSidebar = { animateSidebar(open = true, widthPx = screenWidthPx) },
                onOpenSettings = onOpenSettings
            )

            // Tap-catcher overlay on partially-shifted Chat when sidebar is open
            if (sidebarProgress.value > 0.85f) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null
                        ) {
                            animateSidebar(open = false, widthPx = screenWidthPx)
                        }
                )
            }
        }

        // 2. Sliding Full-Width Vault / Categories + Recent Chats Sidebar Panel
        if (sidebarProgress.value > 0.001f) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .offset {
                        IntOffset(
                            x = ((-1f + sidebarProgress.value) * screenWidthPx).roundToInt(),
                            y = 0
                        )
                    }
                    .draggable(
                        state = dragState,
                        orientation = Orientation.Horizontal,
                        onDragStopped = { velocity ->
                            val shouldOpen = when {
                                velocity > 650f -> true
                                velocity < -650f -> false
                                else -> sidebarProgress.value >= 0.55f
                            }
                            animateSidebar(open = shouldOpen, velocityPx = velocity, widthPx = screenWidthPx)
                        }
                    )
            ) {
                VaultSidebarPanel(
                    viewModel = vaultViewModel,
                    onCloseSidebar = { animateSidebar(open = false, widthPx = screenWidthPx) },
                    onOpenFolder = { folderId ->
                        onOpenFolder(folderId)
                    },
                    onSelectChat = { chatId, scrollMsgId ->
                        chatViewModel.openExistingChat(chatId, scrollMsgId)
                        animateSidebar(open = false, widthPx = screenWidthPx)
                    },
                    onStartNewChat = { attachedFolderId ->
                        chatViewModel.startFreshChat(attachedFolderId)
                        animateSidebar(open = false, widthPx = screenWidthPx)
                    },
                    onOpenSettings = onOpenSettings
                )

                // Crisp 1dp right-edge border while sliding
                if (sidebarProgress.value < 0.99f) {
                    Box(
                        modifier = Modifier
                            .align(Alignment.CenterEnd)
                            .fillMaxHeight()
                            .width(1.dp)
                            .background(BalloonColors.BorderHairline)
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ActiveChatContent(
    viewModel: ChatViewModel,
    isSidebarPartiallyOpen: Boolean,
    onOpenVaultSidebar: () -> Unit,
    onOpenSettings: () -> Unit
) {
    val activeChatId by viewModel.activeChatId.collectAsState()
    val currentChat by viewModel.currentChat.collectAsState()
    val draftAttachedFolderId by viewModel.draftAttachedFolderId.collectAsState()
    val draftPrepromptId by viewModel.draftPrepromptId.collectAsState()
    val draftMaxTokens by viewModel.draftMaxOutputTokens.collectAsState()
    val draftPersistentCtx by viewModel.draftPersistentContext.collectAsState()
    val pendingScrollMsgId by viewModel.pendingScrollMessageId.collectAsState()
    val pendingHighlightTarget by viewModel.pendingHighlightTarget.collectAsState()

    val messages by viewModel.messages.collectAsState()
    val folders by viewModel.foldersWithCounts.collectAsState()
    val preprompts by viewModel.preprompts.collectAsState()
    val streamingText by viewModel.streamingText.collectAsState()
    val isStreaming by viewModel.isStreaming.collectAsState()
    val errorBanner by viewModel.errorBanner.collectAsState()
    val transientFeedback by viewModel.transientFeedback.collectAsState()

    val effectiveAttachedFolderId = if (activeChatId > 0L) currentChat?.attachedFolderId else draftAttachedFolderId
    val effectivePrepromptId = if (activeChatId > 0L) currentChat?.activePrepromptId else draftPrepromptId
    val effectiveMaxTokens = if (activeChatId > 0L) (currentChat?.maxOutputTokens ?: 2048) else draftMaxTokens
    val effectivePersistentContext = if (activeChatId > 0L) (currentChat?.persistentContext ?: true) else draftPersistentCtx

    val attachedFolder = remember(effectiveAttachedFolderId, folders) {
        folders.firstOrNull { it.folder.id == effectiveAttachedFolderId }?.folder
    }

    var inputText by rememberSaveable { mutableStateOf("") }
    var showContextPopover by rememberSaveable { mutableStateOf(false) }
    var showModelFolderDropdown by rememberSaveable { mutableStateOf(false) }
    var showPrepromptsSheet by rememberSaveable { mutableStateOf(false) }
    var showCreatePrepromptSheet by rememberSaveable { mutableStateOf(false) }
    var showCreateFolderSheet by rememberSaveable { mutableStateOf(false) }
    var showInputPlusMenu by rememberSaveable { mutableStateOf(false) }

    var pendingSave by remember { mutableStateOf<PendingSaveRequest?>(null) }
    var activeGoogleSearch by remember { mutableStateOf<GoogleMiniWindowRequest?>(null) }
    var activeClipSession by remember { mutableStateOf<ClipEditSession?>(null) }
    var replyExcerpt by rememberSaveable { mutableStateOf<String?>(null) }
    var editingUserMessage by remember { mutableStateOf<MessageEntity?>(null) }

    // Global coordinator for dismissing any open text-selection popup when scrolling or switching messages!
    var activeSelectionOwnerId by remember { mutableStateOf<Long?>(null) }
    var selectionDismissSignal by remember { mutableIntStateOf(0) }

    val listState = rememberLazyListState()
    val context = LocalContext.current
    val clipboard = LocalClipboardManager.current
    val density = LocalDensity.current

    var rootOrigin by remember { mutableStateOf(Offset.Zero) }

    // Dismiss floating text-selection popup automatically on scroll or when sidebar drags open!
    LaunchedEffect(listState.isScrollInProgress, isSidebarPartiallyOpen) {
        if (listState.isScrollInProgress || isSidebarPartiallyOpen) {
            if (activeSelectionOwnerId != null) {
                selectionDismissSignal++
                activeSelectionOwnerId = null
            }
        }
    }

    // Scroll to & vertically center the saved quote in the viewport when navigated from Folder Contents View
    LaunchedEffect(pendingScrollMsgId, messages.size) {
        val targetId = pendingScrollMsgId
        if (targetId != null && messages.isNotEmpty()) {
            val idx = messages.indexOfFirst { it.id == targetId }
            if (idx >= 0) {
                listState.scrollToItem(idx)
                // Wait for MessageMarkdownParser (Dispatchers.Default) + full Compose layout pass before centering!
                delay(180L)
                val targetMsg = messages[idx]
                val snippet = pendingHighlightTarget?.second?.trim().orEmpty()
                val matchRatio = if (snippet.length >= 3 && targetMsg.content.isNotEmpty()) {
                    val rawNorm = targetMsg.content.replace(Regex("[*_`#]+"), "")
                    val cleanSnippet = snippet.replace(Regex("[*_`#]+"), "").replace(Regex("\\s+"), " ").trim()
                    val probe = cleanSnippet.take(36)
                    val found = rawNorm.indexOf(probe, ignoreCase = true)
                    if (found >= 0) (found.toFloat() / rawNorm.length.coerceAtLeast(1).toFloat()).coerceIn(0f, 0.94f)
                    else 0.18f
                } else {
                    0.18f
                }
                val layoutInfo = listState.layoutInfo
                val viewportH = (layoutInfo.viewportEndOffset - layoutInfo.viewportStartOffset).coerceAtLeast(1)
                val itemInfo = layoutInfo.visibleItemsInfo.firstOrNull { it.index == idx }
                if (itemInfo != null && itemInfo.size > 0) {
                    val desiredQuoteY = (itemInfo.size * matchRatio).roundToInt()
                    val centeredOffset = (desiredQuoteY - (viewportH * 0.42f).roundToInt())
                        .coerceIn(0, (itemInfo.size - viewportH / 4).coerceAtLeast(0))
                    listState.animateScrollToItem(index = idx, scrollOffset = centeredOffset)
                }
                viewModel.consumePendingScrollMessageId()
            }
        }
    }

    // Auto-clear temporary quote highlight after its smooth fade-out completes
    LaunchedEffect(pendingHighlightTarget) {
        if (pendingHighlightTarget != null) {
            delay(3000L)
            viewModel.consumePendingHighlightTarget()
        }
    }

    // Scroll to bottom when a new message turn starts (NEVER override an active folder quote jump!)
    LaunchedEffect(messages.size, isStreaming) {
        if (pendingScrollMsgId == null && pendingHighlightTarget == null && (messages.isNotEmpty() || streamingText != null)) {
            val targetIdx = (messages.size + (if (streamingText != null) 1 else 0) - 1).coerceAtLeast(0)
            listState.animateScrollToItem(targetIdx)
        }
    }

    LaunchedEffect(transientFeedback) {
        if (transientFeedback != null) {
            delay(2000)
            viewModel.clearTransientFeedback()
        }
    }

    val speechLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult()
    ) { result ->
        if (result.resultCode == Activity.RESULT_OK) {
            val matches = result.data?.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS)
            val spoken = matches?.firstOrNull().orEmpty()
            if (spoken.isNotBlank()) {
                inputText = if (inputText.isBlank()) spoken else "$inputText $spoken"
            }
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(BalloonColors.OledBlack)
            .statusBarsPadding()
            .navigationBarsPadding()
            .imePadding()
            .onGloballyPositioned { rootOrigin = it.positionInRoot() }
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            // Top Bar: Menu (`≡` opens Vault sidebar), center `Gemini Helium ⌄` + quiet attached folder name, right New Chat & `•••`
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(58.dp)
                    .padding(horizontal = 10.dp)
            ) {
                IconButton(
                    onClick = {
                        selectionDismissSignal++
                        activeSelectionOwnerId = null
                        onOpenVaultSidebar()
                    },
                    modifier = Modifier.align(Alignment.CenterStart)
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Menu,
                        contentDescription = "Open Vault & Recent Chats",
                        tint = BalloonColors.TextPrimary,
                        modifier = Modifier.size(23.dp)
                    )
                }

                Column(
                    modifier = Modifier
                        .align(Alignment.Center)
                        .clip(RoundedCornerShape(12.dp))
                        .clickable {
                            selectionDismissSignal++
                            activeSelectionOwnerId = null
                            showModelFolderDropdown = true
                        }
                        .padding(horizontal = 10.dp, vertical = 4.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(3.dp)
                    ) {
                        Text(
                            text = "Gemini Helium",
                            color = BalloonColors.TextPrimary,
                            fontSize = 16.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                        Icon(
                            imageVector = Icons.Outlined.KeyboardArrowDown,
                            contentDescription = "Model & Vault Context",
                            tint = BalloonColors.TextSecondary,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                    if (attachedFolder != null) {
                        Text(
                            text = attachedFolder.name,
                            color = BalloonColors.TextSecondary,
                            fontSize = 11.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                Row(
                    modifier = Modifier.align(Alignment.CenterEnd),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    IconButton(
                        onClick = {
                            selectionDismissSignal++
                            activeSelectionOwnerId = null
                            activeGoogleSearch = null
                            // Fresh chat always starts clean with NO inherited folder from previous topic!
                            viewModel.startFreshChat(null)
                        }
                    ) {
                        ComposePenBoxIcon(
                            tint = BalloonColors.TextSecondary
                        )
                    }

                    Box(
                        modifier = Modifier
                            .size(36.dp)
                            .clip(CircleShape)
                            .background(
                                if (showContextPopover) Color(0xFF222530) else Color.Transparent
                            )
                            .clickable {
                                selectionDismissSignal++
                                activeSelectionOwnerId = null
                                showContextPopover = !showContextPopover
                            },
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.MoreHoriz,
                            contentDescription = "Context & Preprompt Settings",
                            tint = BalloonColors.TextPrimary,
                            modifier = Modifier.size(21.dp)
                        )
                    }
                }
            }

            HorizontalDivider(color = BalloonColors.DividerSubtle, thickness = 1.dp)

            // Empty-Chat State OR Message Stream
            if (messages.isEmpty() && streamingText == null) {
                EmptyChatIntroView(
                    attachedFolderName = attachedFolder?.name,
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                )
            } else {
                LazyColumn(
                    state = listState,
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth(),
                    contentPadding = PaddingValues(
                        start = 18.dp,
                        end = 18.dp,
                        top = 16.dp,
                        bottom = 18.dp
                    ),
                    verticalArrangement = Arrangement.spacedBy(22.dp)
                ) {
                    items(
                        items = messages,
                        key = { "msg_${it.id}" },
                        contentType = { if (it.role == "user") "user_bubble" else "ai_response" }
                    ) { msg ->
                        if (msg.role == "user") {
                            UserMessageBubble(
                                text = msg.content,
                                onCopy = {
                                    clipboard.setText(AnnotatedString(msg.content))
                                },
                                onEditAndReask = {
                                    editingUserMessage = msg
                                }
                            )
                        } else {
                            val highlightTextForMsg = pendingHighlightTarget?.let { (targetMsgId, snippet) ->
                                if (targetMsgId == null || targetMsgId == msg.id) snippet else null
                            }
                            AiMessageItem(
                                message = msg,
                                isSavePopupActive = pendingSave?.sourceMessageId == msg.id,
                                activeSelectionOwnerId = activeSelectionOwnerId,
                                dismissSignal = selectionDismissSignal,
                                suppressSelectionToolbar = activeGoogleSearch != null || activeClipSession != null,
                                temporaryHighlightText = highlightTextForMsg,
                                onClaimSelectionOwner = { ownerId -> activeSelectionOwnerId = ownerId },
                                onGoogleExcerpt = { selectedText, anchorRect ->
                                    activeGoogleSearch = GoogleMiniWindowRequest(
                                        query = selectedText,
                                        sourceMessageId = msg.id,
                                        anchorRectInRoot = anchorRect
                                    )
                                },
                                onReplyToExcerpt = { selectedText ->
                                    activeSelectionOwnerId = null
                                    replyExcerpt = selectedText
                                },
                                onThumbUp = { viewModel.setMessageFeedback(msg.id, 1) },
                                onThumbDown = { viewModel.setMessageFeedback(msg.id, -1) },
                                onShare = {
                                    val sendIntent = Intent(Intent.ACTION_SEND).apply {
                                        type = "text/plain"
                                        putExtra(Intent.EXTRA_TEXT, msg.content)
                                    }
                                    runCatching {
                                        context.startActivity(Intent.createChooser(sendIntent, "Share response"))
                                    }
                                },
                                onOpenSavePopup = { buttonPosInRoot ->
                                    selectionDismissSignal++
                                    activeSelectionOwnerId = null
                                    val popupX = (buttonPosInRoot.x - rootOrigin.x - with(density) { 45.dp.toPx() })
                                        .toInt()
                                        .coerceAtLeast(16)
                                    val popupY = (buttonPosInRoot.y - rootOrigin.y - with(density) { 295.dp.toPx() })
                                        .toInt()
                                        .coerceAtLeast(64)
                                    pendingSave = PendingSaveRequest(
                                        content = msg.content,
                                        sourceMessageId = msg.id,
                                        explicitType = "full",
                                        anchorOffset = IntOffset(popupX, popupY)
                                    )
                                },
                                onSaveSelectedExcerpt = { selectedText, explicitType ->
                                    activeSelectionOwnerId = null
                                    val centeredX = with(density) { 72.dp.toPx().toInt() }
                                    val centeredY = with(density) { 160.dp.toPx().toInt() }
                                    pendingSave = PendingSaveRequest(
                                        content = selectedText,
                                        sourceMessageId = msg.id,
                                        explicitType = explicitType,
                                        anchorOffset = IntOffset(centeredX, centeredY)
                                    )
                                }
                            )
                        }
                    }

                    // 120fps Gemini Progressive Fade-In Streaming Turn
                    val activeStream = streamingText
                    if (activeStream != null) {
                        item(key = "streaming_ai_turn", contentType = "streaming_ai") {
                            StreamingAiMessageBody(streamingMarkdown = activeStream)
                        }
                    }
                }
            }

            AnimatedVisibility(visible = errorBanner != null) {
                errorBanner?.let { banner ->
                    ErrorActionBanner(
                        banner = banner,
                        onRetry = { viewModel.retryLastTurn() },
                        onUpdateKey = onOpenSettings,
                        onDismiss = { viewModel.dismissErrorBanner() }
                    )
                }
            }

            // Bottom Extra-Rounded Pill `Ask Gemini` Bar
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(BalloonColors.OledBlack)
                    .pointerInput(Unit) {
                        awaitPointerEventScope {
                            while (true) {
                                val ev = awaitPointerEvent(PointerEventPass.Initial)
                                if (ev.changes.any { it.changedToDown() } && activeSelectionOwnerId != null) {
                                    selectionDismissSignal++
                                    activeSelectionOwnerId = null
                                }
                            }
                        }
                    }
                    .padding(horizontal = 16.dp, vertical = 8.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                AnimatedVisibility(visible = replyExcerpt != null) {
                    replyExcerpt?.let { excerpt ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(bottom = 8.dp)
                                .clip(RoundedCornerShape(16.dp))
                                .background(Color(0xFF16171C))
                                .border(1.dp, Color(0xFF2B2D36), RoundedCornerShape(16.dp))
                                .padding(horizontal = 12.dp, vertical = 9.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Outlined.Reply,
                                contentDescription = null,
                                tint = BalloonColors.TextSecondary,
                                modifier = Modifier.size(16.dp)
                            )
                            Text(
                                text = excerpt.replace("\n", " "),
                                color = Color(0xFFD1D5DB),
                                fontSize = 13.sp,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f)
                            )
                            Icon(
                                imageVector = Icons.Outlined.Close,
                                contentDescription = "Cancel reply",
                                tint = BalloonColors.TextMuted,
                                modifier = Modifier
                                    .size(16.dp)
                                    .clickable { replyExcerpt = null }
                            )
                        }
                    }
                }

                AnimatedVisibility(visible = showInputPlusMenu) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(bottom = 8.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        QuickInputChip("Paste clipboard") {
                            val clip = clipboard.getText()?.text.orEmpty()
                            if (clip.isNotBlank()) {
                                inputText = if (inputText.isBlank()) clip else "$inputText\n$clip"
                            }
                            showInputPlusMenu = false
                        }
                        QuickInputChip("Code block ```") {
                            inputText = if (inputText.isBlank()) "```\n\n```" else "$inputText\n```\n```"
                            showInputPlusMenu = false
                        }
                        QuickInputChip("LaTeX \$\$") {
                            inputText = if (inputText.isBlank()) "\$\$  \$\$" else "$inputText \$\$  \$\$"
                            showInputPlusMenu = false
                        }
                    }
                }

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 54.dp, max = 136.dp)
                        .clip(BalloonShapes.PillInput)
                        .background(BalloonColors.SurfaceInput)
                        .border(1.dp, BalloonColors.BorderHairline, BalloonShapes.PillInput)
                        .padding(start = 10.dp, end = 8.dp, top = 7.dp, bottom = 7.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(
                        onClick = { showInputPlusMenu = !showInputPlusMenu },
                        modifier = Modifier.size(36.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Add,
                            contentDescription = "Insert format or clipboard",
                            tint = BalloonColors.TextSecondary,
                            modifier = Modifier.size(22.dp)
                        )
                    }

                    Spacer(modifier = Modifier.width(4.dp))

                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .padding(vertical = 4.dp),
                        contentAlignment = Alignment.CenterStart
                    ) {
                        if (inputText.isEmpty()) {
                            Text(
                                text = "Ask Gemini",
                                color = BalloonColors.TextMuted,
                                fontSize = 15.sp
                            )
                        }
                        BasicTextField(
                            value = inputText,
                            onValueChange = { inputText = it },
                            maxLines = 5,
                            textStyle = TextStyle(
                                color = BalloonColors.TextPrimary,
                                fontSize = 15.sp,
                                lineHeight = 21.sp
                            ),
                            cursorBrush = SolidColor(BalloonColors.AccentBlue),
                            modifier = Modifier.fillMaxWidth()
                        )
                    }

                    IconButton(
                        onClick = {
                            val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
                                putExtra(
                                    RecognizerIntent.EXTRA_LANGUAGE_MODEL,
                                    RecognizerIntent.LANGUAGE_MODEL_FREE_FORM
                                )
                                putExtra(RecognizerIntent.EXTRA_PROMPT, "Speak to Gemini Helium")
                            }
                            runCatching { speechLauncher.launch(intent) }
                        },
                        modifier = Modifier.size(36.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.MicNone,
                            contentDescription = "Voice dictation",
                            tint = BalloonColors.TextSecondary,
                            modifier = Modifier.size(20.dp)
                        )
                    }

                    Spacer(modifier = Modifier.width(4.dp))

                    val hasTypedText = inputText.isNotBlank()
                    Box(
                        modifier = Modifier
                            .size(38.dp)
                            .clip(CircleShape)
                            .background(BalloonColors.AccentBlue)
                            .clickable {
                                when {
                                    isStreaming -> viewModel.cancelStreaming()
                                    hasTypedText -> {
                                        val promptToSend = inputText
                                        val activeReply = replyExcerpt
                                        inputText = ""
                                        replyExcerpt = null
                                        showInputPlusMenu = false
                                        viewModel.sendMessage(promptToSend, activeReply)
                                    }
                                    else -> {
                                        val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
                                            putExtra(
                                                RecognizerIntent.EXTRA_LANGUAGE_MODEL,
                                                RecognizerIntent.LANGUAGE_MODEL_FREE_FORM
                                            )
                                        }
                                        runCatching { speechLauncher.launch(intent) }
                                    }
                                }
                            },
                        contentAlignment = Alignment.Center
                    ) {
                        when {
                            isStreaming -> {
                                Icon(
                                    imageVector = Icons.Outlined.Stop,
                                    contentDescription = "Stop generating",
                                    tint = Color.White,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                            hasTypedText -> {
                                Icon(
                                    imageVector = Icons.Outlined.ArrowUpward,
                                    contentDescription = "Send",
                                    tint = Color.White,
                                    modifier = Modifier.size(19.dp)
                                )
                            }
                            else -> {
                                WaveformVoiceGlyph()
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(6.dp))

                Text(
                    text = "Gemini is AI and can make mistakes.",
                    color = BalloonColors.TextMuted,
                    fontSize = 11.sp
                )
            }
        }

        AnimatedVisibility(
            visible = transientFeedback != null,
            modifier = Modifier
                .align(Alignment.TopCenter)
                .padding(top = 66.dp)
        ) {
            Box(
                modifier = Modifier
                    .clip(CircleShape)
                    .background(BalloonColors.SurfacePopover)
                    .border(1.dp, BalloonColors.ValidatedGreen.copy(alpha = 0.6f), CircleShape)
                    .padding(horizontal = 16.dp, vertical = 8.dp)
            ) {
                Text(
                    text = transientFeedback.orEmpty(),
                    color = BalloonColors.ValidatedGreen,
                    fontSize = 12.5.sp,
                    fontWeight = FontWeight.SemiBold
                )
            }
        }

        // Center Header Dropdown: Sole model `Gemini Helium` ONLY (no folder list!)
        if (showModelFolderDropdown) {
            Popup(
                alignment = Alignment.TopCenter,
                offset = IntOffset(0, with(density) { 58.dp.toPx().toInt() }),
                properties = PopupProperties(focusable = true),
                onDismissRequest = { showModelFolderDropdown = false }
            ) {
                Column(
                    modifier = Modifier
                        .width(240.dp)
                        .clip(RoundedCornerShape(18.dp))
                        .background(BalloonColors.SurfacePopover)
                        .border(1.dp, BalloonColors.BorderHairline, RoundedCornerShape(18.dp))
                        .padding(vertical = 12.dp)
                ) {
                    Text(
                        text = "Model",
                        color = BalloonColors.TextMuted,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 2.dp)
                    )
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { showModelFolderDropdown = false }
                            .padding(horizontal = 16.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column {
                            Text(
                                text = "Gemini Helium",
                                color = Color.White,
                                fontSize = 14.5.sp,
                                fontWeight = FontWeight.SemiBold
                            )
                            Text(
                                text = "1M context • Reasoning enabled",
                                color = BalloonColors.TextSecondary,
                                fontSize = 11.5.sp
                            )
                        }
                        Icon(
                            imageVector = Icons.Outlined.Check,
                            contentDescription = "Active",
                            tint = BalloonColors.AccentBlueLight,
                            modifier = Modifier.size(17.dp)
                        )
                    }
                }
            }
        }

        if (showContextPopover) {
            val chatContextUsedTokens = remember(messages) {
                val lastModelTurn = messages.lastOrNull { it.role == "model" && (it.promptTokens > 0 || it.tokensUsed > 0) }
                if (lastModelTurn != null) {
                    val lastTotal = if (lastModelTurn.promptTokens > 0) {
                        lastModelTurn.promptTokens.toLong() + lastModelTurn.outputTokens.toLong()
                    } else {
                        lastModelTurn.tokensUsed.toLong()
                    }
                    // Include any user messages sent after that last model turn
                    val trailingUser = messages.filter { it.id > lastModelTurn.id }
                        .sumOf { it.tokensUsed.toLong().coerceAtLeast((it.content.length / 4L).coerceAtLeast(1L)) }
                    lastTotal + trailingUser
                } else {
                    messages.sumOf { it.tokensUsed.toLong().coerceAtLeast((it.content.length / 4L).coerceAtLeast(1L)) }
                }
            }
            ContextAndPrepromptPopover(
                chatContextTokensUsed = chatContextUsedTokens,
                maxOutputTokens = effectiveMaxTokens,
                persistentContext = effectivePersistentContext,
                attachedFolderName = attachedFolder?.name,
                preprompts = preprompts,
                activePrepromptId = effectivePrepromptId,
                offset = IntOffset(
                    x = -with(density) { 14.dp.toPx().toInt() },
                    y = with(density) { 58.dp.toPx().toInt() }
                ),
                onDismiss = { showContextPopover = false },
                onTokenLimitChange = viewModel::updateTokenLimit,
                onPersistentContextChange = viewModel::updatePersistentContext,
                onSelectPreprompt = viewModel::selectPreprompt,
                onMorePrepromptsClick = {
                    showContextPopover = false
                    showPrepromptsSheet = true
                }
            )
        }

        pendingSave?.let { req ->
            SaveToFolderAnchoredPopup(
                folders = folders,
                offset = req.anchorOffset,
                onDismiss = { pendingSave = null },
                onSelectFolder = { chosen ->
                    viewModel.saveItemToFolder(
                        folderId = chosen.folder.id,
                        folderName = chosen.folder.name,
                        sourceMessageId = req.sourceMessageId,
                        content = req.content,
                        explicitType = req.explicitType
                    )
                    pendingSave = null
                },
                onCreateNewFolderClick = {
                    showCreateFolderSheet = true
                }
            )
        }

        activeGoogleSearch?.let { googleReq ->
            GoogleMiniWindowPopup(
                query = googleReq.query,
                anchorRectInRoot = googleReq.anchorRectInRoot,
                rootOrigin = rootOrigin,
                onDismiss = {
                    activeGoogleSearch = null
                    selectionDismissSignal++
                    activeSelectionOwnerId = null
                },
                onClipCaptured = { bitmap, initialQuery, sourceUrl ->
                    val srcMsgId = googleReq.sourceMessageId
                    activeGoogleSearch = null
                    selectionDismissSignal++
                    activeSelectionOwnerId = null
                    activeClipSession = ClipEditSession(
                        bitmap = bitmap,
                        initialQuery = initialQuery,
                        sourceUrl = sourceUrl,
                        sourceMessageId = srcMsgId
                    )
                }
            )
        }
    }

    activeClipSession?.let { session ->
        ClipAndEditModal(
            capturedBitmap = session.bitmap,
            initialQuery = session.initialQuery,
            sourceUrl = session.sourceUrl,
            folders = folders,
            initialFolderId = effectiveAttachedFolderId,
            onDismiss = { activeClipSession = null },
            onCreateNewFolder = { showCreateFolderSheet = true },
            onSaveClip = { folderId, folderName, title, ocrText, imagePath, sourceUrl ->
                activeClipSession = null
                viewModel.saveClippedImageToFolder(
                    folderId = folderId,
                    folderName = folderName,
                    sourceMessageId = session.sourceMessageId,
                    title = title,
                    ocrText = ocrText,
                    imagePath = imagePath,
                    sourceUrl = sourceUrl
                )
            }
        )
    }

    if (showPrepromptsSheet) {
        PrepromptsSelectionModalSheet(
            preprompts = preprompts,
            activePrepromptId = effectivePrepromptId,
            onDismiss = { showPrepromptsSheet = false },
            onSelectPreprompt = viewModel::selectPreprompt,
            onOpenCreatePreprompt = {
                showPrepromptsSheet = false
                showCreatePrepromptSheet = true
            }
        )
    }

    if (showCreatePrepromptSheet) {
        CreatePrepromptModalSheet(
            onDismiss = { showCreatePrepromptSheet = false },
            onSave = { title, iconKey, script, setForChat ->
                showCreatePrepromptSheet = false
                viewModel.createCustomPreprompt(title, iconKey, script, setForChat)
            }
        )
    }

    if (showCreateFolderSheet) {
        val capturedPending = pendingSave
        CreateFolderModalSheet(
            onDismiss = { showCreateFolderSheet = false },
            onCreate = { name, sticker, folderTheme ->
                showCreateFolderSheet = false
                pendingSave = null
                viewModel.createFolderAndSavePending(
                    name = name,
                    stickerKey = sticker,
                    cardThemeKey = folderTheme,
                    glassTintKey = folderTheme,
                    pendingContent = capturedPending?.content,
                    pendingMessageId = capturedPending?.sourceMessageId,
                    pendingType = capturedPending?.explicitType
                )
            }
        )
    }
    // Edit & Re-ask User Message Modal Sheet
    editingUserMessage?.let { msgToEdit ->
        val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        var draftEdit by remember(msgToEdit.id) { mutableStateOf(msgToEdit.content) }

        ModalBottomSheet(
            onDismissRequest = { editingUserMessage = null },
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
                    text = "Edit Message & Re-ask",
                    color = BalloonColors.TextPrimary,
                    fontSize = 17.sp,
                    fontWeight = FontWeight.Bold
                )

                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 104.dp, max = 220.dp)
                        .clip(RoundedCornerShape(22.dp))
                        .background(BalloonColors.SurfaceSheetInput)
                        .border(1.dp, BalloonColors.BorderHairline, RoundedCornerShape(22.dp))
                        .padding(16.dp)
                ) {
                    BasicTextField(
                        value = draftEdit,
                        onValueChange = { draftEdit = it },
                        textStyle = TextStyle(
                            color = BalloonColors.TextPrimary,
                            fontSize = 15.5.sp,
                            lineHeight = 23.sp
                        ),
                        cursorBrush = SolidColor(BalloonColors.AccentBlue),
                        modifier = Modifier.fillMaxWidth()
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Button(
                        onClick = { editingUserMessage = null },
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
                            val updated = draftEdit.trim()
                            editingUserMessage = null
                            if (updated.isNotEmpty()) {
                                viewModel.editUserMessageAndReask(msgToEdit.id, updated)
                            }
                        },
                        enabled = draftEdit.isNotBlank(),
                        shape = BalloonShapes.PillInput,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = BalloonColors.AccentBlue,
                            contentColor = Color.White
                        ),
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                    ) {
                        Text("Update & Re-ask", fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
                    }
                }

                Spacer(modifier = Modifier.height(8.dp))
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun UserMessageBubble(
    text: String,
    onCopy: () -> Unit,
    onEditAndReask: () -> Unit
) {
    var showActionMenu by remember { mutableStateOf(false) }

    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.End
    ) {
        Box {
            Box(
                modifier = Modifier
                    .widthIn(max = 312.dp)
                    .clip(RoundedCornerShape(24.dp))
                    .background(Color(0xFF17181C))
                    .combinedClickable(
                        onClick = {},
                        onLongClick = { showActionMenu = true }
                    )
                    .padding(horizontal = 20.dp, vertical = 14.dp)
            ) {
                Text(
                    text = text,
                    color = Color(0xFFF3F4F6),
                    fontSize = 16.5.sp,
                    lineHeight = 24.sp
                )
            }

            if (showActionMenu) {
                Popup(
                    alignment = Alignment.TopEnd,
                    offset = IntOffset(0, -148),
                    properties = PopupProperties(focusable = true),
                    onDismissRequest = { showActionMenu = false }
                ) {
                    val menuShape = RoundedCornerShape(14.dp)
                    Row(
                        modifier = Modifier
                            .clip(menuShape)
                            .background(Color(0xFF18191E))
                            .border(1.dp, Color(0xFF2E3038), menuShape)
                            .padding(horizontal = 4.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            modifier = Modifier
                                .clip(RoundedCornerShape(10.dp))
                                .clickable {
                                    showActionMenu = false
                                    onEditAndReask()
                                }
                                .padding(horizontal = 12.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.Edit,
                                contentDescription = "Edit & Re-ask",
                                tint = Color(0xFFE5E7EB),
                                modifier = Modifier.size(15.dp)
                            )
                            Text(
                                text = "Edit",
                                color = Color.White,
                                fontSize = 13.sp,
                                fontWeight = FontWeight.Medium
                            )
                        }

                        Box(
                            modifier = Modifier
                                .width(1.dp)
                                .height(16.dp)
                                .background(Color(0xFF2C2E36))
                        )

                        Row(
                            modifier = Modifier
                                .clip(RoundedCornerShape(10.dp))
                                .clickable {
                                    showActionMenu = false
                                    onCopy()
                                }
                                .padding(horizontal = 12.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.ContentCopy,
                                contentDescription = "Copy",
                                tint = BalloonColors.TextSecondary,
                                modifier = Modifier.size(14.dp)
                            )
                            Text(
                                text = "Copy",
                                color = Color(0xFFD1D5DB),
                                fontSize = 13.sp,
                                fontWeight = FontWeight.Medium
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun AiMessageItem(
    message: MessageEntity,
    isSavePopupActive: Boolean,
    activeSelectionOwnerId: Long?,
    dismissSignal: Int,
    suppressSelectionToolbar: Boolean,
    temporaryHighlightText: String?,
    onClaimSelectionOwner: (Long?) -> Unit,
    onGoogleExcerpt: (String, Rect) -> Unit,
    onReplyToExcerpt: (String) -> Unit,
    onThumbUp: () -> Unit,
    onThumbDown: () -> Unit,
    onShare: () -> Unit,
    onOpenSavePopup: (Offset) -> Unit,
    onSaveSelectedExcerpt: (String, String?) -> Unit
) {
    var saveButtonPos by remember { mutableStateOf(Offset.Zero) }

    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        SelectableAiMessageBody(
            messageId = message.id,
            markdown = message.content,
            activeSelectionOwnerId = activeSelectionOwnerId,
            dismissSignal = dismissSignal,
            suppressSelectionToolbar = suppressSelectionToolbar,
            temporaryHighlightText = temporaryHighlightText,
            onClaimSelectionOwner = onClaimSelectionOwner,
            onGoogleExcerpt = onGoogleExcerpt,
            onReplyToExcerpt = onReplyToExcerpt,
            onSaveExcerptToFolder = onSaveSelectedExcerpt
        )

        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Icon(
                imageVector = Icons.Outlined.ThumbUp,
                contentDescription = "Helpful",
                tint = if (message.feedback == 1) BalloonColors.AccentBlueLight else BalloonColors.TextSecondary,
                modifier = Modifier
                    .size(18.dp)
                    .clickable(onClick = onThumbUp)
            )

            Icon(
                imageVector = Icons.Outlined.ThumbDown,
                contentDescription = "Not helpful",
                tint = if (message.feedback == -1) BalloonColors.ErrorRed else BalloonColors.TextSecondary,
                modifier = Modifier
                    .size(18.dp)
                    .clickable(onClick = onThumbDown)
            )

            Icon(
                imageVector = Icons.Outlined.Share,
                contentDescription = "Share",
                tint = BalloonColors.TextSecondary,
                modifier = Modifier
                    .size(18.dp)
                    .clickable(onClick = onShare)
            )

            Row(
                modifier = Modifier
                    .onGloballyPositioned { coords ->
                        saveButtonPos = coords.positionInRoot()
                    }
                    .clip(CircleShape)
                    .background(
                        if (isSavePopupActive) Color(0xFF1A253B) else Color(0xFF171920)
                    )
                    .border(
                        width = 1.dp,
                        color = if (isSavePopupActive) BalloonColors.AccentBlue else Color(0xFF2B2E39),
                        shape = CircleShape
                    )
                    .clickable { onOpenSavePopup(saveButtonPos) }
                    .padding(horizontal = 13.dp, vertical = 7.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Icon(
                    imageVector = Icons.Outlined.Folder,
                    contentDescription = null,
                    tint = if (isSavePopupActive) BalloonColors.AccentBlueLight else BalloonColors.TextSecondary,
                    modifier = Modifier.size(15.dp)
                )
                Text(
                    text = "Save to folder",
                    color = Color(0xFFE5E7EB),
                    fontSize = 12.5.sp,
                    fontWeight = FontWeight.Medium
                )
            }
        }
    }
}

@Composable
private fun WaveformVoiceGlyph() {
    Canvas(modifier = Modifier.size(16.dp)) {
        val w = size.width
        val h = size.height
        val barWidth = 2.dp.toPx()
        val xs = listOf(w * 0.22f, w * 0.50f, w * 0.78f)
        val heights = listOf(h * 0.42f, h * 0.78f, h * 0.52f)
        xs.zip(heights).forEach { (x, barH) ->
            drawLine(
                color = Color.White,
                start = Offset(x, (h - barH) / 2f),
                end = Offset(x, (h + barH) / 2f),
                strokeWidth = barWidth,
                cap = StrokeCap.Round
            )
        }
    }
}

@Composable
private fun QuickInputChip(label: String, onClick: () -> Unit) {
    Box(
        modifier = Modifier
            .clip(CircleShape)
            .background(BalloonColors.SurfaceElevated)
            .border(1.dp, BalloonColors.BorderHairline, CircleShape)
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 6.dp)
    ) {
        Text(
            text = label,
            color = BalloonColors.TextSecondary,
            fontSize = 12.sp,
            fontWeight = FontWeight.Medium
        )
    }
}

@Composable
private fun ErrorActionBanner(
    banner: ChatErrorBanner,
    onRetry: () -> Unit,
    onUpdateKey: () -> Unit,
    onDismiss: () -> Unit
) {
    val (message, actionLabel, onAction) = when (banner) {
        is ChatErrorBanner.RateLimit -> Triple(banner.message, "Retry", onRetry)
        is ChatErrorBanner.InvalidKey -> Triple(banner.message, "Update Key", onUpdateKey)
        is ChatErrorBanner.General -> Triple(banner.message, "Retry", onRetry)
    }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 6.dp)
            .clip(RoundedCornerShape(18.dp))
            .background(Color(0xFF1E1619))
            .border(1.dp, BalloonColors.ErrorRed.copy(alpha = 0.45f), RoundedCornerShape(18.dp))
            .padding(horizontal = 14.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Text(
            text = message,
            color = Color(0xFFFECACA),
            fontSize = 12.5.sp,
            lineHeight = 17.sp,
            modifier = Modifier.weight(1f)
        )

        Box(
            modifier = Modifier
                .clip(CircleShape)
                .background(BalloonColors.AccentBlue)
                .clickable { onAction() }
                .padding(horizontal = 12.dp, vertical = 6.dp)
        ) {
            Text(
                text = actionLabel,
                color = Color.White,
                fontSize = 12.sp,
                fontWeight = FontWeight.SemiBold
            )
        }

        Text(
            text = "✕",
            color = BalloonColors.TextSecondary,
            fontSize = 13.sp,
            modifier = Modifier
                .clickable { onDismiss() }
                .padding(4.dp)
        )
    }
}
