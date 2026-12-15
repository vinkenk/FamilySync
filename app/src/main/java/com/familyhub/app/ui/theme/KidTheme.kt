package com.familyhub.app.ui.theme

import android.content.Context
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * A look each person picks for themselves: colours, banner gradients,
 * the emojis floating in the background and the cheers on finishing a job.
 */
enum class KidTheme(
    val key: String,
    val emoji: String,
    val label: String,
    val primary: Color,
    val secondary: Color,
    val tertiary: Color,
    val background: Color,
    /** Space is always dark; the others follow the phone's dark mode. */
    val alwaysDark: Boolean,
    gradientColors: List<Pair<Long, Long>>,
    val decorations: List<String>,
    val cheers: List<String>,
) {
    LAVENDER(
        "lavender", "💜", "Lavender", Color(0xFF7B5CE0), Color(0xFFD9559A), Color(0xFF2F9E84), Color(0xFFF8F4FF), false,
        listOf(0xFF8F6AE8 to 0xFFE07BB8, 0xFF7B5CE0 to 0xFFA88BFF, 0xFFD9659F to 0xFF9B72EC, 0xFF6C83EE to 0xFFA176EC, 0xFF8A63E0 to 0xFFC86BB5),
        listOf("💜", "✨", "🌸", "⭐", "☁️", "🎀", "🐱", "💫"),
        listOf("Dreamy!", "Purr-fect!", "Sparkle on!", "Shine bright!", "Lovely work!"),
    ),
    RAINBOW(
        "rainbow", "🌈", "Rainbow", Color(0xFF6A4BF5), Color(0xFFE8681A), Color(0xFF00A383), Color(0xFFFFF9F0), false,
        listOf(0xFF7C5CFF to 0xFFFF5FA2, 0xFFFF8A3D to 0xFFFFC93C, 0xFF00B894 to 0xFF3DA9FC, 0xFF3DA9FC to 0xFF7C5CFF, 0xFFFF5FA2 to 0xFFFF8A3D),
        listOf("🏡", "⭐", "🎈", "🦊", "📅", "🍕", "🎉", "🐼"),
        listOf("Great job!", "Awesome!", "You rock!", "Super star!", "Way to go!", "Nailed it!"),
    ),
    UNICORN(
        "unicorn", "🦄", "Unicorn", Color(0xFFB4359C), Color(0xFF7C4DFF), Color(0xFF00ACC1), Color(0xFFFFF5FB), false,
        listOf(0xFFEC407A to 0xFFAB47BC, 0xFFAB47BC to 0xFF5C6BC0, 0xFFF06292 to 0xFFBA68C8, 0xFF7E57C2 to 0xFF42A5F5, 0xFF26C6DA to 0xFFAB47BC),
        listOf("🦄", "🌈", "✨", "💖", "🌸", "⭐", "🧁", "🎀"),
        listOf("Magical!", "Sparkly job!", "Unicorn power!", "So dreamy!", "Totally magical!"),
    ),
    DINO(
        "dino", "🦖", "Dino", Color(0xFF2E7D32), Color(0xFFEF6C00), Color(0xFF6D4C41), Color(0xFFF6FBEF), false,
        listOf(0xFF43A047 to 0xFF9E9D24, 0xFF2E7D32 to 0xFF00897B, 0xFFEF6C00 to 0xFFF9A825, 0xFF6D4C41 to 0xFF43A047, 0xFF00897B to 0xFF7CB342),
        listOf("🦖", "🦕", "🌋", "🌿", "🥚", "🌴", "🦴", "🍃"),
        listOf("Roar-some!", "Dino-mite!", "Stomp stomp, done!", "T-rex-cellent!", "Jurassic job!"),
    ),
    OCEAN(
        "ocean", "🐠", "Ocean", Color(0xFF0277BD), Color(0xFFFF7043), Color(0xFF00897B), Color(0xFFF2FAFF), false,
        listOf(0xFF0288D1 to 0xFF00ACC1, 0xFF01579B to 0xFF0097A7, 0xFF00897B to 0xFF039BE5, 0xFFFF7043 to 0xFFFFA000, 0xFF00ACC1 to 0xFF00BFA5),
        listOf("🐠", "🐙", "🐳", "🐚", "🌊", "🦀", "🐬", "🫧"),
        listOf("Fin-tastic!", "Whale done!", "Splash-tastic!", "You're a star-fish!", "O-fish-ally awesome!"),
    ),
    SPACE(
        "space", "🚀", "Space", Color(0xFF7C4DFF), Color(0xFFFFB300), Color(0xFF00BCD4), Color(0xFF0F1030), true,
        listOf(0xFF4527A0 to 0xFF1A237E, 0xFF311B92 to 0xFF0D47A1, 0xFF6A1B9A to 0xFF283593, 0xFF1A237E to 0xFF00838F, 0xFF4A148C to 0xFFAD1457),
        listOf("🚀", "🪐", "⭐", "🌙", "👽", "🛸", "☄️", "🌟"),
        listOf("Out of this world!", "Blast off!", "Stellar!", "Rocket star!", "Astro-nomical!"),
    ),
    SPORTS(
        "sports", "⚽", "Sports", Color(0xFF1565C0), Color(0xFFE65100), Color(0xFF2E7D32), Color(0xFFF5F8FF), false,
        listOf(0xFF1E88E5 to 0xFF43A047, 0xFFFB8C00 to 0xFFF4511E, 0xFF43A047 to 0xFF9E9D24, 0xFF1565C0 to 0xFF8E24AA, 0xFFE53935 to 0xFFFB8C00),
        listOf("⚽", "🏀", "🏈", "⚾", "🎾", "🏆", "🥇", "🏅"),
        listOf("Goal!", "Slam dunk!", "Champion!", "Home run!", "Gold medal!"),
    ),
    CANDY(
        "candy", "🍭", "Candy", Color(0xFFD81B60), Color(0xFF00ACC1), Color(0xFF7CB342), Color(0xFFFFF8FA), false,
        listOf(0xFFEC407A to 0xFFFF7043, 0xFF00ACC1 to 0xFFEC407A, 0xFFFF7043 to 0xFFF06292, 0xFF66BB6A to 0xFF29B6F6, 0xFFAB47BC to 0xFFFF5252),
        listOf("🍭", "🍬", "🧁", "🍩", "🍦", "🍪", "🍫", "🎂"),
        listOf("Sweet!", "Sugar-rific!", "Yummy job!", "Sweet as candy!", "Cupcake champion!"),
    );

    /** Five banner gradients; screens pick them by index. */
    val gradients: List<Brush> = gradientColors.map { (a, b) -> Brush.linearGradient(listOf(Color(a), Color(b))) }

    companion object {
        /** The look for anyone who hasn't picked one yet. */
        val DEFAULT = LAVENDER

        fun from(key: String?): KidTheme = entries.firstOrNull { it.key == key } ?: DEFAULT
    }
}

/**
 * The theme on screen right now. Remembered on the phone so the app opens in
 * your theme straight away, and saved to your profile (users/{uid}.theme) so
 * it follows you to other phones.
 */
object ThemeStore {
    private val _theme = MutableStateFlow(KidTheme.DEFAULT)
    val theme: StateFlow<KidTheme> = _theme.asStateFlow()
    private var loaded = false

    fun load(context: Context) {
        if (loaded) return
        loaded = true
        _theme.value = KidTheme.from(prefs(context).getString("theme", null))
    }

    fun set(context: Context, theme: KidTheme) {
        _theme.value = theme
        prefs(context).edit().putString("theme", theme.key).apply()
    }

    private fun prefs(context: Context) = context.applicationContext.getSharedPreferences("look", Context.MODE_PRIVATE)
}
