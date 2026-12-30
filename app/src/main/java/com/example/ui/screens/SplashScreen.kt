package com.example.ui.screens

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

private val SplashBgTop = Color(0xFF06182C)
private val SplashBgMid = Color(0xFF051324)
private val SplashBgBottom = Color(0xFF030B16)
private val SplashGoldLight = Color(0xFFF9E6B3)
private val SplashGoldMain = Color(0xFFE0BD72)
private val SplashGoldDark = Color(0xFF9E7732)
private val SplashTextWhite = Color(0xFFF4F7FB)

@Composable
fun SplashScreen(
    onFinished: () -> Unit
) {
    val frameAlpha = remember { Animatable(0f) }
    val emblemAlpha = remember { Animatable(0f) }
    val emblemScale = remember { Animatable(0.84f) }
    val titleAlpha = remember { Animatable(0f) }
    val titleOffset = remember { Animatable(18f) }
    val dividerAlpha = remember { Animatable(0f) }
    val dividerOffset = remember { Animatable(14f) }
    val subtitleAlpha = remember { Animatable(0f) }
    val subtitleOffset = remember { Animatable(14f) }
    val loaderAlpha = remember { Animatable(0f) }
    val loaderOffset = remember { Animatable(14f) }
    val progressAnim = remember { Animatable(0f) }
    val chevronAlpha = remember { Animatable(0f) }
    val footerAlpha = remember { Animatable(0f) }

    LaunchedEffect(Unit) {
        launch {
            delay(150)
            frameAlpha.animateTo(1f, tween(900, easing = FastOutSlowInEasing))
        }
        launch {
            delay(150)
            launch { emblemAlpha.animateTo(1f, tween(950, easing = FastOutSlowInEasing)) }
            launch { emblemScale.animateTo(1f, tween(1000, easing = FastOutSlowInEasing)) }
        }
        launch {
            delay(450)
            launch { titleAlpha.animateTo(1f, tween(800, easing = FastOutSlowInEasing)) }
            launch { titleOffset.animateTo(0f, tween(800, easing = FastOutSlowInEasing)) }
        }
        launch {
            delay(650)
            launch { dividerAlpha.animateTo(1f, tween(800, easing = FastOutSlowInEasing)) }
            launch { dividerOffset.animateTo(0f, tween(800, easing = FastOutSlowInEasing)) }
        }
        launch {
            delay(850)
            launch { subtitleAlpha.animateTo(1f, tween(800, easing = FastOutSlowInEasing)) }
            launch { subtitleOffset.animateTo(0f, tween(800, easing = FastOutSlowInEasing)) }
        }
        launch {
            delay(1050)
            launch { loaderAlpha.animateTo(1f, tween(800, easing = FastOutSlowInEasing)) }
            launch { loaderOffset.animateTo(0f, tween(800, easing = FastOutSlowInEasing)) }
        }
        launch {
            delay(1200)
            progressAnim.animateTo(1f, tween(2100, easing = FastOutSlowInEasing))
        }
        launch {
            delay(1350)
            chevronAlpha.animateTo(1f, tween(800, easing = FastOutSlowInEasing))
        }
        launch {
            delay(1500)
            footerAlpha.animateTo(1f, tween(800, easing = FastOutSlowInEasing))
        }

        delay(3400)
        onFinished()
    }

    val infiniteTransition = rememberInfiniteTransition(label = "splash_infinite")
    val twinkle1 by infiniteTransition.animateFloat(
        initialValue = 0f, targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(2250, easing = FastOutSlowInEasing), RepeatMode.Reverse),
        label = "tw1"
    )
    val twinkle2 by infiniteTransition.animateFloat(
        initialValue = 0f, targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(2250, 750, FastOutSlowInEasing), RepeatMode.Reverse),
        label = "tw2"
    )
    val twinkle3 by infiniteTransition.animateFloat(
        initialValue = 0f, targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(2250, 1450, FastOutSlowInEasing), RepeatMode.Reverse),
        label = "tw3"
    )
    val chev1 by infiniteTransition.animateFloat(
        initialValue = 0f, targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(750, easing = LinearEasing), RepeatMode.Reverse),
        label = "c1"
    )
    val chev2 by infiniteTransition.animateFloat(
        initialValue = 0f, targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(750, 200, LinearEasing), RepeatMode.Reverse),
        label = "c2"
    )

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(listOf(SplashBgTop, SplashBgMid, SplashBgBottom))
            )
            .testTag("splash_screen")
    ) {
        // Radial ambient background glows + bottom flowing waves + sparkles
        Canvas(modifier = Modifier.fillMaxSize()) {
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(Color(0xFF1C5082).copy(alpha = 0.45f), Color.Transparent),
                    center = Offset(size.width * 0.5f, size.height * 0.34f),
                    radius = size.maxDimension * 0.55f
                ),
                center = Offset(size.width * 0.5f, size.height * 0.34f),
                radius = size.maxDimension * 0.55f
            )
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(Color(0xFF103052).copy(alpha = 0.50f), Color.Transparent),
                    center = Offset(size.width * 0.5f, size.height * 0.80f),
                    radius = size.maxDimension * 0.58f
                ),
                center = Offset(size.width * 0.5f, size.height * 0.80f),
                radius = size.maxDimension * 0.58f
            )

            drawSplashWaves()
            drawSplashSparkle(size.width * 0.78f, size.height * 0.16f, 2.5.dp.toPx(), twinkle1)
            drawSplashSparkle(size.width * 0.66f, size.height * 0.21f, 2.0.dp.toPx(), twinkle2)
            drawSplashSparkle(size.width * 0.82f, size.height * 0.28f, 3.0.dp.toPx(), twinkle3)
            drawSplashSparkle(size.width * 0.26f, size.height * 0.20f, 2.0.dp.toPx(), twinkle2)
            drawSplashSparkle(size.width * 0.20f, size.height * 0.40f, 2.5.dp.toPx(), twinkle1)
            drawSplashSparkle(size.width * 0.76f, size.height * 0.46f, 2.0.dp.toPx(), twinkle3)
        }

        // Art-deco golden corner frame respecting system bars
        Box(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
                .padding(16.dp)
                .graphicsLayer { alpha = frameAlpha.value }
        ) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                drawCornerOrnaments()
            }
        }

        // Main centered content
        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
                .padding(horizontal = 24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Spacer(modifier = Modifier.height(10.dp))

            // Golden Emblem Circle
            Box(
                modifier = Modifier
                    .size(248.dp)
                    .graphicsLayer {
                        alpha = emblemAlpha.value
                        scaleX = emblemScale.value
                        scaleY = emblemScale.value
                    },
                contentAlignment = Alignment.Center
            ) {
                // Ambient gold halo behind ring
                Box(
                    modifier = Modifier
                        .size(276.dp)
                        .background(
                            Brush.radialGradient(
                                colors = listOf(
                                    SplashGoldMain.copy(alpha = 0.30f),
                                    SplashGoldMain.copy(alpha = 0.08f),
                                    Color.Transparent
                                )
                            ),
                            shape = CircleShape
                        )
                )

                // Outer delicate gold hairline ring
                Box(
                    modifier = Modifier
                        .size(248.dp)
                        .border(1.5.dp, SplashGoldMain.copy(alpha = 0.75f), CircleShape)
                        .padding(5.dp)
                        .border(4.dp, SplashGoldMain, CircleShape)
                        .clip(CircleShape)
                        .background(
                            Brush.radialGradient(
                                colors = listOf(
                                    Color(0xFF163D66),
                                    Color(0xFF0A2340),
                                    Color(0xFF051428)
                                ),
                                center = Offset.Unspecified
                            )
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center,
                        modifier = Modifier.padding(top = 6.dp, bottom = 14.dp)
                    ) {
                        SplashEmblemIllustration(
                            modifier = Modifier.size(width = 160.dp, height = 116.dp)
                        )
                        Text(
                            text = "الإداري الشامل",
                            style = TextStyle(
                                color = Color.White,
                                fontSize = 21.sp,
                                fontWeight = FontWeight.Black,
                                lineHeight = 24.sp,
                                shadow = Shadow(
                                    color = Color.Black.copy(alpha = 0.75f),
                                    offset = Offset(0f, 3f),
                                    blurRadius = 8f
                                )
                            ),
                            textAlign = TextAlign.Center
                        )
                        Text(
                            text = "للقات",
                            style = TextStyle(
                                color = Color(0xFFF5E2B5),
                                fontSize = 19.sp,
                                fontWeight = FontWeight.ExtraBold,
                                lineHeight = 22.sp,
                                shadow = Shadow(
                                    color = Color.Black.copy(alpha = 0.7f),
                                    offset = Offset(0f, 2f),
                                    blurRadius = 6f
                                )
                            ),
                            textAlign = TextAlign.Center
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(30.dp))

            // Main Golden Title
            Text(
                text = "الإداري الشامل للقات",
                style = TextStyle(
                    fontSize = 31.sp,
                    fontWeight = FontWeight.Black,
                    lineHeight = 40.sp,
                    brush = Brush.verticalGradient(
                        listOf(Color(0xFFFFF6D9), Color(0xFFEDD08C), Color(0xFFC89F50))
                    ),
                    shadow = Shadow(
                        color = SplashGoldMain.copy(alpha = 0.35f),
                        offset = Offset(0f, 0f),
                        blurRadius = 14f
                    )
                ),
                textAlign = TextAlign.Center,
                modifier = Modifier.graphicsLayer {
                    alpha = titleAlpha.value
                    translationY = titleOffset.value
                }
            )

            Spacer(modifier = Modifier.height(10.dp))

            // Golden Star Divider
            SplashStarDivider(
                modifier = Modifier
                    .fillMaxWidth(0.76f)
                    .widthIn(max = 290.dp)
                    .graphicsLayer {
                        alpha = dividerAlpha.value
                        translationY = dividerOffset.value
                    }
            )

            Spacer(modifier = Modifier.height(10.dp))

            // Subtitle
            Text(
                text = "نظام إدارة عصري",
                style = TextStyle(
                    fontSize = 19.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = SplashTextWhite,
                    shadow = Shadow(
                        color = Color.Black.copy(alpha = 0.6f),
                        offset = Offset(0f, 2f),
                        blurRadius = 10f
                    )
                ),
                textAlign = TextAlign.Center,
                modifier = Modifier.graphicsLayer {
                    alpha = subtitleAlpha.value
                    translationY = subtitleOffset.value
                }
            )

            Spacer(modifier = Modifier.height(26.dp))

            // Golden Pill Progress Bar
            Box(
                modifier = Modifier
                    .fillMaxWidth(0.80f)
                    .widthIn(max = 290.dp)
                    .height(15.dp)
                    .graphicsLayer {
                        alpha = loaderAlpha.value
                        translationY = loaderOffset.value
                    }
                    .clip(RoundedCornerShape(20.dp))
                    .background(Color(0xFF04101E).copy(alpha = 0.78f))
                    .border(1.5.dp, SplashGoldMain, RoundedCornerShape(20.dp))
                    .padding(2.5.dp),
                contentAlignment = Alignment.CenterStart
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxHeight()
                        .fillMaxWidth(progressAnim.value.coerceIn(0f, 1f))
                        .clip(RoundedCornerShape(16.dp))
                        .background(
                            Brush.horizontalGradient(
                                listOf(
                                    Color(0xFFB88E42),
                                    Color(0xFFF7E1A5),
                                    Color(0xFFFFF5D6)
                                )
                            )
                        )
                )
            }

            Spacer(modifier = Modifier.height(52.dp))
        }

        // Bottom pulsing gold chevrons
        Column(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .navigationBarsPadding()
                .padding(bottom = 58.dp)
                .graphicsLayer { alpha = chevronAlpha.value },
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            SplashChevron(alpha = 0.35f + 0.65f * chev1, offsetY = (-1f + 3f * chev1).dp)
            SplashChevron(
                alpha = 0.35f + 0.65f * chev2,
                offsetY = (-1f + 3f * chev2).dp,
                modifier = Modifier.offset(y = (-6).dp)
            )
        }

        // Footer Credits
        Row(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .navigationBarsPadding()
                .padding(bottom = 20.dp)
                .fillMaxWidth(0.85f)
                .widthIn(max = 340.dp)
                .graphicsLayer { alpha = footerAlpha.value },
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Box(
                modifier = Modifier
                    .weight(1f)
                    .height(1.dp)
                    .background(
                        Brush.horizontalGradient(
                            listOf(Color.Transparent, SplashGoldMain.copy(alpha = 0.65f))
                        )
                    )
            )
            Text(
                text = buildAnnotatedString {
                    withStyle(SpanStyle(color = Color(0xFFE6ECF2), fontWeight = FontWeight.SemiBold)) {
                        append("من تصميم ")
                    }
                    withStyle(SpanStyle(color = SplashGoldLight, fontWeight = FontWeight.Bold)) {
                        append("رياض اليافعي")
                    }
                },
                fontSize = 15.sp,
                textAlign = TextAlign.Center
            )
            Box(
                modifier = Modifier
                    .weight(1f)
                    .height(1.dp)
                    .background(
                        Brush.horizontalGradient(
                            listOf(SplashGoldMain.copy(alpha = 0.65f), Color.Transparent)
                        )
                    )
            )
        }
    }
}

private fun DrawScope.drawSplashWaves() {
    val w = size.width
    val h = size.height
    val waveTop = h - (h * 0.30f).coerceAtLeast(180.dp.toPx())
    val waveH = h - waveTop

    fun wy(normY: Float) = waveTop + (normY / 320f) * waveH

    val wave1Fill = Path().apply {
        moveTo(0f, wy(140f))
        cubicTo(w * 0.25f, wy(40f), w * 0.50f, wy(240f), w, wy(100f))
        lineTo(w, h)
        lineTo(0f, h)
        close()
    }
    drawPath(
        path = wave1Fill,
        brush = Brush.verticalGradient(
            colors = listOf(Color(0xFF14385E).copy(alpha = 0.45f), Color(0xFF030B16).copy(alpha = 0.90f)),
            startY = waveTop,
            endY = h
        )
    )

    val goldWaveBrush = Brush.horizontalGradient(
        0.0f to SplashGoldMain.copy(alpha = 0f),
        0.45f to SplashGoldMain.copy(alpha = 0.45f),
        0.80f to SplashGoldMain.copy(alpha = 0.18f),
        1.0f to SplashGoldMain.copy(alpha = 0f)
    )

    val wave1Stroke = Path().apply {
        moveTo(0f, wy(140f))
        cubicTo(w * 0.25f, wy(40f), w * 0.50f, wy(240f), w, wy(100f))
    }
    drawPath(wave1Stroke, brush = goldWaveBrush, style = Stroke(width = 2.dp.toPx()))

    val wave2Fill = Path().apply {
        moveTo(0f, wy(210f))
        cubicTo(w * 0.29f, wy(290f), w * 0.68f, wy(90f), w, wy(190f))
        lineTo(w, h)
        lineTo(0f, h)
        close()
    }
    drawPath(wave2Fill, color = Color(0xFF081A30).copy(alpha = 0.55f))

    val wave2Stroke = Path().apply {
        moveTo(0f, wy(210f))
        cubicTo(w * 0.29f, wy(290f), w * 0.68f, wy(90f), w, wy(190f))
    }
    drawPath(wave2Stroke, brush = goldWaveBrush, style = Stroke(width = 1.5.dp.toPx()))
}

private fun DrawScope.drawCornerOrnaments() {
    val c = 56.dp.toPx()
    val stroke = Stroke(width = 1.5.dp.toPx())
    val w = size.width
    val h = size.height

    fun drawSingleCorner(originX: Float, originY: Float, sx: Float, sy: Float) {
        withTransform({
            translate(originX, originY)
            scale(sx, sy, Offset.Zero)
        }) {
            val scale = c / 60f
            val p1 = Path().apply {
                moveTo(2f * scale, 2f * scale)
                lineTo(58f * scale, 2f * scale)
                lineTo(58f * scale, 58f * scale)
            }
            val p2 = Path().apply {
                moveTo(12f * scale, 10f * scale)
                lineTo(50f * scale, 10f * scale)
                lineTo(50f * scale, 48f * scale)
            }
            val p3 = Path().apply {
                moveTo(2f * scale, 10f * scale)
                lineTo(12f * scale, 10f * scale)
                lineTo(12f * scale, 2f * scale)
            }
            val p4 = Path().apply {
                moveTo(50f * scale, 58f * scale)
                lineTo(50f * scale, 48f * scale)
                lineTo(58f * scale, 48f * scale)
            }
            drawPath(p1, SplashGoldMain.copy(alpha = 0.88f), style = stroke)
            drawPath(p2, SplashGoldMain.copy(alpha = 0.72f), style = stroke)
            drawPath(p3, SplashGoldMain.copy(alpha = 0.80f), style = stroke)
            drawPath(p4, SplashGoldMain.copy(alpha = 0.80f), style = stroke)
        }
    }

    drawSingleCorner(w, 0f, -1f, 1f)   // top-right
    drawSingleCorner(0f, 0f, 1f, 1f)    // top-left
    drawSingleCorner(w, h, -1f, -1f)    // bottom-right
    drawSingleCorner(0f, h, 1f, -1f)    // bottom-left
}

private fun DrawScope.drawSplashSparkle(x: Float, y: Float, radius: Float, progress: Float) {
    val cy = y + 8.dp.toPx() - 18.dp.toPx() * progress
    val r = radius * (0.6f + 0.5f * progress)
    val a = progress * 0.9f
    if (a <= 0.02f) return
    drawCircle(
        brush = Brush.radialGradient(
            colors = listOf(Color(0xFFFFF8DC).copy(alpha = a), SplashGoldMain.copy(alpha = a * 0.6f), Color.Transparent),
            center = Offset(x, cy),
            radius = r * 3f
        ),
        center = Offset(x, cy),
        radius = r * 3f
    )
}

@Composable
private fun SplashEmblemIllustration(modifier: Modifier = Modifier) {
    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
        BoxWithConstraints(modifier = modifier) {
            val w = maxWidth
            val h = maxHeight
            Canvas(modifier = Modifier.fillMaxSize()) {
                val sx = size.width / 180f
                val sy = size.height / 132f
                fun p(x: Float, y: Float) = Offset(x * sx, y * sy)

                val goldBrush = Brush.linearGradient(
                    listOf(Color(0xFFFFF0C1), Color(0xFFE2BC6B), Color(0xFFA87C2D)),
                    start = p(0f, 0f),
                    end = p(180f, 132f)
                )
                val blueBrush = Brush.verticalGradient(
                    listOf(Color(0xFF2C6DB3), Color(0xFF10325A)),
                    startY = 26f * sy,
                    endY = 68f * sy
                )
                val leafBrush = Brush.linearGradient(
                    listOf(Color(0xFF245C38), Color(0xFF78BE66)),
                    start = p(22f, 92f),
                    end = p(104f, 24f)
                )

                // White crescent & rising ribbon arrow
                drawPath(
                    Path().apply {
                        moveTo(36f * sx, 92f * sy)
                        cubicTo(24f * sx, 68f * sy, 30f * sx, 42f * sy, 46f * sx, 28f * sy)
                        cubicTo(39f * sx, 54f * sy, 49f * sx, 78f * sy, 72f * sx, 93f * sy)
                        close()
                    },
                    color = Color.White.copy(alpha = 0.92f)
                )
                drawPath(
                    Path().apply {
                        moveTo(82f * sx, 96f * sy)
                        lineTo(142f * sx, 36f * sy)
                        lineTo(142f * sx, 54f * sy)
                        lineTo(96f * sx, 100f * sy)
                        close()
                    },
                    color = Color.White.copy(alpha = 0.92f)
                )

                // Bar chart columns
                drawRoundRect(blueBrush, topLeft = p(74f, 42f), size = Size(9f * sx, 26f * sy), cornerRadius = CornerRadius(1.5f * sx))
                drawRoundRect(Color(0xFF9AC2EB), topLeft = p(74f, 42f), size = Size(9f * sx, 26f * sy), cornerRadius = CornerRadius(1.5f * sx), style = Stroke(0.8f * sx))

                drawRoundRect(goldBrush, topLeft = p(87f, 34f), size = Size(9f * sx, 34f * sy), cornerRadius = CornerRadius(1.5f * sx))

                drawRoundRect(blueBrush, topLeft = p(100f, 26f), size = Size(9f * sx, 42f * sy), cornerRadius = CornerRadius(1.5f * sx))
                drawRoundRect(Color(0xFF9AC2EB), topLeft = p(100f, 26f), size = Size(9f * sx, 42f * sy), cornerRadius = CornerRadius(1.5f * sx), style = Stroke(0.8f * sx))

                // Trend line & arrowhead
                drawPath(
                    Path().apply {
                        moveTo(68f * sx, 44f * sy)
                        lineTo(88f * sx, 28f * sy)
                        lineTo(104f * sx, 22f * sy)
                        lineTo(120f * sx, 12f * sy)
                    },
                    brush = goldBrush,
                    style = Stroke(width = 3.5f * sx, cap = StrokeCap.Round, join = StrokeJoin.Round)
                )
                drawPath(
                    Path().apply {
                        moveTo(124f * sx, 9f * sy)
                        lineTo(113f * sx, 11f * sy)
                        lineTo(120f * sx, 20f * sy)
                        close()
                    },
                    color = Color(0xFFFFF0C1)
                )

                // Central compass / gauge dial
                drawCircle(color = Color(0xFF12365E), radius = 16f * sx, center = p(80f, 74f))
                drawCircle(brush = goldBrush, radius = 16f * sx, center = p(80f, 74f), style = Stroke(2.5f * sx))
                drawCircle(color = Color(0xFFEAF3FC), radius = 11f * sx, center = p(80f, 74f))
                drawLine(color = Color(0xFFC83E37), start = p(80f, 74f), end = p(87f, 67f), strokeWidth = 2.2f * sx, cap = StrokeCap.Round)
                drawCircle(color = Color(0xFF12365E), radius = 2.2f * sx, center = p(80f, 74f))

                // Commercial balance scale
                drawLine(goldBrush, start = p(118f, 52f), end = p(118f, 90f), strokeWidth = 3f * sx, cap = StrokeCap.Round)
                drawLine(goldBrush, start = p(102f, 60f), end = p(134f, 60f), strokeWidth = 2.8f * sx, cap = StrokeCap.Round)
                drawRoundRect(goldBrush, topLeft = p(110f, 88f), size = Size(16f * sx, 4f * sy), cornerRadius = CornerRadius(2f * sx))
                val leftPan = Path().apply {
                    moveTo(102f * sx, 60f * sy)
                    lineTo(96f * sx, 76f * sy)
                    lineTo(108f * sx, 76f * sy)
                    close()
                }
                val rightPan = Path().apply {
                    moveTo(134f * sx, 60f * sy)
                    lineTo(128f * sx, 76f * sy)
                    lineTo(140f * sx, 76f * sy)
                    close()
                }
                drawPath(leftPan, color = SplashGoldMain.copy(alpha = 0.35f))
                drawPath(leftPan, brush = goldBrush, style = Stroke(1.5f * sx))
                drawPath(rightPan, color = SplashGoldMain.copy(alpha = 0.35f))
                drawPath(rightPan, brush = goldBrush, style = Stroke(1.5f * sx))

                // Green Qat leaves
                val leafStroke = Stroke(0.6f * sx)
                val leafDark = Color(0xFF1B3F28)
                val leaves = listOf(
                    Path().apply {
                        moveTo(52f * sx, 84f * sy)
                        cubicTo(36f * sx, 66f * sy, 36f * sx, 42f * sy, 52f * sx, 24f * sy)
                        cubicTo(60f * sx, 44f * sy, 60f * sx, 66f * sy, 52f * sx, 84f * sy)
                        close()
                    },
                    Path().apply {
                        moveTo(56f * sx, 76f * sy)
                        cubicTo(66f * sx, 56f * sy, 78f * sx, 44f * sy, 92f * sx, 38f * sy)
                        cubicTo(82f * sx, 58f * sy, 70f * sx, 70f * sy, 56f * sx, 76f * sy)
                        close()
                    },
                    Path().apply {
                        moveTo(46f * sx, 86f * sy)
                        cubicTo(32f * sx, 82f * sy, 24f * sx, 72f * sy, 22f * sx, 60f * sy)
                        cubicTo(34f * sx, 66f * sy, 42f * sx, 74f * sy, 46f * sx, 86f * sy)
                        close()
                    },
                    Path().apply {
                        moveTo(64f * sx, 88f * sy)
                        cubicTo(78f * sx, 82f * sy, 92f * sx, 82f * sy, 104f * sx, 90f * sy)
                        cubicTo(88f * sx, 96f * sy, 74f * sx, 96f * sy, 64f * sx, 88f * sy)
                        close()
                    }
                )
                leaves.forEach { leaf ->
                    drawPath(leaf, brush = leafBrush)
                    drawPath(leaf, color = leafDark, style = leafStroke)
                }

                // Gold coins
                drawCircle(brush = goldBrush, radius = 6.5f * sx, center = p(116f, 27f))
                drawCircle(color = Color(0xFFFFF4D1), radius = 6.5f * sx, center = p(116f, 27f), style = Stroke(1f * sx))
                drawCircle(brush = goldBrush, radius = 6f * sx, center = p(56f, 84f))
                drawCircle(color = Color(0xFFFFF4D1), radius = 6f * sx, center = p(56f, 84f), style = Stroke(1f * sx))
            }

            // Dollar signs centered on the two gold coins
            Box(
                modifier = Modifier
                    .offset(x = w * (109.5f / 180f), y = h * (20.5f / 132f))
                    .size(width = w * (13f / 180f), height = h * (13f / 132f)),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = "$",
                    color = Color(0xFF7A5618),
                    fontSize = 8.sp,
                    fontWeight = FontWeight.Black,
                    lineHeight = 8.sp
                )
            }
            Box(
                modifier = Modifier
                    .offset(x = w * (50f / 180f), y = h * (78f / 132f))
                    .size(width = w * (12f / 180f), height = h * (12f / 132f)),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = "$",
                    color = Color(0xFF7A5618),
                    fontSize = 7.5.sp,
                    fontWeight = FontWeight.Black,
                    lineHeight = 7.5.sp
                )
            }

            // PRO badge positioned to exact SVG coords (x=106, y=94 in 180x132)
            Box(
                modifier = Modifier
                    .offset(x = w * (106f / 180f), y = h * (94f / 132f))
                    .size(width = w * (38f / 180f), height = h * (17f / 132f))
                    .clip(RoundedCornerShape(4.dp))
                    .background(Color(0xFF0B233D))
                    .border(1.4.dp, SplashGoldMain, RoundedCornerShape(4.dp)),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = "PRO",
                    color = Color(0xFFFFF0C1),
                    fontSize = 9.sp,
                    fontWeight = FontWeight.Black,
                    letterSpacing = 0.6.sp,
                    lineHeight = 10.sp
                )
            }
        }
    }
}

@Composable
private fun SplashStarDivider(modifier: Modifier = Modifier) {
    Row(
        modifier = modifier,
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Box(
            modifier = Modifier
                .weight(1f)
                .height(1.dp)
                .background(Brush.horizontalGradient(listOf(Color.Transparent, SplashGoldMain)))
        )
        Canvas(modifier = Modifier.size(12.dp)) {
            val cx = size.width / 2f
            val cy = size.height / 2f
            val outer = size.minDimension / 2f
            val inner = outer * 0.30f
            val path = Path().apply {
                for (i in 0 until 8) {
                    val r = if (i % 2 == 0) outer else inner
                    val angle = Math.toRadians((i * 45 - 90).toDouble())
                    val px = cx + (r * Math.cos(angle)).toFloat()
                    val py = cy + (r * Math.sin(angle)).toFloat()
                    if (i == 0) moveTo(px, py) else lineTo(px, py)
                }
                close()
            }
            drawPath(path, color = SplashGoldLight)
        }
        Box(
            modifier = Modifier
                .weight(1f)
                .height(1.dp)
                .background(Brush.horizontalGradient(listOf(SplashGoldMain, Color.Transparent)))
        )
    }
}

@Composable
private fun SplashChevron(
    alpha: Float,
    offsetY: androidx.compose.ui.unit.Dp,
    modifier: Modifier = Modifier
) {
    Canvas(
        modifier = modifier
            .size(16.dp)
            .offset(y = offsetY)
            .alpha(alpha)
    ) {
        val path = Path().apply {
            moveTo(size.width * 0.15f, size.height * 0.30f)
            lineTo(size.width * 0.50f, size.height * 0.72f)
            lineTo(size.width * 0.85f, size.height * 0.30f)
        }
        drawPath(
            path = path,
            color = SplashGoldLight,
            style = Stroke(width = 2.4.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round)
        )
    }
}
