package com.balloon.vault.ui.components

import android.content.Context
import android.graphics.BitmapFactory
import android.util.LruCache
import androidx.annotation.DrawableRes
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ColorMatrix
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.balloon.vault.R
import com.balloon.vault.ui.theme.BalloonColors
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

sealed class StickerAsset {
    abstract val key: String

    data class BuiltIn(
        override val key: String,
        val label: String,
        @DrawableRes val resId: Int
    ) : StickerAsset()

    data class PackagedAsset(
        override val key: String, // e.g. "asset:stickers/darkiris_vk/0001.webp"
        val assetPath: String
    ) : StickerAsset()
}

data class StickerPack(
    val id: String,
    val title: String,
    val isBuiltInIconsPack: Boolean,
    val coverSticker: StickerAsset,
    val stickers: List<StickerAsset>
)

data class FolderThemeOption(
    val key: String,
    val label: String,
    val accentColor: Color,
    val swatchTop: Color,
    val swatchBottom: Color,
    val topGlass: Color,
    val bottomGlass: Color,
    val rimGlow: Color,
    @DrawableRes val themeFolderDrawable: Int? = null
)

object FolderStyleCatalog {

    val builtInStickers: List<StickerAsset.BuiltIn> = listOf(
        StickerAsset.BuiltIn("terminal", "Terminal", R.drawable.asset_sticker_terminal),
        StickerAsset.BuiltIn("atom", "Atom", R.drawable.asset_sticker_atom),
        StickerAsset.BuiltIn("bulb", "Idea", R.drawable.asset_sticker_bulb),
        StickerAsset.BuiltIn("notepad", "Notes", R.drawable.asset_sticker_notepad),
        StickerAsset.BuiltIn("sigma", "Math", R.drawable.asset_sticker_sigma),
        StickerAsset.BuiltIn("star", "Star", R.drawable.asset_sticker_star),
        StickerAsset.BuiltIn("book", "Book", R.drawable.asset_sticker_book),
        StickerAsset.BuiltIn("eye", "Journal", R.drawable.asset_sticker_eye),
        StickerAsset.BuiltIn("code", "Code", R.drawable.asset_sticker_code)
    )

    val prepromptIcons = listOf(
        StickerAsset.BuiltIn("atom", "Science", R.drawable.asset_sticker_atom),
        StickerAsset.BuiltIn("book", "Literature", R.drawable.asset_sticker_book),
        StickerAsset.BuiltIn("terminal", "Code", R.drawable.asset_sticker_terminal),
        StickerAsset.BuiltIn("eye", "Journal", R.drawable.asset_sticker_eye),
        StickerAsset.BuiltIn("sigma", "Math", R.drawable.asset_sticker_sigma),
        StickerAsset.BuiltIn("list", "List", R.drawable.asset_sticker_notepad),
        StickerAsset.BuiltIn("spark", "Spark", R.drawable.asset_sticker_star),
        StickerAsset.BuiltIn("grid", "Table", R.drawable.asset_sticker_code),
        StickerAsset.BuiltIn("globe", "World", R.drawable.asset_sticker_atom),
        StickerAsset.BuiltIn("edit", "Write", R.drawable.asset_sticker_notepad)
    )

    // 7 Glossy Translucent Folder Themes matching the New Folder reference
    val folderThemes: List<FolderThemeOption> = listOf(
        FolderThemeOption(
            key = "smoke",
            label = "Frosted Smoke",
            accentColor = Color(0xFF9CA3AF),
            swatchTop = Color(0xFF6B7280),
            swatchBottom = Color(0xFF2B3038),
            topGlass = Color(0xBA383A40),
            bottomGlass = Color(0xEB1D1E22),
            rimGlow = Color.White.copy(alpha = 0.44f),
            themeFolderDrawable = null
        ),
        FolderThemeOption(
            key = "sakura",
            label = "Sakura Pink",
            accentColor = Color(0xFFF4A7B9),
            swatchTop = Color(0xFFFBCFE8),
            swatchBottom = Color(0xFFDB7C97),
            topGlass = Color(0xCC704A55),
            bottomGlass = Color(0xEB3B262D),
            rimGlow = Color(0xFFF4A7B9).copy(alpha = 0.65f),
            themeFolderDrawable = R.drawable.asset_folder_theme_sakura
        ),
        FolderThemeOption(
            key = "cobalt",
            label = "Midnight Cobalt",
            accentColor = Color(0xFF60A5FA),
            swatchTop = Color(0xFF4B79C9),
            swatchBottom = Color(0xFF1E3A6E),
            topGlass = Color(0xCC283E6B),
            bottomGlass = Color(0xEB15213D),
            rimGlow = Color(0xFF60A5FA).copy(alpha = 0.60f),
            themeFolderDrawable = R.drawable.asset_folder_theme_cobalt
        ),
        FolderThemeOption(
            key = "violet",
            label = "Violet Haze",
            accentColor = Color(0xFFA78BFA),
            swatchTop = Color(0xFF9A72D9),
            swatchBottom = Color(0xFF54358A),
            topGlass = Color(0xCC4C3B6E),
            bottomGlass = Color(0xEB261C3B),
            rimGlow = Color(0xFFA78BFA).copy(alpha = 0.62f),
            themeFolderDrawable = R.drawable.asset_folder_theme_violet
        ),
        FolderThemeOption(
            key = "mint",
            label = "Matcha Mint",
            accentColor = Color(0xFF57B88A),
            swatchTop = Color(0xFF7AD6AA),
            swatchBottom = Color(0xFF347D5B),
            topGlass = Color(0xCC2E5946),
            bottomGlass = Color(0xEB183127),
            rimGlow = Color(0xFF57B88A).copy(alpha = 0.60f),
            themeFolderDrawable = R.drawable.asset_folder_theme_mint
        ),
        FolderThemeOption(
            key = "amber",
            label = "Warm Amber",
            accentColor = Color(0xFFF59E0B),
            swatchTop = Color(0xFFE6B45C),
            swatchBottom = Color(0xFF8C5D1F),
            topGlass = Color(0xCC6B4E26),
            bottomGlass = Color(0xEB332412),
            rimGlow = Color(0xFFF59E0B).copy(alpha = 0.58f),
            themeFolderDrawable = null
        ),
        FolderThemeOption(
            key = "ruby",
            label = "Ruby Rose",
            accentColor = Color(0xFFFB7185),
            swatchTop = Color(0xFFD96578),
            swatchBottom = Color(0xFF7D2A39),
            topGlass = Color(0xCC662C37),
            bottomGlass = Color(0xEB30141A),
            rimGlow = Color(0xFFFB7185).copy(alpha = 0.58f),
            themeFolderDrawable = null
        )
    )

    @DrawableRes
    fun resolveBuiltInStickerRes(key: String): Int? =
        builtInStickers.firstOrNull { it.key == key }?.resId

    fun resolveFolderTheme(key: String): FolderThemeOption {
        val mapped = when (key) {
            "silver", "obsidian" -> "smoke"
            "bronze" -> "amber"
            "slate" -> "cobalt"
            else -> key
        }
        return folderThemes.firstOrNull { it.key == mapped } ?: folderThemes.first()
    }

    fun resolveInnerCardAssets(stickerKey: String): Pair<Int, Int> {
        return when (stickerKey) {
            "terminal", "code" -> R.drawable.asset_cards_code to R.drawable.asset_cards_code_blur
            "atom", "sigma" -> R.drawable.asset_cards_physics to R.drawable.asset_cards_physics_blur
            "bulb", "star", "banana" -> R.drawable.asset_cards_ideas to R.drawable.asset_cards_ideas_blur
            "notepad", "book", "eye" -> R.drawable.asset_cards_notes to R.drawable.asset_cards_notes_blur
            else -> R.drawable.asset_cards_physics to R.drawable.asset_cards_physics_blur
        }
    }
}

/**
 * Loads Pack 1 (Built-in Icons) + all packaged Telegram Sticker Packs from `assets/stickers/`
 * off the main thread and caches the pack manifest in memory.
 */
object StickerPackRepository {
    @Volatile
    private var cachedPacks: List<StickerPack>? = null

    private val preferredPackOrder = listOf(
        "darkiris_vk",
        "verystupidsillycats",
        "biscuitcookienotext",
        "chhhok",
        "memes_from_twi_3",
        "wr0ncentter"
    )

    suspend fun loadPacks(context: Context): List<StickerPack> {
        cachedPacks?.let { return it }
        return withContext(Dispatchers.IO) {
            cachedPacks?.let { return@withContext it }
            val packs = mutableListOf<StickerPack>()

            // Pack 0: Built-in die-cut Icons pack
            packs.add(
                StickerPack(
                    id = "builtin_icons",
                    title = "Icons",
                    isBuiltInIconsPack = true,
                    coverSticker = FolderStyleCatalog.builtInStickers.first(),
                    stickers = FolderStyleCatalog.builtInStickers
                )
            )

            // Telegram Sticker Packs from assets/stickers/<pack>/
            val assetMgr = context.applicationContext.assets
            val discoveredDirs = runCatching { assetMgr.list("stickers")?.toList().orEmpty() }
                .getOrDefault(emptyList())
                .sortedWith(
                    compareBy<String> { dir ->
                        val idx = preferredPackOrder.indexOf(dir)
                        if (idx >= 0) idx else Int.MAX_VALUE
                    }.thenBy { it }
                )

            for (dir in discoveredDirs) {
                val files = runCatching {
                    assetMgr.list("stickers/$dir")
                        ?.filter { it.endsWith(".webp", ignoreCase = true) || it.endsWith(".png", ignoreCase = true) }
                        ?.sorted()
                        .orEmpty()
                }.getOrDefault(emptyList())

                if (files.isEmpty()) continue
                val assets = files.map { fileName ->
                    val path = "stickers/$dir/$fileName"
                    StickerAsset.PackagedAsset(key = "asset:$path", assetPath = path)
                }
                packs.add(
                    StickerPack(
                        id = dir,
                        title = dir,
                        isBuiltInIconsPack = false,
                        coverSticker = assets.first(),
                        stickers = assets
                    )
                )
            }

            cachedPacks = packs
            packs
        }
    }
}

/**
 * Hardware-friendly LRU memory cache for decoded Telegram sticker WebP bitmaps (off-main-thread decode).
 */
object StickerBitmapCache {
    private val cache = LruCache<String, ImageBitmap>(140)

    fun get(assetPath: String): ImageBitmap? = synchronized(cache) { cache.get(assetPath) }

    suspend fun load(context: Context, assetPath: String): ImageBitmap? {
        get(assetPath)?.let { return it }
        return withContext(Dispatchers.IO) {
            get(assetPath)?.let { return@withContext it }
            val decoded = runCatching {
                context.applicationContext.assets.open(assetPath).use { stream ->
                    BitmapFactory.decodeStream(stream)?.asImageBitmap()
                }
            }.getOrNull()
            if (decoded != null) {
                synchronized(cache) { cache.put(assetPath, decoded) }
            }
            decoded
        }
    }
}

/**
 * Unified Sticker renderer supporting both built-in drawable keys ("terminal", "atom", ...)
 * and packaged Telegram sticker keys ("asset:stickers/darkiris_vk/0001.webp").
 */
@Composable
fun StickerImage(
    stickerKey: String,
    modifier: Modifier = Modifier,
    contentDescription: String? = null
) {
    if (stickerKey.startsWith("asset:")) {
        val assetPath = stickerKey.removePrefix("asset:")
        val context = LocalContext.current
        var bitmap by remember(assetPath) { mutableStateOf(StickerBitmapCache.get(assetPath)) }

        LaunchedEffect(assetPath) {
            if (bitmap == null) {
                bitmap = StickerBitmapCache.load(context, assetPath)
            }
        }

        val ready = bitmap
        if (ready != null) {
            Image(
                bitmap = ready,
                contentDescription = contentDescription,
                contentScale = ContentScale.Fit,
                modifier = modifier
            )
        } else {
            Box(modifier = modifier)
        }
    } else {
        val resId = FolderStyleCatalog.resolveBuiltInStickerRes(stickerKey)
            ?: R.drawable.asset_sticker_atom
        Image(
            painter = painterResource(id = resId),
            contentDescription = contentDescription,
            contentScale = ContentScale.Fit,
            modifier = modifier
        )
    }
}

/**
 * Renders the attached 3D Balloon asset (`asset_balloon_3d.webp`).
 */
@Composable
fun BalloonBrandIcon(
    modifier: Modifier = Modifier,
    size: Dp = 24.dp
) {
    Image(
        painter = painterResource(id = R.drawable.asset_balloon_3d),
        contentDescription = "Balloon",
        contentScale = ContentScale.Fit,
        modifier = modifier.size(size)
    )
}

/**
 * Onboarding Screen 1A Hero Illustration.
 */
@Composable
fun OnboardingHeroArtwork(
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier
            .size(width = 216.dp, height = 166.dp)
            .graphicsLayer(),
        contentAlignment = Alignment.Center
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        Color(0xFF60A5FA).copy(alpha = 0.20f),
                        Color(0xFF94A3B8).copy(alpha = 0.06f),
                        Color.Transparent
                    ),
                    center = Offset(size.width * 0.50f, size.height * 0.52f),
                    radius = size.width * 0.45f
                ),
                radius = size.width * 0.45f,
                center = Offset(size.width * 0.50f, size.height * 0.52f)
            )
        }

        Image(
            painter = painterResource(id = R.drawable.asset_folder_shell_dark),
            contentDescription = null,
            contentScale = ContentScale.Fit,
            modifier = Modifier
                .size(width = 132.dp, height = 104.dp)
                .offset(y = 6.dp)
        )

        Image(
            painter = painterResource(id = R.drawable.asset_balloon_3d),
            contentDescription = null,
            contentScale = ContentScale.Fit,
            modifier = Modifier
                .size(width = 56.dp, height = 84.dp)
                .offset(x = 54.dp, y = (-20).dp)
        )

        Canvas(modifier = Modifier.fillMaxSize()) {
            val w = size.width
            val h = size.height

            drawFourPointStar(
                center = Offset(w * 0.54f, h * 0.50f),
                outerRadius = w * 0.065f,
                color = Color(0xFFE0F2FE)
            )

            val keyCenter = Offset(w * 0.23f, h * 0.56f)
            val bowR = w * 0.085f
            drawRoundRect(
                brush = Brush.verticalGradient(
                    listOf(Color(0xFFF3F4F6), Color(0xFF9CA3AF), Color(0xFF4B5563))
                ),
                topLeft = Offset(keyCenter.x + bowR * 0.6f, keyCenter.y - h * 0.028f),
                size = Size(w * 0.21f, h * 0.056f),
                cornerRadius = CornerRadius(h * 0.028f, h * 0.028f)
            )
            drawRoundRect(
                color = Color(0xFFD1D5DB),
                topLeft = Offset(keyCenter.x + bowR * 0.6f + w * 0.13f, keyCenter.y + h * 0.022f),
                size = Size(w * 0.028f, h * 0.052f),
                cornerRadius = CornerRadius(3f, 3f)
            )
            drawRoundRect(
                color = Color(0xFFE5E7EB),
                topLeft = Offset(keyCenter.x + bowR * 0.6f + w * 0.175f, keyCenter.y + h * 0.022f),
                size = Size(w * 0.028f, h * 0.068f),
                cornerRadius = CornerRadius(3f, 3f)
            )
            drawCircle(
                brush = Brush.linearGradient(
                    listOf(Color(0xFFF9FAFB), Color(0xFF6B7280)),
                    start = Offset(keyCenter.x - bowR, keyCenter.y - bowR),
                    end = Offset(keyCenter.x + bowR, keyCenter.y + bowR)
                ),
                radius = bowR,
                center = keyCenter
            )
            drawCircle(
                color = Color(0xFF15171E),
                radius = bowR * 0.36f,
                center = Offset(keyCenter.x - bowR * 0.10f, keyCenter.y)
            )
        }
    }
}

/**
 * Frosted-Glass Sticker Folder Card supporting all 7 Folder Themes (including the attached
 * 3D translucent Sakura Pink, Midnight Cobalt, Violet Haze, and Matcha Mint folder PNGs)
 * and any Built-in or Telegram Sticker centered on the front flap.
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun FrostedGlassFolderCard(
    name: String,
    itemCount: Int,
    stickerKey: String,
    cardThemeKey: String = "smoke",
    glassTintKey: String = "smoke",
    modifier: Modifier = Modifier,
    isPreviewOnly: Boolean = false,
    onClick: (() -> Unit)? = null,
    onLongClick: (() -> Unit)? = null
) {
    val theme = FolderStyleCatalog.resolveFolderTheme(glassTintKey)
    val themeDrawable = theme.themeFolderDrawable

    val clickMod = if (onClick != null) {
        Modifier.combinedClickable(
            onClick = onClick,
            onLongClick = onLongClick
        )
    } else {
        Modifier
    }

    Box(
        modifier = modifier
            .aspectRatio(if (isPreviewOnly) 1.12f else 1.04f)
            .graphicsLayer()
            .then(clickMod)
    ) {
        if (themeDrawable != null) {
            // Render the attached 3D translucent glass theme PNG directly!
            Image(
                painter = painterResource(id = themeDrawable),
                contentDescription = null,
                contentScale = ContentScale.Fit,
                modifier = Modifier
                    .fillMaxSize()
                    .graphicsLayer {
                        // Slightly soften bright pastel folders on pure OLED black for crisp depth
                        alpha = if (theme.key == "sakura" || theme.key == "mint") 0.88f else 0.96f
                    }
            )

            // Subtle bottom contrast gradient when showing title + count on Vault grid
            if (!isPreviewOnly) {
                Canvas(modifier = Modifier.fillMaxSize()) {
                    val pocketPath = buildFolderTabPocketPath(size.width, size.height)
                    clipPath(pocketPath) {
                        drawRect(
                            brush = Brush.verticalGradient(
                                colors = listOf(
                                    Color.Transparent,
                                    Color.Black.copy(alpha = 0.42f),
                                    Color.Black.copy(alpha = 0.72f)
                                ),
                                startY = size.height * 0.50f,
                                endY = size.height
                            )
                        )
                    }
                }
            }
        } else {
            val (sharpCardsRes, blurredCardsRes) = FolderStyleCatalog.resolveInnerCardAssets(stickerKey)
            val sharpCardsPainter = painterResource(id = sharpCardsRes)
            val blurredCardsPainter = painterResource(id = blurredCardsRes)

            Canvas(modifier = Modifier.fillMaxSize()) {
                val w = size.width
                val h = size.height

                val backLeft = w * 0.10f
                val backTop = h * 0.10f
                val backW = w * 0.80f
                val backH = h * 0.45f
                val backCorner = CornerRadius(w * 0.09f, w * 0.09f)
                drawRoundRect(
                    color = Color(0xFF1D1F24),
                    topLeft = Offset(backLeft, backTop),
                    size = Size(backW, backH),
                    cornerRadius = backCorner
                )
                drawRoundRect(
                    color = Color.White.copy(alpha = 0.15f),
                    topLeft = Offset(backLeft, backTop),
                    size = Size(backW, backH),
                    cornerRadius = backCorner,
                    style = Stroke(width = 1.dp.toPx())
                )

                val cardsLeft = w * 0.02f
                val cardsTop = h * 0.01f
                val cardsW = w * 0.96f
                val cardsH = cardsW * 0.59f

                withTransform({ translate(left = cardsLeft, top = cardsTop) }) {
                    with(sharpCardsPainter) { draw(size = Size(cardsW, cardsH)) }
                }

                val pocketPath = buildFolderTabPocketPath(w = w, h = h)

                clipPath(pocketPath) {
                    drawRect(
                        brush = Brush.verticalGradient(
                            colors = listOf(theme.topGlass, theme.bottomGlass),
                            startY = h * 0.14f,
                            endY = h
                        )
                    )

                    withTransform({ translate(left = cardsLeft, top = cardsTop) }) {
                        with(blurredCardsPainter) { draw(size = Size(cardsW, cardsH), alpha = 0.58f) }
                    }

                    drawRect(
                        brush = Brush.linearGradient(
                            colors = listOf(
                                Color.White.copy(alpha = 0.26f),
                                Color.White.copy(alpha = 0.08f),
                                Color.Transparent
                            ),
                            start = Offset(0f, h * 0.14f),
                            end = Offset(w * 0.75f, h * 0.68f)
                        )
                    )
                    drawRect(
                        brush = Brush.verticalGradient(
                            colors = listOf(
                                Color.Transparent,
                                Color(0xFF141519).copy(alpha = 0.48f),
                                Color(0xFF131418).copy(alpha = 0.78f)
                            ),
                            startY = h * 0.45f,
                            endY = h
                        )
                    )
                }

                drawPath(
                    path = pocketPath,
                    brush = Brush.verticalGradient(
                        colors = listOf(
                            theme.rimGlow,
                            Color.White.copy(alpha = 0.18f),
                            Color.White.copy(alpha = 0.14f)
                        ),
                        startY = h * 0.14f,
                        endY = h
                    ),
                    style = Stroke(width = 1.1.dp.toPx())
                )
            }
        }

        // Centered Die-Cut Sticker (Built-in icon or Telegram Sticker!)
        val stickerRotation = if (stickerKey == "terminal") -7f else 0f
        val isTelegramSticker = stickerKey.startsWith("asset:")
        StickerImage(
            stickerKey = stickerKey,
            modifier = Modifier
                .align(Alignment.Center)
                .offset(y = if (isPreviewOnly) 12.dp else (-2).dp)
                .size(
                    when {
                        isPreviewOnly && isTelegramSticker -> 66.dp
                        isPreviewOnly -> 50.dp
                        isTelegramSticker -> 64.dp
                        else -> 56.dp
                    }
                )
                .rotate(stickerRotation)
        )

        if (!isPreviewOnly) {
            Column(
                modifier = Modifier
                    .align(Alignment.BottomStart)
                    .fillMaxWidth()
                    .padding(start = 15.dp, end = 12.dp, bottom = 14.dp),
                verticalArrangement = Arrangement.spacedBy(1.dp)
            ) {
                Text(
                    text = name,
                    color = BalloonColors.TextPrimary,
                    fontSize = 15.5.sp,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = "$itemCount ${if (itemCount == 1) "item" else "items"}",
                    color = Color(0xFFD1D5DB),
                    fontSize = 12.5.sp,
                    maxLines = 1
                )
            }
        }
    }
}

private fun DrawScope.buildFolderTabPocketPath(w: Float, h: Float): Path {
    val left = w * 0.015f
    val right = w * 0.985f
    val bottom = h * 0.985f
    val tabTop = h * 0.145f
    val shoulderTop = h * 0.245f

    val topCornerR = (w * 0.10f).coerceAtMost(18.dp.toPx())
    val botCornerR = (w * 0.13f).coerceAtMost(22.dp.toPx())

    val tabEndX = w * 0.34f
    val shoulderStartX = w * 0.46f

    return Path().apply {
        moveTo(left, tabTop + topCornerR)
        arcTo(
            rect = Rect(left, tabTop, left + topCornerR * 2f, tabTop + topCornerR * 2f),
            startAngleDegrees = 180f,
            sweepAngleDegrees = 90f,
            forceMoveTo = false
        )
        lineTo(tabEndX, tabTop)
        cubicTo(
            x1 = tabEndX + (shoulderStartX - tabEndX) * 0.46f,
            y1 = tabTop,
            x2 = tabEndX + (shoulderStartX - tabEndX) * 0.54f,
            y2 = shoulderTop,
            x3 = shoulderStartX,
            y3 = shoulderTop
        )
        lineTo(right - topCornerR, shoulderTop)
        arcTo(
            rect = Rect(right - topCornerR * 2f, shoulderTop, right, shoulderTop + topCornerR * 2f),
            startAngleDegrees = 270f,
            sweepAngleDegrees = 90f,
            forceMoveTo = false
        )
        lineTo(right, bottom - botCornerR)
        arcTo(
            rect = Rect(right - botCornerR * 2f, bottom - botCornerR * 2f, right, bottom),
            startAngleDegrees = 0f,
            sweepAngleDegrees = 90f,
            forceMoveTo = false
        )
        lineTo(left + botCornerR, bottom)
        arcTo(
            rect = Rect(left, bottom - botCornerR * 2f, left + botCornerR * 2f, bottom),
            startAngleDegrees = 90f,
            sweepAngleDegrees = 90f,
            forceMoveTo = false
        )
        close()
    }
}

/**
 * Compact Mini Frosted Folder Icon supporting all 7 Folder Themes and both built-in & Telegram stickers.
 */
@Composable
fun MiniFrostedFolderIcon(
    stickerKey: String,
    glassTintKey: String = "smoke",
    modifier: Modifier = Modifier,
    width: Dp = 28.dp,
    height: Dp = 22.dp
) {
    val theme = FolderStyleCatalog.resolveFolderTheme(glassTintKey)
    val colorFilter = when (theme.key) {
        "sakura" -> ColorFilter.tint(Color(0xFFF4A7B9), androidx.compose.ui.graphics.BlendMode.Modulate)
        "cobalt" -> ColorFilter.tint(Color(0xFF60A5FA), androidx.compose.ui.graphics.BlendMode.Modulate)
        "violet" -> ColorFilter.tint(Color(0xFFA78BFA), androidx.compose.ui.graphics.BlendMode.Modulate)
        "mint" -> ColorFilter.tint(Color(0xFF57B88A), androidx.compose.ui.graphics.BlendMode.Modulate)
        "amber" -> ColorFilter.tint(Color(0xFFE6B45C), androidx.compose.ui.graphics.BlendMode.Modulate)
        "ruby" -> ColorFilter.tint(Color(0xFFD96578), androidx.compose.ui.graphics.BlendMode.Modulate)
        else -> null
    }

    Box(
        modifier = modifier.size(width = width, height = height),
        contentAlignment = Alignment.Center
    ) {
        Image(
            painter = painterResource(id = R.drawable.asset_folder_shell_dark),
            contentDescription = null,
            contentScale = ContentScale.Fit,
            colorFilter = colorFilter,
            modifier = Modifier.fillMaxSize()
        )
        StickerImage(
            stickerKey = stickerKey,
            modifier = Modifier
                .size(height * 0.62f)
                .offset(y = 1.5.dp)
        )
    }
}

private fun DrawScope.drawFourPointStar(center: Offset, outerRadius: Float, color: Color) {
    val inner = outerRadius * 0.26f
    val star = Path().apply {
        moveTo(center.x, center.y - outerRadius)
        quadraticTo(center.x + inner * 0.4f, center.y - inner * 0.4f, center.x + outerRadius, center.y)
        quadraticTo(center.x + inner * 0.4f, center.y + inner * 0.4f, center.x, center.y + outerRadius)
        quadraticTo(center.x - inner * 0.4f, center.y + inner * 0.4f, center.x - outerRadius, center.y)
        quadraticTo(center.x - inner * 0.4f, center.y - inner * 0.4f, center.x, center.y - outerRadius)
        close()
    }
    drawCircle(
        brush = Brush.radialGradient(
            colors = listOf(color.copy(alpha = 0.42f), Color.Transparent),
            center = center,
            radius = outerRadius * 1.6f
        ),
        radius = outerRadius * 1.6f,
        center = center
    )
    drawPath(star, color = color)
}

@Composable
fun MinimalGlyphIcon(
    iconKey: String,
    tint: Color = BalloonColors.TextSecondary,
    modifier: Modifier = Modifier,
    size: Dp = 18.dp
) {
    val measurer = rememberTextMeasurer()
    Canvas(modifier = modifier.size(size)) {
        val w = this.size.width
        val h = this.size.height
        val cx = w / 2f
        val cy = h / 2f
        val strokeW = (w * 0.085f).coerceAtLeast(1.4.dp.toPx())

        when (iconKey) {
            "atom" -> {
                listOf(0f, 60f, -60f).forEach { deg ->
                    withTransform({ rotate(deg, Offset(cx, cy)) }) {
                        drawOval(
                            color = tint,
                            topLeft = Offset(w * 0.08f, h * 0.32f),
                            size = Size(w * 0.84f, h * 0.36f),
                            style = Stroke(width = strokeW * 0.82f)
                        )
                    }
                }
                drawCircle(color = tint, radius = w * 0.09f, center = Offset(cx, cy))
            }

            "book" -> {
                val p = Path().apply {
                    moveTo(cx, h * 0.24f)
                    quadraticTo(w * 0.28f, h * 0.16f, w * 0.10f, h * 0.22f)
                    lineTo(w * 0.10f, h * 0.78f)
                    quadraticTo(w * 0.28f, h * 0.72f, cx, h * 0.80f)
                    quadraticTo(w * 0.72f, h * 0.72f, w * 0.90f, h * 0.78f)
                    lineTo(w * 0.90f, h * 0.22f)
                    quadraticTo(w * 0.72f, h * 0.16f, cx, h * 0.24f)
                }
                drawPath(p, color = tint, style = Stroke(width = strokeW, join = StrokeJoin.Round))
                drawLine(tint, Offset(cx, h * 0.24f), Offset(cx, h * 0.80f), strokeW)
            }

            "terminal" -> {
                drawRoundRect(
                    color = tint,
                    topLeft = Offset(w * 0.08f, h * 0.15f),
                    size = Size(w * 0.84f, h * 0.70f),
                    cornerRadius = CornerRadius(w * 0.16f, w * 0.16f),
                    style = Stroke(width = strokeW)
                )
                val chev = Path().apply {
                    moveTo(w * 0.26f, h * 0.37f)
                    lineTo(w * 0.42f, cy)
                    lineTo(w * 0.26f, h * 0.63f)
                }
                drawPath(chev, tint, style = Stroke(width = strokeW, cap = StrokeCap.Round, join = StrokeJoin.Round))
                drawLine(tint, Offset(w * 0.50f, h * 0.63f), Offset(w * 0.72f, h * 0.63f), strokeW, StrokeCap.Round)
            }

            "code" -> {
                val leftBr = Path().apply {
                    moveTo(w * 0.34f, h * 0.30f)
                    lineTo(w * 0.14f, cy)
                    lineTo(w * 0.34f, h * 0.70f)
                }
                val rightBr = Path().apply {
                    moveTo(w * 0.66f, h * 0.30f)
                    lineTo(w * 0.86f, cy)
                    lineTo(w * 0.66f, h * 0.70f)
                }
                drawPath(leftBr, tint, style = Stroke(width = strokeW, cap = StrokeCap.Round, join = StrokeJoin.Round))
                drawPath(rightBr, tint, style = Stroke(width = strokeW, cap = StrokeCap.Round, join = StrokeJoin.Round))
                drawLine(tint, Offset(w * 0.56f, h * 0.24f), Offset(w * 0.44f, h * 0.76f), strokeW, StrokeCap.Round)
            }

            "eye" -> {
                val eye = Path().apply {
                    moveTo(w * 0.08f, cy)
                    quadraticTo(cx, h * 0.16f, w * 0.92f, cy)
                    quadraticTo(cx, h * 0.84f, w * 0.08f, cy)
                    close()
                }
                drawPath(eye, tint, style = Stroke(width = strokeW, join = StrokeJoin.Round))
                drawCircle(tint, radius = w * 0.15f, center = Offset(cx, cy), style = Stroke(width = strokeW))
            }

            "grid" -> {
                drawRoundRect(
                    color = tint,
                    topLeft = Offset(w * 0.12f, h * 0.14f),
                    size = Size(w * 0.76f, h * 0.72f),
                    cornerRadius = CornerRadius(w * 0.12f, w * 0.12f),
                    style = Stroke(width = strokeW)
                )
                drawLine(tint, Offset(cx, h * 0.14f), Offset(cx, h * 0.86f), strokeW * 0.85f)
                drawLine(tint, Offset(w * 0.12f, h * 0.42f), Offset(w * 0.88f, h * 0.42f), strokeW * 0.85f)
                drawLine(tint, Offset(w * 0.12f, h * 0.64f), Offset(w * 0.88f, h * 0.64f), strokeW * 0.85f)
            }

            "sigma" -> {
                val layout = measurer.measure(
                    text = "Σ",
                    style = TextStyle(
                        color = tint,
                        fontSize = (size.value * 0.82f).sp,
                        fontWeight = FontWeight.SemiBold,
                        fontFamily = FontFamily.Serif
                    )
                )
                drawText(layout, topLeft = Offset(cx - layout.size.width / 2f, cy - layout.size.height / 2f))
            }

            "list" -> {
                for (i in 0..2) {
                    val y = h * (0.26f + i * 0.24f)
                    drawCircle(tint, radius = strokeW * 0.7f, center = Offset(w * 0.18f, y))
                    drawLine(tint, Offset(w * 0.34f, y), Offset(w * 0.86f, y), strokeW, StrokeCap.Round)
                }
            }

            "spark", "banana" -> {
                drawFourPointStar(Offset(cx - w * 0.06f, cy + h * 0.04f), w * 0.34f, tint)
                drawFourPointStar(Offset(w * 0.76f, h * 0.24f), w * 0.14f, tint)
            }

            "globe" -> {
                drawCircle(tint, radius = w * 0.38f, center = Offset(cx, cy), style = Stroke(width = strokeW))
                drawOval(
                    tint,
                    topLeft = Offset(cx - w * 0.18f, cy - w * 0.38f),
                    size = Size(w * 0.36f, w * 0.76f),
                    style = Stroke(width = strokeW * 0.85f)
                )
                drawLine(tint, Offset(cx - w * 0.38f, cy), Offset(cx + w * 0.38f, cy), strokeW * 0.85f)
            }

            "edit", "notepad" -> {
                val pen = Path().apply {
                    moveTo(w * 0.18f, h * 0.82f)
                    lineTo(w * 0.24f, h * 0.62f)
                    lineTo(w * 0.70f, h * 0.16f)
                    lineTo(w * 0.84f, h * 0.30f)
                    lineTo(w * 0.38f, h * 0.76f)
                    close()
                }
                drawPath(pen, tint, style = Stroke(width = strokeW, join = StrokeJoin.Round))
            }

            "bulb" -> {
                drawCircle(tint, radius = w * 0.26f, center = Offset(cx, h * 0.38f), style = Stroke(width = strokeW))
                drawLine(tint, Offset(w * 0.38f, h * 0.72f), Offset(w * 0.62f, h * 0.72f), strokeW, StrokeCap.Round)
                drawLine(tint, Offset(w * 0.42f, h * 0.83f), Offset(w * 0.58f, h * 0.83f), strokeW, StrokeCap.Round)
            }

            "star" -> {
                val star = Path()
                val outer = w * 0.40f
                val inner = outer * 0.44f
                for (i in 0 until 10) {
                    val r = if (i % 2 == 0) outer else inner
                    val a = Math.toRadians(i * 36.0 - 90.0)
                    val x = cx + (r * kotlin.math.cos(a)).toFloat()
                    val y = cy + (r * kotlin.math.sin(a)).toFloat()
                    if (i == 0) star.moveTo(x, y) else star.lineTo(x, y)
                }
                star.close()
                drawPath(star, color = Color(0xFFFBBF24))
            }
        }
    }
}
