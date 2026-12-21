package com.balloon.vault.ui.components

import android.annotation.SuppressLint
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas as AndroidCanvas
import android.graphics.Matrix
import android.graphics.Paint as AndroidPaint
import android.graphics.Path as AndroidPath
import android.net.Uri
import android.webkit.WebResourceRequest
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.browser.customtabs.CustomTabsIntent
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.Redo
import androidx.compose.material.icons.automirrored.rounded.Undo
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.ArrowUpward
import androidx.compose.material.icons.outlined.AutoFixOff
import androidx.compose.material.icons.outlined.BorderColor
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.ContentCut
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.Folder
import androidx.compose.material.icons.outlined.MoreHoriz
import androidx.compose.material.icons.outlined.OpenInFull
import androidx.compose.material.icons.outlined.RotateRight
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.ui.window.Popup
import androidx.compose.ui.window.PopupProperties
import androidx.webkit.WebSettingsCompat
import androidx.webkit.WebViewFeature
import com.balloon.vault.data.local.FolderWithCount
import com.balloon.vault.ui.theme.BalloonColors
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.text.TextRecognition
import com.google.mlkit.vision.text.latin.TextRecognizerOptions
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import kotlin.coroutines.resume
import kotlin.math.abs
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

// Pre-cached Liquid Glass brushes for zero-allocation 60/120fps rendering
private val ClipGlassFill = Brush.verticalGradient(
    colors = listOf(Color(0xE81A1C23), Color(0xF5101116))
)

private val ClipGlassRim = Brush.verticalGradient(
    colors = listOf(
        Color.White.copy(alpha = 0.28f),
        Color.White.copy(alpha = 0.08f),
        Color.White.copy(alpha = 0.16f)
    )
)

private val ClipPillFill = Brush.verticalGradient(
    colors = listOf(Color(0xD920222C), Color(0xEC121319))
)

/**
 * Floating Quick-Google Mini-Window anchored above (or below) the selected text in Active Chat.
 * Uses Balloon's dark Liquid Glass gradients + 1.dp white-alpha rim (zero real-time blur lag).
 */
@SuppressLint("SetJavaScriptEnabled")
@Composable
fun GoogleMiniWindowPopup(
    query: String,
    anchorRectInRoot: Rect,
    rootOrigin: Offset,
    onDismiss: () -> Unit,
    onClipCaptured: (bitmap: Bitmap, initialQuery: String, sourceUrl: String) -> Unit
) {
    val context = LocalContext.current
    val density = LocalDensity.current
    val config = LocalConfiguration.current

    val initialUrl = remember(query) {
        "https://www.google.com/search?q=${Uri.encode(query.trim())}"
    }
    var currentUrl by remember(initialUrl) { mutableStateOf(initialUrl) }
    var isPageLoading by remember { mutableStateOf(true) }
    var webViewRef by remember { mutableStateOf<WebView?>(null) }

    val screenWdp = config.screenWidthDp.dp
    val screenHdp = config.screenHeightDp.dp
    val popupWidthDp = screenWdp * 0.91f
    val popupHeightDp = (screenHdp * 0.46f).coerceIn(310.dp, 460.dp)

    val screenWPx = with(density) { screenWdp.toPx() }
    val screenHPx = with(density) { screenHdp.toPx() }
    val popupWPx = with(density) { popupWidthDp.toPx() }
    val popupHPx = with(density) { popupHeightDp.toPx() }
    val topBarSafePx = with(density) { 64.dp.toPx() }
    val marginPx = with(density) { 12.dp.toPx() }

    val anchorTopLocal = anchorRectInRoot.top - rootOrigin.y
    val anchorBottomLocal = anchorRectInRoot.bottom - rootOrigin.y

    val popupX = ((screenWPx - popupWPx) / 2f).roundToInt().coerceAtLeast(0)
    // Prefer anchoring above the selected word; auto-flip below if near the top bar
    val canFitAbove = (anchorTopLocal - popupHPx - marginPx) >= topBarSafePx
    val popupY = if (canFitAbove) {
        (anchorTopLocal - popupHPx - marginPx).roundToInt().coerceAtLeast(topBarSafePx.roundToInt())
    } else {
        val belowY = (anchorBottomLocal + marginPx).roundToInt()
        val maxY = (screenHPx - popupHPx - with(density) { 92.dp.toPx() }).roundToInt().coerceAtLeast(topBarSafePx.roundToInt())
        belowY.coerceAtMost(maxY)
    }

    DisposableEffect(Unit) {
        onDispose {
            webViewRef?.let { wv ->
                runCatching {
                    wv.stopLoading()
                    wv.clearHistory()
                    wv.destroy()
                }
            }
            webViewRef = null
        }
    }

    Popup(
        alignment = Alignment.TopStart,
        offset = IntOffset(popupX, popupY),
        properties = PopupProperties(
            focusable = true,
            dismissOnBackPress = true,
            dismissOnClickOutside = true
        ),
        onDismissRequest = onDismiss
    ) {
        val shape = RoundedCornerShape(22.dp)
        Column(
            modifier = Modifier
                .width(popupWidthDp)
                .height(popupHeightDp)
                .graphicsLayer()
                .clip(shape)
                .background(ClipGlassFill)
                .border(1.dp, ClipGlassRim, shape)
        ) {
            // Compact 42.dp Header: Google G + truncated url + Clip pill + Expand (↗) + Close (×)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(42.dp)
                    .background(Color(0xFF15171D))
                    .padding(horizontal = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(7.dp)
            ) {
                GoogleEmblemBadge(modifier = Modifier.size(20.dp))

                Text(
                    text = currentUrl
                        .removePrefix("https://www.")
                        .removePrefix("https://")
                        .removePrefix("http://"),
                    color = Color(0xFFD1D5DB),
                    fontSize = 12.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )

                // Dark Liquid Glass Clip pill button (scissors + "Clip")
                Row(
                    modifier = Modifier
                        .graphicsLayer()
                        .clip(CircleShape)
                        .background(ClipPillFill)
                        .background(
                            Brush.verticalGradient(
                                listOf(Color.White.copy(alpha = 0.08f), Color.Transparent)
                            )
                        )
                        .border(1.dp, ClipGlassRim, CircleShape)
                        .clickable {
                            val wv = webViewRef
                            if (wv != null && wv.width > 0 && wv.height > 0) {
                                val bmp = captureWebViewBitmap(wv)
                                if (bmp != null) {
                                    onClipCaptured(bmp, query.trim(), currentUrl)
                                }
                            }
                        }
                        .padding(horizontal = 10.dp, vertical = 5.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Icon(
                        imageVector = Icons.Outlined.ContentCut,
                        contentDescription = "Clip WebView",
                        tint = Color.White,
                        modifier = Modifier.size(13.dp)
                    )
                    Text(
                        text = "Clip",
                        color = Color.White,
                        fontSize = 11.5.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                }

                // Expand (↗) in Chrome Custom Tab
                Box(
                    modifier = Modifier
                        .size(28.dp)
                        .clip(CircleShape)
                        .clickable {
                            openInChromeCustomTab(context, currentUrl)
                        },
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Outlined.OpenInFull,
                        contentDescription = "Open in browser",
                        tint = Color(0xFFD1D5DB),
                        modifier = Modifier.size(15.dp)
                    )
                }

                // Close (×)
                Box(
                    modifier = Modifier
                        .size(28.dp)
                        .clip(CircleShape)
                        .clickable { onDismiss() },
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Close,
                        contentDescription = "Close mini-window",
                        tint = Color(0xFFD1D5DB),
                        modifier = Modifier.size(16.dp)
                    )
                }
            }

            if (isPageLoading) {
                LinearProgressIndicator(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(2.dp),
                    color = BalloonColors.AccentBlue,
                    trackColor = Color(0xFF1F222C)
                )
            } else {
                HorizontalDivider(color = Color.White.copy(alpha = 0.08f), thickness = 1.dp)
            }

            // Embedded WebView (mounted only while popup is active)
            AndroidView(
                factory = { ctx ->
                    WebView(ctx).apply {
                        setBackgroundColor(0xFF101216.toInt())
                        settings.javaScriptEnabled = true
                        settings.domStorageEnabled = true
                        settings.useWideViewPort = true
                        settings.loadWithOverviewMode = true
                        settings.builtInZoomControls = false
                        settings.displayZoomControls = false
                        if (WebViewFeature.isFeatureSupported(WebViewFeature.ALGORITHMIC_DARKENING)) {
                            WebSettingsCompat.setAlgorithmicDarkeningAllowed(settings, true)
                        }
                        webViewClient = object : WebViewClient() {
                            override fun shouldOverrideUrlLoading(
                                view: WebView?,
                                request: WebResourceRequest?
                            ): Boolean {
                                val nextUrl = request?.url?.toString() ?: return false
                                if (nextUrl.startsWith("http://") || nextUrl.startsWith("https://")) {
                                    currentUrl = nextUrl
                                    return false
                                }
                                return true
                            }

                            override fun onPageStarted(view: WebView?, url: String?, favicon: Bitmap?) {
                                isPageLoading = true
                                if (!url.isNullOrBlank()) currentUrl = url
                            }

                            override fun onPageFinished(view: WebView?, url: String?) {
                                isPageLoading = false
                                if (!url.isNullOrBlank()) currentUrl = url
                            }
                        }
                        loadUrl(initialUrl)
                        webViewRef = this
                    }
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
                    .background(Color(0xFF101216))
            )
        }
    }
}

private fun captureWebViewBitmap(webView: WebView): Bitmap? {
    val w = webView.width
    val h = webView.height
    if (w <= 0 || h <= 0) return null
    return runCatching {
        val bitmap = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val canvas = AndroidCanvas(bitmap)
        canvas.drawColor(0xFF101216.toInt())
        canvas.translate(-webView.scrollX.toFloat(), -webView.scrollY.toFloat())
        webView.draw(canvas)
        bitmap
    }.getOrNull()
}

fun openInChromeCustomTab(context: Context, url: String) {
    val uri = Uri.parse(url)
    runCatching {
        val customTabsIntent = CustomTabsIntent.Builder()
            .setShowTitle(true)
            .build()
        customTabsIntent.launchUrl(context, uri)
    }.onFailure {
        runCatching {
            context.startActivity(Intent(Intent.ACTION_VIEW, uri))
        }
    }
}

@Composable
private fun GoogleEmblemBadge(modifier: Modifier = Modifier) {
    Box(
        modifier = modifier
            .clip(CircleShape)
            .background(Color.White),
        contentAlignment = Alignment.Center
    ) {
        Canvas(modifier = Modifier.fillMaxSize().padding(3.dp)) {
            val stroke = size.minDimension * 0.22f
            val inset = stroke / 2f
            val arcSize = Size(size.width - stroke, size.height - stroke)
            val topLeft = Offset(inset, inset)
            // Red top arc
            drawArc(
                color = Color(0xFFEA4335),
                startAngle = -145f,
                sweepAngle = 105f,
                useCenter = false,
                topLeft = topLeft,
                size = arcSize,
                style = Stroke(width = stroke, cap = StrokeCap.Butt)
            )
            // Yellow left arc
            drawArc(
                color = Color(0xFFFBBC05),
                startAngle = 145f,
                sweepAngle = 70f,
                useCenter = false,
                topLeft = topLeft,
                size = arcSize,
                style = Stroke(width = stroke, cap = StrokeCap.Butt)
            )
            // Green bottom arc
            drawArc(
                color = Color(0xFF34A853),
                startAngle = 40f,
                sweepAngle = 105f,
                useCenter = false,
                topLeft = topLeft,
                size = arcSize,
                style = Stroke(width = stroke, cap = StrokeCap.Butt)
            )
            // Blue right arc + crossbar
            drawArc(
                color = Color(0xFF4285F4),
                startAngle = -5f,
                sweepAngle = 50f,
                useCenter = false,
                topLeft = topLeft,
                size = arcSize,
                style = Stroke(width = stroke, cap = StrokeCap.Butt)
            )
            drawLine(
                color = Color(0xFF4285F4),
                start = Offset(size.width * 0.50f, size.height * 0.52f),
                end = Offset(size.width * 0.94f, size.height * 0.52f),
                strokeWidth = stroke,
                cap = StrokeCap.Butt
            )
        }
    }
}

// =========================================================================
// 2. DEDICATED FULL-SCREEN "Clip & Edit" MODAL (Pure OLED #000000)
// =========================================================================

private enum class ClipEditTab(val label: String) {
    Crop("Crop"),
    Draw("Draw"),
    Highlight("Highlight"),
    Folders("Folders")
}

private enum class CropAspectMode(val label: String, val ratio: Float?) {
    Free("Free", null),
    Original("Original", -1f),
    Square("1:1", 1f),
    Wide("16:9", 16f / 9f)
}

private enum class CropDragHandle {
    None, TopLeft, TopRight, BottomLeft, BottomRight, Top, Bottom, Left, Right, Move
}

private data class ClipStroke(
    val points: List<Offset>, // Normalized [0f..1f] relative to full image bounds
    val color: Color,
    val widthFraction: Float, // Fraction of image minDimension
    val alpha: Float,
    val isHighlight: Boolean
)

@Composable
fun ClipAndEditModal(
    capturedBitmap: Bitmap,
    initialQuery: String,
    sourceUrl: String,
    folders: List<FolderWithCount>,
    initialFolderId: Long?,
    onDismiss: () -> Unit,
    onCreateNewFolder: () -> Unit,
    onSaveClip: (
        folderId: Long,
        folderName: String,
        title: String,
        ocrText: String,
        imagePath: String,
        sourceUrl: String
    ) -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var activeTab by remember { mutableStateOf(ClipEditTab.Crop) }
    var rotationDegrees by remember { mutableIntStateOf(0) }
    var aspectMode by remember { mutableStateOf(CropAspectMode.Free) }

    // Active rotated bitmap (memoized so Compose never re-rotates on every frame)
    val workingBitmap = remember(capturedBitmap, rotationDegrees) {
        if (rotationDegrees % 360 == 0) {
            capturedBitmap
        } else {
            rotateBitmap(capturedBitmap, rotationDegrees.toFloat())
        }
    }
    val workingImageBitmap = remember(workingBitmap) { workingBitmap.asImageBitmap() }

    // Normalized crop rect [0f..1f]
    var cropLeft by remember { mutableFloatStateOf(0.03f) }
    var cropTop by remember { mutableFloatStateOf(0.03f) }
    var cropRight by remember { mutableFloatStateOf(0.97f) }
    var cropBottom by remember { mutableFloatStateOf(0.97f) }

    // Draw & Highlight state + Undo/Redo stack
    val strokes = remember { mutableStateListOf<ClipStroke>() }
    val undoStack = remember { mutableStateListOf<List<ClipStroke>>() }
    val redoStack = remember { mutableStateListOf<List<ClipStroke>>() }
    var liveStrokePoints by remember { mutableStateOf<List<Offset>>(emptyList()) }

    var isPenEraser by remember { mutableStateOf(false) }
    var penSizeIndex by remember { mutableIntStateOf(1) } // 0=small, 1=med, 2=large
    var penColor by remember { mutableStateOf(Color(0xFFFACC15)) } // Yellow default

    var isHighlightEraser by remember { mutableStateOf(false) }
    var highlightOpacityIndex by remember { mutableIntStateOf(1) } // 0=0.22f, 1=0.35f, 2=0.50f
    var highlightColor by remember { mutableStateOf(Color(0xFFFACC15)) }

    val penSizes = remember { listOf(0.0055f, 0.0095f, 0.015f) }
    val penColors = remember {
        listOf(Color(0xFFFACC15), Color(0xFF3B82F6), Color(0xFFEF4444), Color(0xFFFFFFFF))
    }
    val highlightOpacities = remember { listOf(0.22f, 0.35f, 0.50f) }
    val highlightColors = remember {
        listOf(Color(0xFFFACC15), Color(0xFF22C55E), Color(0xFF3B82F6), Color(0xFFEF4444))
    }

    var selectedFolderId by remember(folders, initialFolderId) {
        mutableStateOf(
            folders.firstOrNull { it.folder.id == initialFolderId }?.folder?.id
                ?: folders.firstOrNull()?.folder?.id
        )
    }
    val selectedFolder = remember(folders, selectedFolderId) {
        folders.firstOrNull { it.folder.id == selectedFolderId }?.folder
    }

    var showOverflowMenu by remember { mutableStateOf(false) }
    var isSaving by remember { mutableStateOf(false) }

    fun pushUndoSnapshot() {
        undoStack.add(strokes.toList())
        if (undoStack.size > 30) undoStack.removeAt(0)
        redoStack.clear()
    }

    fun applyAspectRatio(mode: CropAspectMode) {
        aspectMode = mode
        if (mode == CropAspectMode.Free) return
        val imgAspect = workingBitmap.width.toFloat() / workingBitmap.height.coerceAtLeast(1).toFloat()
        val targetPixelRatio = when (mode) {
            CropAspectMode.Original -> imgAspect
            CropAspectMode.Square -> 1f
            CropAspectMode.Wide -> 16f / 9f
            CropAspectMode.Free -> return
        }
        val cx = (cropLeft + cropRight) / 2f
        val cy = (cropTop + cropBottom) / 2f
        var wNorm = (cropRight - cropLeft).coerceIn(0.2f, 0.96f)
        var hNorm = (wNorm * imgAspect) / targetPixelRatio
        if (hNorm > 0.94f) {
            hNorm = 0.94f
            wNorm = (hNorm * targetPixelRatio) / imgAspect
        }
        val halfW = (wNorm / 2f).coerceAtMost(0.48f)
        val halfH = (hNorm / 2f).coerceAtMost(0.48f)
        val clampedCx = cx.coerceIn(halfW, 1f - halfW)
        val clampedCy = cy.coerceIn(halfH, 1f - halfH)
        cropLeft = clampedCx - halfW
        cropRight = clampedCx + halfW
        cropTop = clampedCy - halfH
        cropBottom = clampedCy + halfH
    }

    Dialog(
        onDismissRequest = { if (!isSaving) onDismiss() },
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
            // Top Bar: ← | "Clip & Edit" | ↶ | ↷ | ...
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(60.dp)
                    .padding(horizontal = 16.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                // Circular dark-glass back button
                Box(
                    modifier = Modifier
                        .size(42.dp)
                        .clip(CircleShape)
                        .background(ClipPillFill)
                        .border(1.dp, ClipGlassRim, CircleShape)
                        .clickable(enabled = !isSaving) { onDismiss() },
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                        contentDescription = "Back",
                        tint = Color.White,
                        modifier = Modifier.size(20.dp)
                    )
                }

                Spacer(modifier = Modifier.width(14.dp))

                Text(
                    text = "Clip & Edit",
                    color = Color.White,
                    fontSize = 20.sp,
                    fontWeight = FontWeight.Medium,
                    modifier = Modifier.weight(1f)
                )

                // Undo
                Box(
                    modifier = Modifier
                        .size(38.dp)
                        .clip(CircleShape)
                        .clickable(enabled = undoStack.isNotEmpty() && !isSaving) {
                            val prev = undoStack.removeAt(undoStack.lastIndex)
                            redoStack.add(strokes.toList())
                            strokes.clear()
                            strokes.addAll(prev)
                        },
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.Undo,
                        contentDescription = "Undo",
                        tint = if (undoStack.isNotEmpty()) Color.White else Color(0xFF4B5563),
                        modifier = Modifier.size(22.dp)
                    )
                }

                Spacer(modifier = Modifier.width(4.dp))

                // Redo
                Box(
                    modifier = Modifier
                        .size(38.dp)
                        .clip(CircleShape)
                        .clickable(enabled = redoStack.isNotEmpty() && !isSaving) {
                            val next = redoStack.removeAt(redoStack.lastIndex)
                            undoStack.add(strokes.toList())
                            strokes.clear()
                            strokes.addAll(next)
                        },
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.Redo,
                        contentDescription = "Redo",
                        tint = if (redoStack.isNotEmpty()) Color.White else Color(0xFF4B5563),
                        modifier = Modifier.size(22.dp)
                    )
                }

                Spacer(modifier = Modifier.width(6.dp))

                // Circular dark-glass overflow (...)
                Box {
                    Box(
                        modifier = Modifier
                            .size(42.dp)
                            .clip(CircleShape)
                            .background(ClipPillFill)
                            .border(1.dp, ClipGlassRim, CircleShape)
                            .clickable(enabled = !isSaving) { showOverflowMenu = true },
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.MoreHoriz,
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
                            text = { Text("Clear annotations", color = Color.White, fontSize = 14.sp) },
                            onClick = {
                                showOverflowMenu = false
                                if (strokes.isNotEmpty()) {
                                    pushUndoSnapshot()
                                    strokes.clear()
                                }
                            }
                        )
                        DropdownMenuItem(
                            text = { Text("Reset crop & rotation", color = Color.White, fontSize = 14.sp) },
                            onClick = {
                                showOverflowMenu = false
                                rotationDegrees = 0
                                aspectMode = CropAspectMode.Free
                                cropLeft = 0.03f
                                cropTop = 0.03f
                                cropRight = 0.97f
                                cropBottom = 0.97f
                            }
                        )
                    }
                }
            }

            // Interactive Center Canvas
            BoxWithConstraints(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 8.dp),
                contentAlignment = Alignment.Center
            ) {
                val density = LocalDensity.current
                val maxW = with(density) { maxWidth.toPx() }
                val maxH = with(density) { (maxHeight - 36.dp).toPx() }.coerceAtLeast(120f)
                val bmpAspect = workingBitmap.width.toFloat() / workingBitmap.height.coerceAtLeast(1).toFloat()

                val fittedW = min(maxW, maxH * bmpAspect)
                val fittedH = fittedW / bmpAspect
                val fittedWDp = with(density) { fittedW.toDp() }
                val fittedHDp = with(density) { fittedH.toDp() }

                val cropPxW = ((cropRight - cropLeft) * workingBitmap.width).roundToInt().coerceAtLeast(1)
                val cropPxH = ((cropBottom - cropTop) * workingBitmap.height).roundToInt().coerceAtLeast(1)

                Column(
                    horizontalAlignment = Alignment.Start
                ) {
                    // Dimension pill ("W × H") above top-left ONLY in Crop mode
                    if (activeTab == ClipEditTab.Crop) {
                        Box(
                            modifier = Modifier
                                .padding(bottom = 8.dp)
                                .clip(RoundedCornerShape(8.dp))
                                .background(Color(0xFF1A1C24))
                                .border(1.dp, Color.White.copy(alpha = 0.14f), RoundedCornerShape(8.dp))
                                .padding(horizontal = 10.dp, vertical = 4.dp)
                        ) {
                            Text(
                                text = "$cropPxW × $cropPxH",
                                color = Color(0xFFD1D5DB),
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Medium
                            )
                        }
                    }

                    // Captured Bitmap + Annotations + Interactive Crop/Draw Overlay
                    var activeHandle by remember { mutableStateOf(CropDragHandle.None) }
                    val dragKey = Triple(activeTab, isPenEraser to isHighlightEraser, aspectMode)

                    Box(
                        modifier = Modifier
                            .width(fittedWDp)
                            .height(fittedHDp)
                            .clip(RoundedCornerShape(14.dp))
                            .background(Color(0xFF101216))
                            .border(
                                width = 1.dp,
                                color = if (activeTab == ClipEditTab.Crop) Color.Transparent else Color.White.copy(alpha = 0.14f),
                                shape = RoundedCornerShape(14.dp)
                            )
                            .pointerInput(dragKey, fittedW, fittedH, penSizeIndex, penColor, highlightOpacityIndex, highlightColor) {
                                detectDragGestures(
                                    onDragStart = { startOffset ->
                                        val nx = (startOffset.x / fittedW).coerceIn(0f, 1f)
                                        val ny = (startOffset.y / fittedH).coerceIn(0f, 1f)
                                        when (activeTab) {
                                            ClipEditTab.Crop -> {
                                                activeHandle = detectCropHandle(
                                                    nx, ny, cropLeft, cropTop, cropRight, cropBottom
                                                )
                                            }
                                            ClipEditTab.Draw -> {
                                                if (isPenEraser) {
                                                    eraseIntersectingStrokes(
                                                        point = Offset(nx, ny),
                                                        strokes = strokes,
                                                        onBeforeErase = { pushUndoSnapshot() }
                                                    )
                                                } else {
                                                    liveStrokePoints = listOf(Offset(nx, ny))
                                                }
                                            }
                                            ClipEditTab.Highlight -> {
                                                if (isHighlightEraser) {
                                                    eraseIntersectingStrokes(
                                                        point = Offset(nx, ny),
                                                        strokes = strokes,
                                                        onBeforeErase = { pushUndoSnapshot() }
                                                    )
                                                } else {
                                                    liveStrokePoints = listOf(Offset(nx, ny))
                                                }
                                            }
                                            ClipEditTab.Folders -> Unit
                                        }
                                    },
                                    onDrag = { change, dragAmount ->
                                        change.consume()
                                        val dx = dragAmount.x / fittedW
                                        val dy = dragAmount.y / fittedH
                                        val nx = (change.position.x / fittedW).coerceIn(0f, 1f)
                                        val ny = (change.position.y / fittedH).coerceIn(0f, 1f)

                                        when (activeTab) {
                                            ClipEditTab.Crop -> {
                                                val minSpan = 0.14f
                                                when (activeHandle) {
                                                    CropDragHandle.TopLeft -> {
                                                        cropLeft = (cropLeft + dx).coerceIn(0f, cropRight - minSpan)
                                                        cropTop = (cropTop + dy).coerceIn(0f, cropBottom - minSpan)
                                                    }
                                                    CropDragHandle.TopRight -> {
                                                        cropRight = (cropRight + dx).coerceIn(cropLeft + minSpan, 1f)
                                                        cropTop = (cropTop + dy).coerceIn(0f, cropBottom - minSpan)
                                                    }
                                                    CropDragHandle.BottomLeft -> {
                                                        cropLeft = (cropLeft + dx).coerceIn(0f, cropRight - minSpan)
                                                        cropBottom = (cropBottom + dy).coerceIn(cropTop + minSpan, 1f)
                                                    }
                                                    CropDragHandle.BottomRight -> {
                                                        cropRight = (cropRight + dx).coerceIn(cropLeft + minSpan, 1f)
                                                        cropBottom = (cropBottom + dy).coerceIn(cropTop + minSpan, 1f)
                                                    }
                                                    CropDragHandle.Top -> {
                                                        cropTop = (cropTop + dy).coerceIn(0f, cropBottom - minSpan)
                                                    }
                                                    CropDragHandle.Bottom -> {
                                                        cropBottom = (cropBottom + dy).coerceIn(cropTop + minSpan, 1f)
                                                    }
                                                    CropDragHandle.Left -> {
                                                        cropLeft = (cropLeft + dx).coerceIn(0f, cropRight - minSpan)
                                                    }
                                                    CropDragHandle.Right -> {
                                                        cropRight = (cropRight + dx).coerceIn(cropLeft + minSpan, 1f)
                                                    }
                                                    CropDragHandle.Move -> {
                                                        val w = cropRight - cropLeft
                                                        val h = cropBottom - cropTop
                                                        val newL = (cropLeft + dx).coerceIn(0f, 1f - w)
                                                        val newT = (cropTop + dy).coerceIn(0f, 1f - h)
                                                        cropLeft = newL
                                                        cropRight = newL + w
                                                        cropTop = newT
                                                        cropBottom = newT + h
                                                    }
                                                    CropDragHandle.None -> Unit
                                                }
                                            }
                                            ClipEditTab.Draw -> {
                                                if (isPenEraser) {
                                                    eraseIntersectingStrokes(
                                                        point = Offset(nx, ny),
                                                        strokes = strokes,
                                                        onBeforeErase = { pushUndoSnapshot() }
                                                    )
                                                } else {
                                                    liveStrokePoints = liveStrokePoints + Offset(nx, ny)
                                                }
                                            }
                                            ClipEditTab.Highlight -> {
                                                if (isHighlightEraser) {
                                                    eraseIntersectingStrokes(
                                                        point = Offset(nx, ny),
                                                        strokes = strokes,
                                                        onBeforeErase = { pushUndoSnapshot() }
                                                    )
                                                } else {
                                                    liveStrokePoints = liveStrokePoints + Offset(nx, ny)
                                                }
                                            }
                                            ClipEditTab.Folders -> Unit
                                        }
                                    },
                                    onDragEnd = {
                                        activeHandle = CropDragHandle.None
                                        if (liveStrokePoints.size >= 2) {
                                            pushUndoSnapshot()
                                            val isHl = activeTab == ClipEditTab.Highlight
                                            strokes.add(
                                                ClipStroke(
                                                    points = liveStrokePoints,
                                                    color = if (isHl) highlightColor else penColor,
                                                    widthFraction = if (isHl) 0.036f else penSizes[penSizeIndex],
                                                    alpha = if (isHl) highlightOpacities[highlightOpacityIndex] else 1f,
                                                    isHighlight = isHl
                                                )
                                            )
                                        }
                                        liveStrokePoints = emptyList()
                                    },
                                    onDragCancel = {
                                        activeHandle = CropDragHandle.None
                                        liveStrokePoints = emptyList()
                                    }
                                )
                            }
                    ) {
                        Image(
                            bitmap = workingImageBitmap,
                            contentDescription = "Captured web clip",
                            contentScale = ContentScale.FillBounds,
                            modifier = Modifier.fillMaxSize()
                        )

                        // Freehand strokes + Crop overlay Canvas
                        Canvas(modifier = Modifier.fillMaxSize()) {
                            val minDim = size.minDimension

                            // 1. Committed strokes
                            strokes.forEach { s ->
                                drawClipStroke(s, size, minDim)
                            }

                            // 2. Live stroke currently being drawn
                            if (liveStrokePoints.size >= 2) {
                                val isHl = activeTab == ClipEditTab.Highlight
                                drawClipStroke(
                                    ClipStroke(
                                        points = liveStrokePoints,
                                        color = if (isHl) highlightColor else penColor,
                                        widthFraction = if (isHl) 0.036f else penSizes[penSizeIndex],
                                        alpha = if (isHl) highlightOpacities[highlightOpacityIndex] else 1f,
                                        isHighlight = isHl
                                    ),
                                    size,
                                    minDim
                                )
                            }

                            // 3. Crop handles + rule-of-thirds dashed grid (ONLY in Crop tab)
                            if (activeTab == ClipEditTab.Crop) {
                                val l = cropLeft * size.width
                                val t = cropTop * size.height
                                val r = cropRight * size.width
                                val b = cropBottom * size.height

                                // Dimmed regions outside crop box
                                val scrim = Color.Black.copy(alpha = 0.54f)
                                drawRect(scrim, Offset(0f, 0f), Size(size.width, t))
                                drawRect(scrim, Offset(0f, b), Size(size.width, size.height - b))
                                drawRect(scrim, Offset(0f, t), Size(l, b - t))
                                drawRect(scrim, Offset(r, t), Size(size.width - r, b - t))

                                // Crisp outer crop border
                                drawRect(
                                    color = Color(0xFF93C5FD).copy(alpha = 0.65f),
                                    topLeft = Offset(l, t),
                                    size = Size(r - l, b - t),
                                    style = Stroke(width = 1.2.dp.toPx())
                                )

                                // Dashed rule-of-thirds grid
                                val dashEffect = PathEffect.dashPathEffect(floatArrayOf(10f, 10f), 0f)
                                val gridColor = Color.White.copy(alpha = 0.28f)
                                val gridStroke = 1.dp.toPx()
                                val thirdW = (r - l) / 3f
                                val thirdH = (b - t) / 3f
                                for (i in 1..2) {
                                    drawLine(
                                        color = gridColor,
                                        start = Offset(l + thirdW * i, t),
                                        end = Offset(l + thirdW * i, b),
                                        strokeWidth = gridStroke,
                                        pathEffect = dashEffect
                                    )
                                    drawLine(
                                        color = gridColor,
                                        start = Offset(l, t + thirdH * i),
                                        end = Offset(r, t + thirdH * i),
                                        strokeWidth = gridStroke,
                                        pathEffect = dashEffect
                                    )
                                }

                                // Blue L-shaped corner handles + edge mid-handles
                                val handleColor = Color(0xFF93C5FD)
                                val handleStroke = 3.5.dp.toPx()
                                val arm = 18.dp.toPx()
                                val midArm = 14.dp.toPx()

                                // Top-Left L
                                drawLine(handleColor, Offset(l, t), Offset(l + arm, t), handleStroke, StrokeCap.Round)
                                drawLine(handleColor, Offset(l, t), Offset(l, t + arm), handleStroke, StrokeCap.Round)
                                // Top-Right L
                                drawLine(handleColor, Offset(r, t), Offset(r - arm, t), handleStroke, StrokeCap.Round)
                                drawLine(handleColor, Offset(r, t), Offset(r, t + arm), handleStroke, StrokeCap.Round)
                                // Bottom-Left L
                                drawLine(handleColor, Offset(l, b), Offset(l + arm, b), handleStroke, StrokeCap.Round)
                                drawLine(handleColor, Offset(l, b), Offset(l, b - arm), handleStroke, StrokeCap.Round)
                                // Bottom-Right L
                                drawLine(handleColor, Offset(r, b), Offset(r - arm, b), handleStroke, StrokeCap.Round)
                                drawLine(handleColor, Offset(r, b), Offset(r, b - arm), handleStroke, StrokeCap.Round)

                                // Mid-edge pills
                                val midX = (l + r) / 2f
                                val midY = (t + b) / 2f
                                drawLine(handleColor, Offset(midX - midArm, t), Offset(midX + midArm, t), handleStroke, StrokeCap.Round)
                                drawLine(handleColor, Offset(midX - midArm, b), Offset(midX + midArm, b), handleStroke, StrokeCap.Round)
                                drawLine(handleColor, Offset(l, midY - midArm), Offset(l, midY + midArm), handleStroke, StrokeCap.Round)
                                drawLine(handleColor, Offset(r, midY - midArm), Offset(r, midY + midArm), handleStroke, StrokeCap.Round)
                            }
                        }
                    }
                }
            }

            // Contextual Sub-Toolbar (shows ONLY the active tab's tools!)
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 10.dp),
                contentAlignment = Alignment.Center
            ) {
                when (activeTab) {
                    ClipEditTab.Crop -> {
                        Row(
                            modifier = Modifier
                                .clip(CircleShape)
                                .background(ClipPillFill)
                                .border(1.dp, ClipGlassRim, CircleShape)
                                .horizontalScroll(rememberScrollState())
                                .padding(horizontal = 14.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            CropAspectMode.entries.forEach { mode ->
                                val selected = aspectMode == mode
                                Text(
                                    text = mode.label,
                                    color = if (selected) Color.White else BalloonColors.TextSecondary,
                                    fontSize = 13.sp,
                                    fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
                                    modifier = Modifier
                                        .clip(CircleShape)
                                        .clickable { applyAspectRatio(mode) }
                                        .padding(horizontal = 4.dp, vertical = 2.dp)
                                )
                                Text("·", color = Color(0xFF4B5563), fontSize = 13.sp)
                            }

                            Row(
                                modifier = Modifier
                                    .clip(CircleShape)
                                    .clickable {
                                        rotationDegrees = (rotationDegrees + 90) % 360
                                    }
                                    .padding(horizontal = 4.dp, vertical = 2.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Text("Rotate", color = Color(0xFFD1D5DB), fontSize = 13.sp)
                                Icon(
                                    imageVector = Icons.Outlined.RotateRight,
                                    contentDescription = "Rotate 90°",
                                    tint = Color(0xFFD1D5DB),
                                    modifier = Modifier.size(15.dp)
                                )
                            }

                            Text("·", color = Color(0xFF4B5563), fontSize = 13.sp)

                            Text(
                                text = "Reset",
                                color = Color(0xFFD1D5DB),
                                fontSize = 13.sp,
                                modifier = Modifier
                                    .clip(CircleShape)
                                    .clickable {
                                        rotationDegrees = 0
                                        aspectMode = CropAspectMode.Free
                                        cropLeft = 0.03f
                                        cropTop = 0.03f
                                        cropRight = 0.97f
                                        cropBottom = 0.97f
                                    }
                                    .padding(horizontal = 4.dp, vertical = 2.dp)
                            )
                        }
                    }

                    ClipEditTab.Draw -> {
                        Row(
                            modifier = Modifier
                                .clip(CircleShape)
                                .background(ClipPillFill)
                                .border(1.dp, ClipGlassRim, CircleShape)
                                .horizontalScroll(rememberScrollState())
                                .padding(horizontal = 14.dp, vertical = 9.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Row(
                                modifier = Modifier
                                    .clip(CircleShape)
                                    .clickable { isPenEraser = false }
                                    .padding(horizontal = 4.dp, vertical = 2.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.Edit,
                                    contentDescription = "Pen",
                                    tint = if (!isPenEraser) Color.White else BalloonColors.TextMuted,
                                    modifier = Modifier.size(14.dp)
                                )
                                Text(
                                    text = "Pen",
                                    color = if (!isPenEraser) Color.White else BalloonColors.TextMuted,
                                    fontSize = 12.5.sp,
                                    fontWeight = if (!isPenEraser) FontWeight.SemiBold else FontWeight.Normal
                                )
                            }

                            Text("Size:", color = BalloonColors.TextSecondary, fontSize = 12.sp)
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(7.dp)
                            ) {
                                listOf(5.dp, 8.dp, 11.dp).forEachIndexed { idx, dotDp ->
                                    Box(
                                        modifier = Modifier
                                            .size(dotDp)
                                            .clip(CircleShape)
                                            .background(
                                                if (!isPenEraser && penSizeIndex == idx) Color.White else Color(0xFF6B7280)
                                            )
                                            .clickable {
                                                isPenEraser = false
                                                penSizeIndex = idx
                                            }
                                    )
                                }
                            }

                            Text("Colors:", color = BalloonColors.TextSecondary, fontSize = 12.sp)
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                penColors.forEach { c ->
                                    val active = !isPenEraser && penColor == c
                                    Box(
                                        modifier = Modifier
                                            .size(18.dp)
                                            .clip(CircleShape)
                                            .background(c)
                                            .then(
                                                if (active) Modifier.border(2.dp, Color(0xFF93C5FD), CircleShape)
                                                else Modifier
                                            )
                                            .clickable {
                                                isPenEraser = false
                                                penColor = c
                                            }
                                    )
                                }
                            }

                            Row(
                                modifier = Modifier
                                    .clip(CircleShape)
                                    .clickable { isPenEraser = true }
                                    .padding(horizontal = 4.dp, vertical = 2.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.AutoFixOff,
                                    contentDescription = "Eraser",
                                    tint = if (isPenEraser) Color(0xFF93C5FD) else BalloonColors.TextSecondary,
                                    modifier = Modifier.size(14.dp)
                                )
                                Text(
                                    text = "Eraser",
                                    color = if (isPenEraser) Color.White else BalloonColors.TextSecondary,
                                    fontSize = 12.5.sp,
                                    fontWeight = if (isPenEraser) FontWeight.SemiBold else FontWeight.Normal
                                )
                            }
                        }
                    }

                    ClipEditTab.Highlight -> {
                        Row(
                            modifier = Modifier
                                .clip(CircleShape)
                                .background(ClipPillFill)
                                .border(1.dp, ClipGlassRim, CircleShape)
                                .horizontalScroll(rememberScrollState())
                                .padding(horizontal = 14.dp, vertical = 9.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Row(
                                modifier = Modifier
                                    .clip(CircleShape)
                                    .clickable { isHighlightEraser = false }
                                    .padding(horizontal = 4.dp, vertical = 2.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.BorderColor,
                                    contentDescription = "Highlight",
                                    tint = if (!isHighlightEraser) Color.White else BalloonColors.TextMuted,
                                    modifier = Modifier.size(14.dp)
                                )
                                Text(
                                    text = "Highlight",
                                    color = if (!isHighlightEraser) Color.White else BalloonColors.TextMuted,
                                    fontSize = 12.5.sp,
                                    fontWeight = if (!isHighlightEraser) FontWeight.SemiBold else FontWeight.Normal
                                )
                            }

                            Text("Opacity:", color = BalloonColors.TextSecondary, fontSize = 12.sp)
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(5.dp)
                            ) {
                                highlightOpacities.forEachIndexed { idx, alphaVal ->
                                    val active = !isHighlightEraser && highlightOpacityIndex == idx
                                    Box(
                                        modifier = Modifier
                                            .size(16.dp)
                                            .clip(RoundedCornerShape(4.dp))
                                            .background(Color.White.copy(alpha = alphaVal + 0.18f))
                                            .then(
                                                if (active) Modifier.border(1.5.dp, Color(0xFF93C5FD), RoundedCornerShape(4.dp))
                                                else Modifier
                                            )
                                            .clickable {
                                                isHighlightEraser = false
                                                highlightOpacityIndex = idx
                                            }
                                    )
                                }
                            }

                            Text("Colors:", color = BalloonColors.TextSecondary, fontSize = 12.sp)
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                highlightColors.forEach { c ->
                                    val active = !isHighlightEraser && highlightColor == c
                                    Box(
                                        modifier = Modifier
                                            .size(18.dp)
                                            .clip(CircleShape)
                                            .background(c)
                                            .then(
                                                if (active) Modifier.border(2.dp, Color(0xFF93C5FD), CircleShape)
                                                else Modifier
                                            )
                                            .clickable {
                                                isHighlightEraser = false
                                                highlightColor = c
                                            }
                                    )
                                }
                            }

                            Row(
                                modifier = Modifier
                                    .clip(CircleShape)
                                    .clickable { isHighlightEraser = true }
                                    .padding(horizontal = 4.dp, vertical = 2.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.AutoFixOff,
                                    contentDescription = "Eraser",
                                    tint = if (isHighlightEraser) Color(0xFF93C5FD) else BalloonColors.TextSecondary,
                                    modifier = Modifier.size(14.dp)
                                )
                                Text(
                                    text = "Eraser",
                                    color = if (isHighlightEraser) Color.White else BalloonColors.TextSecondary,
                                    fontSize = 12.5.sp,
                                    fontWeight = if (isHighlightEraser) FontWeight.SemiBold else FontWeight.Normal
                                )
                            }
                        }
                    }

                    ClipEditTab.Folders -> {
                        LazyRow(
                            modifier = Modifier.fillMaxWidth(),
                            contentPadding = PaddingValues(horizontal = 4.dp),
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            items(
                                items = folders,
                                key = { "clip_folder_${it.folder.id}" }
                            ) { item ->
                                val isSelected = item.folder.id == selectedFolderId
                                val tileShape = RoundedCornerShape(16.dp)
                                Box(
                                    modifier = Modifier
                                        .width(88.dp)
                                        .clip(tileShape)
                                        .background(if (isSelected) Color(0xFF161A26) else Color.Transparent)
                                        .then(
                                            if (isSelected) Modifier.border(1.5.dp, BalloonColors.AccentBlue, tileShape)
                                            else Modifier
                                        )
                                        .clickable { selectedFolderId = item.folder.id }
                                        .padding(horizontal = 8.dp, vertical = 8.dp)
                                ) {
                                    Column(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalAlignment = Alignment.CenterHorizontally,
                                        verticalArrangement = Arrangement.spacedBy(4.dp)
                                    ) {
                                        FrostedGlassFolderCard(
                                            name = item.folder.name,
                                            itemCount = item.itemCount,
                                            stickerKey = item.folder.stickerKey,
                                            cardThemeKey = item.folder.cardThemeKey,
                                            glassTintKey = item.folder.glassTintKey,
                                            isPreviewOnly = true,
                                            modifier = Modifier.width(64.dp)
                                        )
                                        Text(
                                            text = item.folder.name,
                                            color = if (isSelected) Color.White else BalloonColors.TextSecondary,
                                            fontSize = 11.5.sp,
                                            fontWeight = if (isSelected) FontWeight.Medium else FontWeight.Normal,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                            textAlign = TextAlign.Center
                                        )
                                    }

                                    if (isSelected) {
                                        Box(
                                            modifier = Modifier
                                                .align(Alignment.TopEnd)
                                                .size(20.dp)
                                                .clip(CircleShape)
                                                .background(BalloonColors.AccentBlue),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Icon(
                                                imageVector = Icons.Rounded.Check,
                                                contentDescription = "Selected folder",
                                                tint = Color.White,
                                                modifier = Modifier.size(13.dp)
                                            )
                                        }
                                    }
                                }
                            }

                            // Quick "+ New" folder tile so user is never stuck if vault has 0 folders
                            item(key = "clip_new_folder_tile") {
                                Column(
                                    modifier = Modifier
                                        .width(78.dp)
                                        .clip(RoundedCornerShape(16.dp))
                                        .background(Color(0xFF15171E))
                                        .border(1.dp, Color.White.copy(alpha = 0.12f), RoundedCornerShape(16.dp))
                                        .clickable { onCreateNewFolder() }
                                        .padding(horizontal = 8.dp, vertical = 14.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Outlined.Add,
                                        contentDescription = "New Folder",
                                        tint = BalloonColors.AccentBlueLight,
                                        modifier = Modifier.size(24.dp)
                                    )
                                    Text(
                                        text = "New",
                                        color = BalloonColors.TextSecondary,
                                        fontSize = 11.5.sp,
                                        maxLines = 1
                                    )
                                }
                            }
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(6.dp))

            // Tab Strip (4 pills above bottom dock): Crop | Draw | Highlight | Folders
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                ClipEditTab.entries.forEach { tab ->
                    val isActive = activeTab == tab
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .height(40.dp)
                            .clip(CircleShape)
                            .background(if (isActive) Color(0xFF182235) else Color(0xFF17181E))
                            .border(
                                width = if (isActive) 1.5.dp else 1.dp,
                                color = if (isActive) Color(0xFF60A5FA) else Color.White.copy(alpha = 0.08f),
                                shape = CircleShape
                            )
                            .clickable(enabled = !isSaving) { activeTab = tab },
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = tab.label,
                            color = if (isActive) Color(0xFF93C5FD) else Color(0xFF9CA3AF),
                            fontSize = 13.sp,
                            fontWeight = if (isActive) FontWeight.SemiBold else FontWeight.Medium,
                            maxLines = 1
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(14.dp))

            // Bottom Liquid Glass Save Bar
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 10.dp)
                    .graphicsLayer()
                    .clip(RoundedCornerShape(30.dp))
                    .background(ClipGlassFill)
                    .border(1.dp, ClipGlassRim, RoundedCornerShape(30.dp))
                    .clickable(enabled = !isSaving) {
                        if (selectedFolder == null) {
                            activeTab = ClipEditTab.Folders
                            if (folders.isEmpty()) onCreateNewFolder()
                        } else {
                            activeTab = ClipEditTab.Folders
                        }
                    }
                    .padding(start = 18.dp, end = 12.dp, top = 12.dp, bottom = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Icon(
                    imageVector = Icons.Outlined.Folder,
                    contentDescription = null,
                    tint = Color(0xFFD1D5DB),
                    modifier = Modifier.size(22.dp)
                )

                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    Text(
                        text = if (selectedFolder != null) {
                            "Save to: ${selectedFolder.name}"
                        } else {
                            "Select a folder to save"
                        },
                        color = Color.White,
                        fontSize = 15.5.sp,
                        fontWeight = FontWeight.Medium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = "Image + Text OCR",
                        color = BalloonColors.TextSecondary,
                        fontSize = 12.5.sp
                    )
                }

                // Bright blue circular up-arrow (↑) Save button
                Box(
                    modifier = Modifier
                        .size(42.dp)
                        .clip(CircleShape)
                        .background(
                            if (selectedFolder != null) BalloonColors.AccentBlue else Color(0xFF374151)
                        )
                        .clickable(enabled = !isSaving && selectedFolder != null) {
                            val targetFolder = selectedFolder ?: return@clickable
                            isSaving = true
                            val snapshotStrokes = strokes.toList()
                            val l = cropLeft
                            val t = cropTop
                            val r = cropRight
                            val b = cropBottom
                            val bmpRef = workingBitmap

                            scope.launch {
                                val result = withContext(Dispatchers.IO) {
                                    flattenSaveAndRunOcr(
                                        context = context,
                                        sourceBitmap = bmpRef,
                                        cropLeft = l,
                                        cropTop = t,
                                        cropRight = r,
                                        cropBottom = b,
                                        strokes = snapshotStrokes,
                                        fallbackQuery = initialQuery
                                    )
                                }
                                isSaving = false
                                if (result != null) {
                                    onSaveClip(
                                        targetFolder.id,
                                        targetFolder.name,
                                        initialQuery.trim(),
                                        result.ocrText,
                                        result.imagePath,
                                        sourceUrl
                                    )
                                }
                            }
                        },
                    contentAlignment = Alignment.Center
                ) {
                    if (isSaving) {
                        CircularProgressIndicator(
                            color = Color.White,
                            strokeWidth = 2.dp,
                            modifier = Modifier.size(18.dp)
                        )
                    } else {
                        Icon(
                            imageVector = Icons.Outlined.ArrowUpward,
                            contentDescription = "Save clip",
                            tint = Color.White,
                            modifier = Modifier.size(21.dp)
                        )
                    }
                }
            }
        }
    }
}

private data class FlattenedClipResult(
    val imagePath: String,
    val ocrText: String
)

private suspend fun flattenSaveAndRunOcr(
    context: Context,
    sourceBitmap: Bitmap,
    cropLeft: Float,
    cropTop: Float,
    cropRight: Float,
    cropBottom: Float,
    strokes: List<ClipStroke>,
    fallbackQuery: String
): FlattenedClipResult? {
    return runCatching {
        val srcW = sourceBitmap.width
        val srcH = sourceBitmap.height
        val x = (cropLeft * srcW).roundToInt().coerceIn(0, srcW - 1)
        val y = (cropTop * srcH).roundToInt().coerceIn(0, srcH - 1)
        val w = ((cropRight - cropLeft) * srcW).roundToInt().coerceIn(1, srcW - x)
        val h = ((cropBottom - cropTop) * srcH).roundToInt().coerceIn(1, srcH - y)

        // 1. Create mutable cropped bitmap & flatten all Pen/Highlight strokes onto it
        val cropped = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val canvas = AndroidCanvas(cropped)
        canvas.drawBitmap(
            sourceBitmap,
            android.graphics.Rect(x, y, x + w, y + h),
            android.graphics.Rect(0, 0, w, h),
            null
        )

        val minDim = min(srcW, srcH).toFloat()
        val paint = AndroidPaint(AndroidPaint.ANTI_ALIAS_FLAG).apply {
            style = AndroidPaint.Style.STROKE
            strokeCap = AndroidPaint.Cap.ROUND
            strokeJoin = AndroidPaint.Join.ROUND
        }
        val path = AndroidPath()

        strokes.forEach { stroke ->
            if (stroke.points.size < 2) return@forEach
            paint.color = stroke.color.copy(alpha = stroke.alpha).toArgb()
            paint.strokeWidth = (stroke.widthFraction * minDim).coerceAtLeast(3f)
            path.reset()
            stroke.points.forEachIndexed { idx, normPt ->
                val px = normPt.x * srcW - x
                val py = normPt.y * srcH - y
                if (idx == 0) path.moveTo(px, py) else path.lineTo(px, py)
            }
            canvas.drawPath(path, paint)
        }

        // 2. Save flattened PNG to internal storage: filesDir/clips/clip_<ts>.png
        val clipsDir = File(context.filesDir, "clips").apply { mkdirs() }
        val outFile = File(clipsDir, "clip_${System.currentTimeMillis()}.png")
        FileOutputStream(outFile).use { fos ->
            cropped.compress(Bitmap.CompressFormat.PNG, 95, fos)
        }

        // 3. Extract text via on-device ML Kit Text Recognition (fallback to initialQuery)
        val extracted = runMlKitTextRecognition(cropped)
            .replace(Regex("\\s+"), " ")
            .trim()
            .ifEmpty { fallbackQuery.trim() }

        FlattenedClipResult(
            imagePath = outFile.absolutePath,
            ocrText = extracted
        )
    }.getOrNull()
}

private suspend fun runMlKitTextRecognition(bitmap: Bitmap): String =
    suspendCancellableCoroutine { cont ->
        val recognizer = TextRecognition.getClient(TextRecognizerOptions.DEFAULT_OPTIONS)
        val image = InputImage.fromBitmap(bitmap, 0)
        recognizer.process(image)
            .addOnSuccessListener { visionText ->
                recognizer.close()
                if (cont.isActive) cont.resume(visionText.text.orEmpty())
            }
            .addOnFailureListener {
                recognizer.close()
                if (cont.isActive) cont.resume("")
            }
    }

private fun rotateBitmap(source: Bitmap, angle: Float): Bitmap {
    val matrix = Matrix().apply { postRotate(angle) }
    return Bitmap.createBitmap(source, 0, 0, source.width, source.height, matrix, true)
}

private fun androidx.compose.ui.graphics.drawscope.DrawScope.drawClipStroke(
    stroke: ClipStroke,
    canvasSize: Size,
    minDim: Float
) {
    if (stroke.points.size < 2) return
    val path = Path().apply {
        stroke.points.forEachIndexed { idx, p ->
            val x = p.x * canvasSize.width
            val y = p.y * canvasSize.height
            if (idx == 0) moveTo(x, y) else lineTo(x, y)
        }
    }
    drawPath(
        path = path,
        color = stroke.color.copy(alpha = stroke.alpha),
        style = Stroke(
            width = (stroke.widthFraction * minDim).coerceAtLeast(3f),
            cap = StrokeCap.Round,
            join = StrokeJoin.Round
        ),
        blendMode = BlendMode.SrcOver
    )
}

private fun detectCropHandle(
    nx: Float,
    ny: Float,
    l: Float,
    t: Float,
    r: Float,
    b: Float
): CropDragHandle {
    val cornerTol = 0.085f
    val edgeTol = 0.06f
    if (hypot((nx - l).toDouble(), (ny - t).toDouble()) < cornerTol) return CropDragHandle.TopLeft
    if (hypot((nx - r).toDouble(), (ny - t).toDouble()) < cornerTol) return CropDragHandle.TopRight
    if (hypot((nx - l).toDouble(), (ny - b).toDouble()) < cornerTol) return CropDragHandle.BottomLeft
    if (hypot((nx - r).toDouble(), (ny - b).toDouble()) < cornerTol) return CropDragHandle.BottomRight
    if (abs(ny - t) < edgeTol && nx in l..r) return CropDragHandle.Top
    if (abs(ny - b) < edgeTol && nx in l..r) return CropDragHandle.Bottom
    if (abs(nx - l) < edgeTol && ny in t..b) return CropDragHandle.Left
    if (abs(nx - r) < edgeTol && ny in t..b) return CropDragHandle.Right
    if (nx in l..r && ny in t..b) return CropDragHandle.Move
    return CropDragHandle.None
}

private fun eraseIntersectingStrokes(
    point: Offset,
    strokes: MutableList<ClipStroke>,
    onBeforeErase: () -> Unit
) {
    val hitRadius = 0.048f
    val toRemove = strokes.filter { stroke ->
        stroke.points.any { p ->
            hypot((p.x - point.x).toDouble(), (p.y - point.y).toDouble()) <= hitRadius
        }
    }
    if (toRemove.isNotEmpty()) {
        onBeforeErase()
        strokes.removeAll(toRemove)
    }
}
