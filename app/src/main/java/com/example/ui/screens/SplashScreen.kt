package com.example.ui.screens

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.designsystem.DotMatrixProgressBar
import com.example.ui.designsystem.SabrZenLogoMark
import com.example.ui.theme.SabrZenColors
import com.example.ui.theme.SabrZenTypography
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

@Composable
fun SplashScreen(
    onFinished: () -> Unit
) {
    val latestOnFinished by rememberUpdatedState(onFinished)
    val scale = remember { Animatable(0.92f) }
    val alpha = remember { Animatable(0f) }
    val progress = remember { Animatable(0f) }

    LaunchedEffect(Unit) {
        coroutineScope {
            launch { alpha.animateTo(1f, animationSpec = tween(180, easing = FastOutSlowInEasing)) }
            launch { scale.animateTo(1f, animationSpec = tween(240, easing = FastOutSlowInEasing)) }
            launch { progress.animateTo(1f, animationSpec = tween(360, easing = FastOutSlowInEasing)) }
        }
        delay(40L)
        latestOnFinished()
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(SabrZenColors.PureBlack)
            .windowInsetsPadding(WindowInsets.safeDrawing)
            .padding(32.dp)
            .testTag("splash_screen"),
        contentAlignment = Alignment.Center
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
            modifier = Modifier
                .alpha(alpha.value)
                .scale(scale.value)
        ) {
            SabrZenLogoMark(
                modifier = Modifier.size(104.dp),
                lineColor = SabrZenColors.OffWhite,
                accentColor = SabrZenColors.SignalRed,
                strokeWidthDp = 2.2f
            )
            Spacer(modifier = Modifier.height(28.dp))
            Text(
                text = "SABRZEN",
                style = SabrZenTypography.dotDisplayMedium.copy(
                    fontSize = 38.sp,
                    letterSpacing = 6.sp
                ),
                color = SabrZenColors.OffWhite
            )
            Spacer(modifier = Modifier.height(10.dp))
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(6.dp)
                        .clip(CircleShape)
                        .background(SabrZenColors.SignalRed)
                )
                Text(
                    text = "FIND PEACE. LIVE ISLAM.",
                    style = MaterialTheme.typography.labelLarge.copy(
                        fontWeight = FontWeight.Medium,
                        letterSpacing = 2.sp
                    ),
                    color = SabrZenColors.ConcreteGray
                )
            }
        }

        Column(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth(0.7f)
                .padding(bottom = 24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            DotMatrixProgressBar(progress = progress.value, segments = 16)
            Text(
                text = "MINIMALIST ISLAMIC COMPANION",
                style = SabrZenTypography.dotLabel,
                color = SabrZenColors.ConcreteGray.copy(alpha = 0.7f)
            )
        }
    }
}
