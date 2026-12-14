package com.aviamitech.yogiflight.ui

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.windowInsetsTopHeight
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.aviamitech.yogiflight.AppConfig
import com.aviamitech.yogiflight.resources.Res
import com.aviamitech.yogiflight.resources.aviamitech_logo
import kotlinx.coroutines.delay
import org.jetbrains.compose.resources.painterResource

private const val SPLASH_MS = 3_000L

/** The opening screen. It moves on by itself after a few seconds, or at once when tapped. */
@Composable
fun SplashScreen(onDone: () -> Unit) {
    val done by rememberUpdatedState(onDone)
    LaunchedEffect(Unit) {
        delay(SPLASH_MS)
        done()
    }
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(AppBackground)
            .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) { done() },
    ) {
        // A darker band behind the clock and battery icons, which are light, so they stay readable.
        Spacer(Modifier.fillMaxWidth().windowInsetsTopHeight(WindowInsets.statusBars).background(SplashBar))
        Column(
            modifier = Modifier.align(Alignment.Center).padding(horizontal = 32.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(24.dp),
        ) {
            Image(
                painter = painterResource(Res.drawable.aviamitech_logo),
                contentDescription = "Aviamitech logo",
                modifier = Modifier.size(160.dp).clip(RoundedCornerShape(24.dp)),
            )
            Text(
                "YogiFlight",
                style = MaterialTheme.typography.displaySmall,
                fontWeight = FontWeight.Bold,
                color = SplashText,
            )
            Text(
                SPLASH_CREDIT,
                style = MaterialTheme.typography.titleMedium,
                color = SplashText,
                textAlign = TextAlign.Center,
            )
        }
        Text(
            "Version ${AppConfig.VERSION}",
            modifier = Modifier.align(Alignment.BottomCenter).navigationBarsPadding().padding(bottom = 24.dp),
            style = MaterialTheme.typography.bodyMedium,
            color = SplashText.copy(alpha = 0.7f),
        )
    }
}
