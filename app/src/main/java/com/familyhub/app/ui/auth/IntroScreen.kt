package com.familyhub.app.ui.auth

import android.content.Context
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.familyhub.app.ui.components.BobbingEmoji
import com.familyhub.app.ui.components.WigglyEmoji

/** Remembers on this phone that the welcome screen was seen, so it shows only once. */
object IntroStore {
    private fun prefs(context: Context) =
        context.applicationContext.getSharedPreferences("welcome", Context.MODE_PRIVATE)

    fun seen(context: Context): Boolean = prefs(context).getBoolean("introSeen", false)

    fun markSeen(context: Context) = prefs(context).edit().putBoolean("introSeen", true).apply()
}

/** A one-time welcome before sign-in: the family on the sky, and one line on what the app does. */
@Composable
fun IntroScreen(onDone: () -> Unit) = WelcomeTheme {
    Column(
        Modifier
            .fillMaxSize()
            .background(Welcome.Sky)
            .safeDrawingPadding()
            .padding(20.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Box(
            Modifier
                .fillMaxWidth()
                .weight(1f)
                .clearAndSetSemantics { },
            contentAlignment = Alignment.Center,
        ) {
            // Soft rings behind the family, like ripples on the sky.
            Canvas(Modifier.size(320.dp)) {
                val ring = Color.White.copy(alpha = 0.45f)
                listOf(0.32f, 0.42f, 0.5f).forEach { r ->
                    drawCircle(ring, radius = size.minDimension * r, style = Stroke(width = 2.dp.toPx()))
                }
                drawCircle(Color.White.copy(alpha = 0.3f), radius = size.minDimension * 0.28f)
            }
            BobbingEmoji("📅", fontSize = 34, modifier = Modifier.align(Alignment.TopStart).offset(x = 36.dp, y = 48.dp))
            BobbingEmoji("🛒", fontSize = 30, delayMillis = 500, modifier = Modifier.align(Alignment.TopEnd).offset(x = (-40).dp, y = 80.dp))
            BobbingEmoji("💬", fontSize = 30, delayMillis = 900, modifier = Modifier.align(Alignment.BottomStart).offset(x = 52.dp, y = (-40).dp))
            BobbingEmoji("⭐", fontSize = 28, delayMillis = 300, modifier = Modifier.align(Alignment.BottomEnd).offset(x = (-48).dp, y = (-64).dp))
            WigglyEmoji("👨‍👩‍👧‍👦", fontSize = 120)
        }

        Surface(
            color = Welcome.PaleCard,
            shape = WavyTopShape,
            modifier = Modifier.fillMaxWidth(),
        ) {
            Column(
                Modifier.padding(start = 28.dp, end = 28.dp, top = 44.dp, bottom = 28.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Text(
                    "Your family, in sync",
                    style = MaterialTheme.typography.headlineMedium,
                    fontWeight = FontWeight.Bold,
                    color = Welcome.Blue,
                    textAlign = TextAlign.Center,
                )
                Text(
                    "One calendar, shared lists and a family chat, so everyone knows what's happening today.",
                    style = MaterialTheme.typography.bodyLarge,
                    color = Welcome.BlueInk,
                    textAlign = TextAlign.Center,
                )
                Spacer(Modifier.height(8.dp))
                FilledIconButton(
                    onClick = onDone,
                    shape = CircleShape,
                    colors = IconButtonDefaults.filledIconButtonColors(containerColor = Color.White, contentColor = Welcome.Blue),
                    modifier = Modifier.size(68.dp),
                ) {
                    Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = "Next", modifier = Modifier.size(34.dp))
                }
            }
        }
    }
}
