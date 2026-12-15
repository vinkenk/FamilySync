package com.familyhub.app.ui.components

import androidx.compose.foundation.layout.height
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.semantics.Role
import com.familyhub.app.ui.theme.LocalKidTheme
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.familyhub.app.ui.theme.Bubblegum
import com.familyhub.app.ui.theme.Grape
import com.familyhub.app.ui.theme.Lemon
import com.familyhub.app.ui.theme.Sea
import com.familyhub.app.ui.theme.Sky
import com.familyhub.app.ui.theme.StarGold
import com.familyhub.app.ui.theme.Sunny
import kotlinx.coroutines.delay
import kotlin.math.PI
import kotlin.math.sin
import kotlin.random.Random

// ---------------------------------------------------------------- Celebrations

/** Call `LocalCelebrate.current("+1 ⭐")` anywhere to throw confetti with a message. */
val LocalCelebrate = staticCompositionLocalOf<(String) -> Unit> { {} }

/** Wrap the app in this once; it draws confetti and the pop-up message on top of [content]. */
@Composable
fun CelebrationHost(content: @Composable () -> Unit) {
    var burst by remember { mutableIntStateOf(0) }
    var message by remember { mutableStateOf("") }
    val haptics = LocalHapticFeedback.current
    val celebrate: (String) -> Unit = remember {
        { text ->
            message = text
            burst++
            haptics.performHapticFeedback(HapticFeedbackType.LongPress)
        }
    }
    CompositionLocalProvider(LocalCelebrate provides celebrate) {
        Box(Modifier.fillMaxSize()) {
            content()
            if (burst > 0) {
                Confetti(key = burst, modifier = Modifier.fillMaxSize())
                CheerBubble(key = burst, text = message, modifier = Modifier.align(Alignment.Center))
            }
        }
    }
}

private val ConfettiColors = listOf(Sunny, Grape, Sea, Sky, Bubblegum, Lemon, StarGold)

private class Piece(val x: Float, val speed: Float, val drift: Float, val size: Float, val spin: Float, val color: Color, val round: Boolean)

/** A burst of falling, spinning confetti; restarts whenever [key] changes. */
@Composable
fun Confetti(key: Any, modifier: Modifier = Modifier, pieces: Int = 90) {
    val progress = remember(key) { Animatable(0f) }
    val confetti = remember(key) {
        List(pieces) {
            Piece(
                x = Random.nextFloat(),
                speed = 0.6f + Random.nextFloat() * 0.8f,
                drift = (Random.nextFloat() - 0.5f) * 0.3f,
                size = 6f + Random.nextFloat() * 10f,
                spin = (Random.nextFloat() - 0.5f) * 1440f,
                color = ConfettiColors.random(),
                round = Random.nextBoolean(),
            )
        }
    }
    LaunchedEffect(key) { progress.animateTo(1f, tween(durationMillis = 2200, easing = LinearEasing)) }
    if (progress.value >= 1f) return
    Canvas(modifier) {
        val t = progress.value
        confetti.forEach { p ->
            val y = -40f + (size.height + 80f) * t * p.speed
            val x = size.width * (p.x + p.drift * t) + sin(t * 6f * PI.toFloat() + p.x * 10f) * 20f
            val alpha = if (t > 0.8f) (1f - t) / 0.2f else 1f
            rotate(p.spin * t, pivot = Offset(x, y)) {
                if (p.round) {
                    drawCircle(p.color.copy(alpha = alpha), radius = p.size / 2, center = Offset(x, y))
                } else {
                    drawRect(p.color.copy(alpha = alpha), topLeft = Offset(x, y), size = Size(p.size, p.size * 0.5f))
                }
            }
        }
    }
}

/** A big bouncy message ("+1 ⭐ Great job!") that pops in and fades away. */
@Composable
private fun CheerBubble(key: Any, text: String, modifier: Modifier = Modifier) {
    var visible by remember(key) { mutableStateOf(true) }
    LaunchedEffect(key) {
        delay(1400)
        visible = false
    }
    AnimatedVisibility(
        visible = visible && text.isNotEmpty(),
        enter = scaleIn(spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessLow)) + fadeIn(),
        exit = scaleOut() + fadeOut(),
        modifier = modifier,
    ) {
        Surface(
            shape = RoundedCornerShape(32.dp),
            color = MaterialTheme.colorScheme.surface,
            shadowElevation = 12.dp,
            modifier = Modifier.border(4.dp, Brush.linearGradient(listOf(Sunny, Bubblegum, Grape)), RoundedCornerShape(32.dp)),
        ) {
            Text(
                text,
                style = MaterialTheme.typography.headlineMedium,
                textAlign = TextAlign.Center,
                modifier = Modifier.padding(horizontal = 28.dp, vertical = 18.dp),
            )
        }
    }
}

/** Friendly cheers to pair with "+N ⭐". */
fun cheer(): String = com.familyhub.app.ui.theme.ThemeStore.theme.value.cheers.random()

// ---------------------------------------------------------------- Motion helpers

/** Squishes a little while pressed, then springs back. */
@Composable
fun Modifier.bouncy(interactionSource: MutableInteractionSource): Modifier {
    val pressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed) 0.92f else 1f,
        animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy),
        label = "bouncy",
    )
    return this.scale(scale)
}

/** An emoji that gently wiggles forever. */
@Composable
fun WigglyEmoji(emoji: String, fontSize: Int = 40, modifier: Modifier = Modifier) {
    val transition = rememberInfiniteTransition(label = "wiggle")
    val angle by transition.animateFloat(
        initialValue = -10f,
        targetValue = 10f,
        animationSpec = infiniteRepeatable(tween(700), RepeatMode.Reverse),
        label = "angle",
    )
    Text(emoji, fontSize = fontSize.sp, modifier = modifier.rotate(angle))
}

/** An emoji that bobs up and down. */
@Composable
fun BobbingEmoji(emoji: String, fontSize: Int = 32, delayMillis: Int = 0, modifier: Modifier = Modifier) {
    val transition = rememberInfiniteTransition(label = "bob")
    val offset by transition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(1600, delayMillis = delayMillis), RepeatMode.Reverse),
        label = "offset",
    )
    Text(emoji, fontSize = fontSize.sp, modifier = modifier.padding(top = (offset * 12).dp))
}

// ---------------------------------------------------------------- Building blocks

/** A rounded gradient banner with a big wiggling emoji. */
@Composable
fun GradientBanner(
    brush: Brush,
    emoji: String,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit,
) {
    Box(
        modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(28.dp))
            .background(brush)
            .padding(20.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.weight(1f)) { content() }
            WigglyEmoji(emoji, fontSize = 52)
        }
    }
}

/** A big pill-shaped button filled with the theme's main gradient, like a "Sign in" button. */
@Composable
fun GradientButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    busy: Boolean = false,
) {
    val press = remember { MutableInteractionSource() }
    Box(
        modifier
            .bouncy(press)
            .fillMaxWidth()
            .height(56.dp)
            .alpha(if (enabled) 1f else 0.6f)
            .shadow(if (enabled) 8.dp else 0.dp, CircleShape, ambientColor = MaterialTheme.colorScheme.primary, spotColor = MaterialTheme.colorScheme.primary)
            .clip(CircleShape)
            .background(LocalKidTheme.current.gradients[0])
            .clickable(enabled = enabled && !busy, interactionSource = press, indication = null, role = Role.Button, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        if (busy) {
            CircularProgressIndicator(Modifier.size(22.dp), color = Color.White, strokeWidth = 2.dp)
        } else {
            Text(text, color = Color.White, fontSize = 18.sp, fontWeight = FontWeight.SemiBold, style = MaterialTheme.typography.titleMedium)
        }
    }
}

/** A pill showing a star count, e.g. "⭐ 12". */
@Composable
fun StarPill(stars: Int, modifier: Modifier = Modifier, big: Boolean = false) {
    Surface(shape = CircleShape, color = Color.White.copy(alpha = 0.9f), modifier = modifier) {
        Text(
            "⭐ $stars",
            color = Color(0xFF7A4B00),
            fontWeight = FontWeight.Bold,
            fontSize = if (big) 22.sp else 15.sp,
            modifier = Modifier.padding(horizontal = if (big) 16.dp else 10.dp, vertical = if (big) 6.dp else 3.dp),
        )
    }
}

/** A grid of tappable emojis; the selected one gets a coloured ring. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun EmojiPicker(options: List<String>, selected: String, onSelect: (String) -> Unit, size: Dp = 48.dp) {
    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        options.forEach { emoji ->
            val isSelected = emoji == selected
            val scale by animateFloatAsState(if (isSelected) 1.15f else 1f, spring(Spring.DampingRatioMediumBouncy), label = "pick")
            Box(
                Modifier
                    .size(size)
                    .scale(scale)
                    .clip(CircleShape)
                    .background(if (isSelected) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceVariant)
                    .then(if (isSelected) Modifier.border(3.dp, MaterialTheme.colorScheme.primary, CircleShape) else Modifier)
                    .clickable { onSelect(emoji) },
                contentAlignment = Alignment.Center,
            ) {
                Text(emoji, fontSize = (size.value * 0.5f).sp)
            }
        }
    }
}

/** Floating emojis behind a screen (sign-in, setup). */
@Composable
fun BoxScope.FloatingEmojiBackground(emojis: List<String> = com.familyhub.app.ui.theme.LocalKidTheme.current.decorations) {
    val spots = remember {
        listOf(0.05f to 0.08f, 0.8f to 0.05f, 0.88f to 0.35f, 0.02f to 0.45f, 0.75f to 0.7f, 0.1f to 0.82f, 0.5f to 0.92f, 0.45f to 0.02f)
    }
    Box(Modifier.matchParentSize()) {
        emojis.zip(spots).forEachIndexed { i, (emoji, spot) ->
            Box(
                Modifier
                    .fillMaxWidth(spot.first.coerceAtLeast(0.01f))
                    .fillMaxSize(),
            ) {
                BobbingEmoji(
                    emoji,
                    fontSize = 30,
                    delayMillis = i * 200,
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(top = (spot.second * 700).dp)
                        .scale(0.9f),
                )
            }
        }
    }
}

/** A labelled column, used for emoji pickers in dialogs. */
@Composable
fun Labeled(label: String, content: @Composable () -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text(label, style = MaterialTheme.typography.labelLarge)
        content()
    }
}
