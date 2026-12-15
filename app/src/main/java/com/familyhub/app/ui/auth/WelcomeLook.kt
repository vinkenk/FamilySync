package com.familyhub.app.ui.auth

import android.app.Activity
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.GenericShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.view.WindowCompat

/**
 * The calm sky-blue look of the welcome and sign-in screens. These screens stay light
 * whatever theme the phone or family picked, so they always look the same at the door.
 */
object Welcome {
    val Sky = Color(0xFFBFE3F7)
    val PaleCard = Color(0xFFE3F2FC)
    val Blue = Color(0xFF3A73CC)
    val BlueSoft = Color(0xFF6FA3E6)
    /** Body text on sky or pale cards: darker than [Blue] so it stays easy to read. */
    val BlueInk = Color(0xFF24518F)
    val Sun = Color(0xFFF2D45C)
    val Field = Color(0xFFF1F5F9)
    val Ink = Color(0xFF1E2A3A)
}

private val WelcomeColors = lightColorScheme(
    primary = Welcome.Blue,
    onPrimary = Color.White,
    primaryContainer = Welcome.PaleCard,
    onPrimaryContainer = Welcome.BlueInk,
    secondary = Welcome.Sun,
    onSecondary = Welcome.Ink,
    background = Color.White,
    onBackground = Welcome.Ink,
    surface = Color.White,
    onSurface = Welcome.Ink,
    surfaceVariant = Welcome.Field,
    onSurfaceVariant = Color(0xFF4F5D70),
    outline = Color(0xFF9AAFC7),
    error = Color(0xFFC62828),
)

/** Light sky colours with the app's own fonts and shapes. */
@Composable
fun WelcomeTheme(content: @Composable () -> Unit) {
    LightSystemBars()
    MaterialTheme(
        colorScheme = WelcomeColors,
        typography = MaterialTheme.typography,
        shapes = MaterialTheme.shapes,
        content = content,
    )
}

/** Dark status and navigation bar icons while these light screens show, even in dark mode. */
@Composable
private fun LightSystemBars() {
    val view = LocalView.current
    if (view.isInEditMode) return
    DisposableEffect(view) {
        val window = (view.context as? Activity)?.window
        if (window == null) {
            onDispose { }
        } else {
            val bars = WindowCompat.getInsetsController(window, view)
            val status = bars.isAppearanceLightStatusBars
            val nav = bars.isAppearanceLightNavigationBars
            bars.isAppearanceLightStatusBars = true
            bars.isAppearanceLightNavigationBars = true
            onDispose {
                bars.isAppearanceLightStatusBars = status
                bars.isAppearanceLightNavigationBars = nav
            }
        }
    }
}

/** "FamilySync" in two blues. */
@Composable
fun TwoToneTitle(first: String = "Family", second: String = "Sync", fontSize: Int = 34) {
    Text(
        buildAnnotatedString {
            withStyle(SpanStyle(color = Welcome.Blue)) { append(first) }
            withStyle(SpanStyle(color = Welcome.BlueSoft)) { append(second) }
        },
        style = MaterialTheme.typography.displaySmall.copy(fontSize = fontSize.sp),
    )
}

/** The app's badge: a sunny yellow shield with the house on it. */
@Composable
fun ShieldLogo(size: Dp = 76.dp) {
    Box(Modifier.size(size).clearAndSetSemantics { }, contentAlignment = Alignment.Center) {
        Canvas(Modifier.size(size)) {
            val w = this.size.width
            val h = this.size.height
            val r = w * 0.16f
            val shield = Path().apply {
                moveTo(r, 0f)
                lineTo(w - r, 0f)
                quadraticTo(w, 0f, w, r)
                lineTo(w, h * 0.58f)
                cubicTo(w, h * 0.72f, w * 0.66f, h * 0.86f, w * 0.5f, h)
                cubicTo(w * 0.34f, h * 0.86f, 0f, h * 0.72f, 0f, h * 0.58f)
                lineTo(0f, r)
                quadraticTo(0f, 0f, r, 0f)
                close()
            }
            drawPath(shield, Welcome.Sun)
            // A soft shine across the top.
            drawRoundRect(
                color = Color.White.copy(alpha = 0.35f),
                topLeft = androidx.compose.ui.geometry.Offset(w * 0.14f, h * 0.1f),
                size = androidx.compose.ui.geometry.Size(w * 0.72f, h * 0.12f),
                cornerRadius = CornerRadius(h * 0.06f),
            )
        }
        Text("🏡", fontSize = (size.value * 0.42f).sp, modifier = Modifier)
    }
}

/** A card whose top edge rolls like a gentle wave, with rounded bottom corners. */
val WavyTopShape = GenericShape { size, _ ->
    val w = size.width
    val h = size.height
    val amp = w * 0.035f
    val corner = w * 0.09f
    moveTo(0f, amp * 2.2f)
    cubicTo(w * 0.2f, -amp, w * 0.42f, amp * 3.2f, w * 0.62f, amp * 1.4f)
    cubicTo(w * 0.78f, 0f, w * 0.92f, amp * 0.4f, w, amp * 1.8f)
    lineTo(w, h - corner)
    quadraticTo(w, h, w - corner, h)
    lineTo(corner, h)
    quadraticTo(0f, h, 0f, h - corner)
    close()
}
