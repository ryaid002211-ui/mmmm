package com.example.ui.screens

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.ThemedQatLogo
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

@Composable
fun SplashScreen(
    onFinished: () -> Unit
) {
    val alphaAnim = remember { Animatable(0f) }
    val scaleAnim = remember { Animatable(0.85f) }
    val progressAnim = remember { Animatable(0f) }
    var statusText by remember { mutableStateOf("جاري تهيئة النظام والحسابات...") }

    LaunchedEffect(Unit) {
        launch {
            alphaAnim.animateTo(1f, tween(600, easing = FastOutSlowInEasing))
        }
        launch {
            scaleAnim.animateTo(1f, tween(700, easing = FastOutSlowInEasing))
        }
        launch {
            progressAnim.animateTo(1f, tween(2400, easing = FastOutSlowInEasing))
        }

        delay(1300)
        statusText = "جاري تحميل بيانات الصرافين والموردين..."

        delay(1100)
        statusText = "جاهز للعمل!"

        delay(700)
        onFinished()
    }

    val primaryColor = MaterialTheme.colorScheme.primary
    val backgroundColor = MaterialTheme.colorScheme.background
    val surfaceColor = MaterialTheme.colorScheme.surface
    val onSurfaceColor = MaterialTheme.colorScheme.onBackground

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(backgroundColor)
            .testTag("splash_screen"),
        contentAlignment = Alignment.Center
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
                .padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            Spacer(modifier = Modifier.height(20.dp))

            // Center Content
            Column(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth(),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center
            ) {
                // Emblem Wrapper
                Box(
                    modifier = Modifier
                        .size(210.dp)
                        .graphicsLayer {
                            alpha = alphaAnim.value
                            scaleX = scaleAnim.value
                            scaleY = scaleAnim.value
                        },
                    contentAlignment = Alignment.Center
                ) {
                    Surface(
                        modifier = Modifier.fillMaxSize(),
                        shape = CircleShape,
                        color = surfaceColor,
                        border = BorderStroke(4.dp, primaryColor),
                        shadowElevation = 16.dp
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .background(
                                    Brush.radialGradient(
                                        listOf(surfaceColor, backgroundColor)
                                    )
                                ),
                            contentAlignment = Alignment.Center
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .padding(16.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.Center
                            ) {
                                Box(
                                    modifier = Modifier.size(100.dp, 80.dp),
                                    contentAlignment = Alignment.Center
                                ) {
                                    ThemedQatLogo(
                                        contentDescription = "شعار التطبيق",
                                        themeColor = primaryColor,
                                        modifier = Modifier.fillMaxSize()
                                    )
                                }
                                Spacer(modifier = Modifier.height(6.dp))
                                Text(
                                    text = "الإداري الشامل",
                                    fontSize = 20.sp,
                                    fontWeight = FontWeight.Black,
                                    color = onSurfaceColor,
                                    textAlign = TextAlign.Center
                                )
                                Text(
                                    text = "للقت",
                                    fontSize = 17.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = primaryColor,
                                    textAlign = TextAlign.Center
                                )
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(28.dp))

                // Main Title
                Text(
                    text = "الإداري الشامل للقات",
                    style = TextStyle(
                        fontSize = 30.sp,
                        fontWeight = FontWeight.Black,
                        brush = Brush.verticalGradient(
                            listOf(onSurfaceColor, primaryColor)
                        ),
                        textAlign = TextAlign.Center
                    ),
                    modifier = Modifier.graphicsLayer { alpha = alphaAnim.value }
                )

                Spacer(modifier = Modifier.height(8.dp))

                // Subtitle
                Text(
                    text = "نظام إدارة عصري",
                    fontSize = 18.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.graphicsLayer { alpha = alphaAnim.value }
                )

                Spacer(modifier = Modifier.height(24.dp))

                // Loader Progress Bar
                Column(
                    modifier = Modifier
                        .fillMaxWidth(0.8f)
                        .widthIn(max = 280.dp)
                        .graphicsLayer { alpha = alphaAnim.value },
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(14.dp)
                            .background(surfaceColor, RoundedCornerShape(20.dp))
                            .border(1.5.dp, primaryColor, RoundedCornerShape(20.dp))
                            .padding(2.dp),
                        contentAlignment = Alignment.CenterStart
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxHeight()
                                .fillMaxWidth(progressAnim.value.coerceIn(0f, 1f))
                                .clip(RoundedCornerShape(16.dp))
                                .background(
                                    Brush.horizontalGradient(
                                        listOf(primaryColor, primaryColor.copy(alpha = 0.7f))
                                    )
                                )
                        )
                    }
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = statusText,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Medium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center
                    )
                }
            }

            // Footer Credits
            Row(
                modifier = Modifier
                    .fillMaxWidth(0.85f)
                    .graphicsLayer { alpha = alphaAnim.value }
                    .padding(bottom = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.Center
            ) {
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .height(1.dp)
                        .background(Brush.horizontalGradient(listOf(Color.Transparent, primaryColor.copy(alpha = 0.6f))))
                )
                Text(
                    text = "من تصميم رياض اليافعي",
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(horizontal = 12.dp),
                    textAlign = TextAlign.Center
                )
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .height(1.dp)
                        .background(Brush.horizontalGradient(listOf(primaryColor.copy(alpha = 0.6f), Color.Transparent))))
            }
        }
    }
}
