package com.familyhub.app

import com.familyhub.app.ui.theme.KidTheme
import com.familyhub.app.voice.VoiceCommand
import com.familyhub.app.voice.VoiceParser
import com.familyhub.app.voice.VoiceReplies
import java.time.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class VoiceRepliesTest {
    private val today = LocalDate.of(2026, 12, 6)
    private fun reply(said: String) = VoiceReplies.heard(VoiceParser.parse(said, today), today)

    @Test fun repeats_the_test_and_its_day() {
        assertEquals(
            "Okay! Math test, on Thursday, March 11. Tap save and I'll log it.",
            reply("I have math test on March 11 log it"),
        )
    }

    @Test fun says_tomorrow_and_the_time() {
        assertEquals("Okay! Soccer practice, tomorrow at 9 AM. Tap save and I'll log it.", reply("Soccer practice tomorrow at 9"))
        assertEquals("Okay! Piano lesson, on Tuesday, December 15 at 4:30 PM. Tap save and I'll log it.", reply("Piano lesson on the 15th at 4:30"))
    }

    @Test fun trips_say_from_and_to() {
        assertEquals(
            "Okay! US trip, from Friday, December 25 to Saturday, January 2. Tap save and I'll log it.",
            reply("US trip December 25 to January 2"),
        )
    }

    @Test fun shopping_and_not_understood() {
        assertEquals("Okay! Add milk and eggs to the shopping list?", reply("We need milk and eggs"))
        assertEquals("Hmm, I didn't catch that. Try again!", VoiceReplies.heard(VoiceCommand.NotUnderstood("log it"), today))
    }

    @Test fun logging_it() {
        assertEquals("Okay, I'm logging it! Roar-some!", VoiceReplies.logged("Roar-some!"))
        assertEquals("Done! I added 2 things to the shopping list.", VoiceReplies.addedToShopping(2))
    }

    @Test fun themes_by_key() {
        assertEquals(KidTheme.DINO, KidTheme.from("dino"))
        assertEquals(KidTheme.LAVENDER, KidTheme.from(""))
        assertEquals(KidTheme.LAVENDER, KidTheme.from("not-a-theme"))
        assertEquals(KidTheme.RAINBOW, KidTheme.from("rainbow"))
        KidTheme.entries.forEach { assertEquals(5, it.gradients.size) }
    }
}
