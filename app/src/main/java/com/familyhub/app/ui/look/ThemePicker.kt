package com.familyhub.app.ui.look

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.familyhub.app.data.ServiceLocator
import com.familyhub.app.data.UserProfile
import com.familyhub.app.ui.components.LocalCelebrate
import com.familyhub.app.ui.components.bouncy
import com.familyhub.app.ui.theme.KidTheme
import com.familyhub.app.ui.theme.ThemeStore
import com.familyhub.app.voice.Speaker
import kotlinx.coroutines.launch

/** Big, colourful tiles: tap one and the whole app changes straight away. */
@Composable
fun ThemePickerDialog(profile: UserProfile, onDismiss: () -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val celebrate = LocalCelebrate.current
    val current by ThemeStore.theme.collectAsState()

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("🎨 Pick your look") },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    "Only changes the app for you. Everyone in the family can pick their own!",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                KidTheme.entries.chunked(2).forEach { row ->
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        row.forEach { theme ->
                            ThemeTile(theme, selected = theme == current, modifier = Modifier.weight(1f)) {
                                ThemeStore.set(context, theme)
                                scope.launch { runCatching { ServiceLocator.familyRepository.setTheme(profile.uid, theme.key) } }
                                val cheer = theme.cheers.first()
                                celebrate("${theme.emoji} $cheer")
                                Speaker.say(context, "${theme.label} theme! $cheer")
                            }
                        }
                        if (row.size == 1) Spacer(Modifier.weight(1f))
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text("Done") } },
    )
}

@Composable
private fun ThemeTile(theme: KidTheme, selected: Boolean, modifier: Modifier = Modifier, onClick: () -> Unit) {
    val interaction = remember { MutableInteractionSource() }
    val shape = RoundedCornerShape(20.dp)
    Box(
        modifier
            .height(104.dp)
            .bouncy(interaction)
            .border(if (selected) 4.dp else 0.dp, if (selected) MaterialTheme.colorScheme.onSurface else Color.Transparent, shape)
            .background(theme.gradients[0], shape)
            .clickable(interactionSource = interaction, indication = null, onClick = onClick)
            .padding(10.dp),
    ) {
        Text(
            theme.decorations.drop(1).take(3).joinToString(" "),
            fontSize = 14.sp,
            modifier = Modifier.align(Alignment.TopEnd),
        )
        Column(Modifier.align(Alignment.BottomStart)) {
            Text(theme.emoji, fontSize = 36.sp)
            Text(
                if (selected) "${theme.label} ✓" else theme.label,
                color = Color.White,
                fontWeight = FontWeight.Bold,
                style = MaterialTheme.typography.titleMedium,
            )
        }
    }
}
