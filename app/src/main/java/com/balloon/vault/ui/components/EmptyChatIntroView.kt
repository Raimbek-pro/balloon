package com.balloon.vault.ui.components

import android.graphics.Path as AndroidPath
import android.graphics.PathMeasure as AndroidPathMeasure
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.EaseInOutSine
import androidx.compose.animation.core.EaseOutCubic
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.keyframes
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.runtime.getValue
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.balloon.vault.R
import com.balloon.vault.ui.theme.BalloonColors
import kotlin.math.PI
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.sin

/**
 * Empty-Chat State Screen:
 * - Plain pure-transparent static `balloon_logo` (ZERO blue halo, ZERO animation!)
 * - Crisp bold white `"Let’s start?"` + conditional `"Vault context: <Folder>"`
 * - Native Compose `Canvas` in lower ~47% with true 3D perspective-foreshortened ribbons
 *   (extruded dark side-thickness walls, cast shadows, specular highlights) + 3D extruded
 *   mosaic rectangle tiles driven by a single one-shot 5s `Animatable(0f -> 1f)` (`EaseOutCubic`).
 */
@Composable
fun EmptyChatIntroView(
    attachedFolderName: String?,
    modifier: Modifier = Modifier
) {
    // One-shot 5-second animation — NO rememberInfiniteTransition!
    val introProgress = remember { Animatable(0f) }

    LaunchedEffect(Unit) {
        introProgress.animateTo(
            targetValue = 1f,
            animationSpec = tween(durationMillis = 5000, easing = EaseOutCubic)
        )
    }

    // Pre-allocated native paths, measures, mesh point arrays & palettes (zero alloc inside Canvas draw!)
    val ribbon1Curve = remember { AndroidPath() }
    val ribbon2Curve = remember { AndroidPath() }
    val mosaicCurve = remember { AndroidPath() }
    val pathMeasure = remember { AndroidPathMeasure() }
    val posBuf = remember { FloatArray(2) }
    val tanBuf = remember { FloatArray(2) }

    val samples = 68
    val leftX = remember { FloatArray(samples + 1) }
    val leftY = remember { FloatArray(samples + 1) }
    val rightX = remember { FloatArray(samples + 1) }
    val rightY = remember { FloatArray(samples + 1) }

    val meshFacePath = remember { Path() }
    val meshSidePath = remember { Path() }
    val meshShadowPath = remember { Path() }
    val meshRimPath = remember { Path() }

    val r1FaceColors = remember {
        listOf(
            Color(0xFFEC4899),
            Color(0xFFF43F5E),
            Color(0xFFFB923C),
            Color(0xFFFACC15),
            Color(0xFFF97316),
            Color(0xFFEC4899)
        )
    }
    val r1SideColors = remember {
        listOf(
            Color(0xFF831843),
            Color(0xFF9F1239),
            Color(0xFF9A3412),
            Color(0xFF854D0E),
            Color(0xFF9A3412),
            Color(0xFF831843)
        )
    }
    val r2FaceColors = remember {
        listOf(
            Color(0xFF2563EB),
            Color(0xFF3B82F6),
            Color(0xFF0EA5E9),
            Color(0xFF14B8A6),
            Color(0xFF2DD4BF)
        )
    }
    val r2SideColors = remember {
        listOf(
            Color(0xFF1E3A8A),
            Color(0xFF1D4ED8),
            Color(0xFF0369A1),
            Color(0xFF115E59),
            Color(0xFF0F766E)
        )
    }
    val mosaicTopColors = remember {
        listOf(
            Color(0xFFEF4444), // Red
            Color(0xFFF97316), // Orange
            Color(0xFFFACC15), // Yellow
            Color(0xFF84CC16), // Lime Green
            Color(0xFF38BDF8), // Sky Blue
            Color(0xFF4F46E5), // Indigo
            Color(0xFFA855F7), // Purple
            Color(0xFFEC4899), // Pink
            Color(0xFFF43F5E), // Coral
            Color(0xFFFB923C)  // Warm Orange
        )
    }
    val mosaicSideColors = remember {
        listOf(
            Color(0xFF991B1B),
            Color(0xFF9A3412),
            Color(0xFFA16207),
            Color(0xFF3F6212),
            Color(0xFF0369A1),
            Color(0xFF312E81),
            Color(0xFF6B21A8),
            Color(0xFF9D174D),
            Color(0xFF9F1239),
            Color(0xFF9A3412)
        )
    }

    Box(modifier = modifier.fillMaxSize()) {
        // 1. Lower ~47% Native 3D Perspective Ribbon Canvas
        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .fillMaxHeight(0.47f)
                .align(Alignment.BottomCenter)
                .graphicsLayer()
        ) {
            val w = size.width
            val h = size.height
            if (w <= 0f || h <= 0f) return@Canvas

            val p = introProgress.value
            val settle = 1f - p
            val wave1 = sin(p * 2.4f * PI).toFloat() * settle * (h * 0.085f)
            val wave2 = sin((p * 2.1f + 0.5f) * PI).toFloat() * settle * (h * 0.075f)
            val wave3 = sin((p * 1.9f + 0.85f) * PI).toFloat() * settle * (h * 0.045f)

            val baseHalfWidth = (w * 0.032f).coerceIn(9.dp.toPx(), 15.dp.toPx())

            // --- Ribbon 1: Coral-Pink -> Yellow/Orange 3D Twisted Band ---
            ribbon1Curve.reset()
            ribbon1Curve.moveTo(-w * 0.08f, h * 0.14f + wave1 * 0.4f)
            ribbon1Curve.cubicTo(
                w * 0.20f, h * 0.05f - wave1 * 0.8f,
                w * 0.24f, h * 0.84f + wave1,
                w * 0.56f, h * 0.78f - wave1 * 0.5f
            )
            ribbon1Curve.cubicTo(
                w * 0.80f, h * 0.72f - wave1 * 0.6f,
                w * 0.82f, h * 0.15f + wave1 * 0.5f,
                w * 1.08f, h * 0.20f
            )

            drawExtruded3DRibbon(
                curve = ribbon1Curve,
                measure = pathMeasure,
                posBuf = posBuf,
                tanBuf = tanBuf,
                samples = samples,
                leftX = leftX,
                leftY = leftY,
                rightX = rightX,
                rightY = rightY,
                facePath = meshFacePath,
                sidePath = meshSidePath,
                shadowPath = meshShadowPath,
                rimPath = meshRimPath,
                baseHalfW = baseHalfWidth * 1.06f,
                twistPhase = 0.35f,
                extrudeDx = 3.5.dp.toPx(),
                extrudeDy = 7.5.dp.toPx(),
                faceBrush = Brush.horizontalGradient(r1FaceColors, startX = 0f, endX = w),
                sideBrush = Brush.horizontalGradient(r1SideColors, startX = 0f, endX = w)
            )

            // --- Ribbon 2: Vivid Blue -> Teal 3D Twisted Band ---
            ribbon2Curve.reset()
            ribbon2Curve.moveTo(-w * 0.08f, h * 0.35f - wave2 * 0.45f)
            ribbon2Curve.cubicTo(
                w * 0.14f, h * 0.43f + wave2,
                w * 0.13f, h * 0.69f - wave2 * 0.5f,
                w * 0.45f, h * 0.62f + wave2 * 0.45f
            )
            ribbon2Curve.cubicTo(
                w * 0.70f, h * 0.56f - wave2 * 0.55f,
                w * 0.84f, h * 0.45f + wave2 * 0.4f,
                w * 1.08f, h * 0.32f
            )

            drawExtruded3DRibbon(
                curve = ribbon2Curve,
                measure = pathMeasure,
                posBuf = posBuf,
                tanBuf = tanBuf,
                samples = samples,
                leftX = leftX,
                leftY = leftY,
                rightX = rightX,
                rightY = rightY,
                facePath = meshFacePath,
                sidePath = meshSidePath,
                shadowPath = meshShadowPath,
                rimPath = meshRimPath,
                baseHalfW = baseHalfWidth * 0.96f,
                twistPhase = 1.4f,
                extrudeDx = 3.0.dp.toPx(),
                extrudeDy = 6.5.dp.toPx(),
                faceBrush = Brush.horizontalGradient(r2FaceColors, startX = 0f, endX = w),
                sideBrush = Brush.horizontalGradient(r2SideColors, startX = 0f, endX = w)
            )

            // --- Ribbon 3: 3D Perspective Extruded Mosaic Rectangle Tiles ---
            mosaicCurve.reset()
            mosaicCurve.moveTo(-w * 0.06f, h * 0.94f + wave3 * 0.35f)
            mosaicCurve.cubicTo(
                w * 0.30f, h * 0.77f - wave3,
                w * 0.56f, h * 0.55f + wave3,
                w * 0.74f, h * 0.28f - wave3 * 0.45f
            )
            mosaicCurve.cubicTo(
                w * 0.85f, h * 0.13f + wave3 * 0.35f,
                w * 0.95f, h * 0.10f,
                w * 1.08f, h * 0.06f
            )

            pathMeasure.setPath(mosaicCurve, false)
            val totalLen = pathMeasure.length
            if (totalLen > 1f) {
                val tileCount = mosaicTopColors.size
                val baseTileW = (totalLen / tileCount) * 0.84f
                val baseTileH = (baseHalfWidth * 1.92f).coerceIn(18.dp.toPx(), 27.dp.toPx())
                val glideShift = -settle * (totalLen * 0.34f)
                val tileDepthY = 4.8.dp.toPx()
                val tileDepthX = 1.8.dp.toPx()

                for (i in 0 until tileCount) {
                    val tNorm = (i + 0.5f) / tileCount
                    val dist = tNorm * totalLen + glideShift
                    if (dist < -baseTileW * 0.6f || dist > totalLen + baseTileW * 0.6f) continue
                    val clampedDist = dist.coerceIn(0f, totalLen)
                    if (!pathMeasure.getPosTan(clampedDist, posBuf, tanBuf)) continue

                    val cx = posBuf[0]
                    val cy = posBuf[1]
                    val angleDeg = (atan2(tanBuf[1].toDouble(), tanBuf[0].toDouble()) * 180.0 / PI).toFloat()

                    // Perspective foreshortening: closer/larger in lower-left foreground, subtly sleeker near top-right
                    val perspectiveScale = (1.10f - tNorm * 0.16f).coerceIn(0.88f, 1.12f)
                    val tw = baseTileW * perspectiveScale
                    val th = baseTileH * perspectiveScale
                    val corner = CornerRadius(5.5.dp.toPx() * perspectiveScale, 5.5.dp.toPx() * perspectiveScale)

                    val topColor = mosaicTopColors[i % mosaicTopColors.size]
                    val sideColor = mosaicSideColors[i % mosaicSideColors.size]

                    rotate(degrees = angleDeg, pivot = Offset(cx, cy)) {
                        // 1. Soft cast drop shadow onto underlying ribbons
                        drawRoundRect(
                            color = Color.Black.copy(alpha = 0.62f),
                            topLeft = Offset(cx - tw / 2f + tileDepthX * 1.8f, cy - th / 2f + tileDepthY * 1.85f),
                            size = Size(tw, th),
                            cornerRadius = corner
                        )
                        // 2. 3D Extruded dark bottom/side thickness wall
                        drawRoundRect(
                            color = sideColor,
                            topLeft = Offset(cx - tw / 2f + tileDepthX, cy - th / 2f + tileDepthY),
                            size = Size(tw, th),
                            cornerRadius = corner
                        )
                        // 3. Satin lit top tile face
                        drawRoundRect(
                            color = topColor,
                            topLeft = Offset(cx - tw / 2f, cy - th / 2f),
                            size = Size(tw, th),
                            cornerRadius = corner
                        )
                        // 4. Directional top-left specular bevel highlight
                        drawRoundRect(
                            color = Color.White.copy(alpha = 0.28f),
                            topLeft = Offset(cx - tw / 2f + 1.5.dp.toPx(), cy - th / 2f + 1.2.dp.toPx()),
                            size = Size(tw - 3.dp.toPx(), th * 0.26f),
                            cornerRadius = CornerRadius(3.dp.toPx(), 3.dp.toPx())
                        )
                        // 5. Crisp subtle dark bottom inner rim on top face
                        drawRoundRect(
                            color = Color.Black.copy(alpha = 0.18f),
                            topLeft = Offset(cx - tw / 2f, cy - th / 2f),
                            size = Size(tw, th),
                            cornerRadius = corner,
                            style = Stroke(width = 0.9.dp.toPx())
                        )
                    }
                }
            }
        }

        // 2. Centered Plain Static Balloon Logo + "Let’s start?" + Conditional Vault Context Subtitle
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .align(Alignment.TopCenter)
                .padding(top = 84.dp, start = 24.dp, end = 24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            // Hero Balloon with subtle 5-second periodic light-reflection sheen (Offscreen + SrcAtop, zero background bleed)
            val sheenTransition = rememberInfiniteTransition(label = "balloon_sheen")
            val sheenProgress by sheenTransition.animateFloat(
                initialValue = -0.6f,
                targetValue = 1.6f,
                animationSpec = infiniteRepeatable(
                    animation = keyframes {
                        durationMillis = 5000
                        -0.6f at 0
                        -0.6f at 4200
                        1.6f at 4950 using FastOutSlowInEasing
                        -0.6f at 5000
                    },
                    repeatMode = RepeatMode.Restart
                ),
                label = "balloon_sheen_progress"
            )
            val floatOffsetDp by sheenTransition.animateFloat(
                initialValue = -2f,
                targetValue = 2f,
                animationSpec = infiniteRepeatable(
                    animation = tween(durationMillis = 3200, easing = EaseInOutSine),
                    repeatMode = RepeatMode.Reverse
                ),
                label = "balloon_float_y"
            )

            Image(
                painter = painterResource(id = R.drawable.balloon_logo),
                contentDescription = "Balloon",
                contentScale = ContentScale.Fit,
                modifier = Modifier
                    .size(width = 104.dp, height = 166.dp)
                    .graphicsLayer {
                        translationY = floatOffsetDp.dp.toPx()
                        compositingStrategy = CompositingStrategy.Offscreen
                    }
                    .drawWithContent {
                        drawContent()
                        // Only draw glossy sweep during active ~750ms window (zero cost during 4.2s hold)
                        if (sheenProgress > -0.55f && sheenProgress < 1.55f) {
                            val w = size.width
                            val h = size.height
                            val bandW = w * 0.42f
                            val cx = sheenProgress * w
                            // ~28° tilted diagonal sheen band masked strictly to the balloon's alpha via SrcAtop
                            val tiltDx = h * 0.24f
                            val sheenBrush = Brush.linearGradient(
                                colors = listOf(
                                    Color.Transparent,
                                    Color.White.copy(alpha = 0.38f),
                                    Color.White.copy(alpha = 0.12f),
                                    Color.Transparent
                                ),
                                start = Offset(cx - bandW - tiltDx, 0f),
                                end = Offset(cx + bandW + tiltDx, h)
                            )
                            drawRect(
                                brush = sheenBrush,
                                blendMode = BlendMode.SrcAtop
                            )
                        }
                    }
            )

            Spacer(modifier = Modifier.height(14.dp))

            Text(
                text = "Let\u2019s start?",
                color = BalloonColors.TextPrimary,
                fontSize = 31.sp,
                fontWeight = FontWeight.Bold,
                letterSpacing = (-0.6).sp,
                textAlign = TextAlign.Center
            )

            if (!attachedFolderName.isNullOrBlank()) {
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = "Vault context: $attachedFolderName",
                    color = BalloonColors.TextSecondary,
                    fontSize = 14.sp,
                    textAlign = TextAlign.Center
                )
            }
        }
    }
}

/**
 * Renders a 3D perspective-foreshortened ribbon band with extruded dark underside wall,
 * cast shadow, and top-edge specular rim using only pre-allocated buffers.
 */
private fun DrawScope.drawExtruded3DRibbon(
    curve: AndroidPath,
    measure: AndroidPathMeasure,
    posBuf: FloatArray,
    tanBuf: FloatArray,
    samples: Int,
    leftX: FloatArray,
    leftY: FloatArray,
    rightX: FloatArray,
    rightY: FloatArray,
    facePath: Path,
    sidePath: Path,
    shadowPath: Path,
    rimPath: Path,
    baseHalfW: Float,
    twistPhase: Float,
    extrudeDx: Float,
    extrudeDy: Float,
    faceBrush: Brush,
    sideBrush: Brush
) {
    measure.setPath(curve, false)
    val len = measure.length
    if (len <= 1f) return

    for (i in 0..samples) {
        val t = i.toFloat() / samples.toFloat()
        measure.getPosTan(t * len, posBuf, tanBuf)
        val tx = tanBuf[0]
        val ty = tanBuf[1]
        val mag = hypot(tx.toDouble(), ty.toDouble()).toFloat().coerceAtLeast(0.001f)
        // Normal perpendicular to curve
        val nx = -ty / mag
        val ny = tx / mag

        // 3D perspective twist & depth width modulation (wider facing camera, sleeker around steep turns)
        val twistFactor = 0.62f + 0.44f * kotlin.math.abs(cos((t * 2.2f * PI + twistPhase).toDouble()).toFloat())
        val halfW = baseHalfW * twistFactor

        leftX[i] = posBuf[0] + nx * halfW
        leftY[i] = posBuf[1] + ny * halfW
        rightX[i] = posBuf[0] - nx * halfW
        rightY[i] = posBuf[1] - ny * halfW
    }

    // Build cast shadow ribbon (offset down-right)
    shadowPath.reset()
    shadowPath.moveTo(leftX[0] + extrudeDx * 1.8f, leftY[0] + extrudeDy * 1.8f)
    for (i in 1..samples) shadowPath.lineTo(leftX[i] + extrudeDx * 1.8f, leftY[i] + extrudeDy * 1.8f)
    for (i in samples downTo 0) shadowPath.lineTo(rightX[i] + extrudeDx * 1.8f, rightY[i] + extrudeDy * 1.8f)
    shadowPath.close()
    drawPath(shadowPath, color = Color.Black.copy(alpha = 0.56f))

    // Build 3D extruded underside/thickness wall
    sidePath.reset()
    sidePath.moveTo(leftX[0] + extrudeDx, leftY[0] + extrudeDy)
    for (i in 1..samples) sidePath.lineTo(leftX[i] + extrudeDx, leftY[i] + extrudeDy)
    for (i in samples downTo 0) sidePath.lineTo(rightX[i] + extrudeDx, rightY[i] + extrudeDy)
    sidePath.close()
    drawPath(sidePath, brush = sideBrush)

    // Build main lit top ribbon face
    facePath.reset()
    facePath.moveTo(leftX[0], leftY[0])
    for (i in 1..samples) facePath.lineTo(leftX[i], leftY[i])
    for (i in samples downTo 0) facePath.lineTo(rightX[i], rightY[i])
    facePath.close()
    drawPath(facePath, brush = faceBrush)

    // Crisp specular edge highlight along upper contour
    rimPath.reset()
    rimPath.moveTo(rightX[0], rightY[0])
    for (i in 1..samples) rimPath.lineTo(rightX[i], rightY[i])
    drawPath(
        rimPath,
        color = Color.White.copy(alpha = 0.26f),
        style = Stroke(width = 1.5.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round)
    )
}

/**
 * Clean Compose-New-Chat icon (rounded square/arc with diagonal pen inside)
 * replacing the 3-lines-and-pen icon.
 */
@Composable
fun ComposePenBoxIcon(
    tint: Color = BalloonColors.TextSecondary,
    modifier: Modifier = Modifier
) {
    Canvas(modifier = modifier.size(21.dp)) {
        val w = size.width
        val h = size.height
        val stroke = 1.9.dp.toPx()

        val boxPath = Path().apply {
            moveTo(w * 0.56f, h * 0.16f)
            lineTo(w * 0.30f, h * 0.16f)
            quadraticTo(w * 0.12f, h * 0.16f, w * 0.12f, h * 0.36f)
            lineTo(w * 0.12f, h * 0.68f)
            quadraticTo(w * 0.12f, h * 0.88f, w * 0.32f, h * 0.88f)
            lineTo(w * 0.66f, h * 0.88f)
            quadraticTo(w * 0.86f, h * 0.88f, w * 0.86f, h * 0.68f)
            lineTo(w * 0.86f, h * 0.46f)
        }
        drawPath(
            path = boxPath,
            color = tint,
            style = Stroke(width = stroke, cap = StrokeCap.Round, join = StrokeJoin.Round)
        )

        val penPath = Path().apply {
            moveTo(w * 0.42f, h * 0.60f)
            lineTo(w * 0.47f, h * 0.44f)
            lineTo(w * 0.77f, h * 0.14f)
            quadraticTo(w * 0.83f, h * 0.08f, w * 0.89f, h * 0.14f)
            quadraticTo(w * 0.94f, h * 0.20f, w * 0.88f, h * 0.26f)
            lineTo(w * 0.58f, h * 0.56f)
            close()
        }
        drawPath(
            path = penPath,
            color = tint,
            style = Stroke(width = stroke, cap = StrokeCap.Round, join = StrokeJoin.Round)
        )
    }
}
