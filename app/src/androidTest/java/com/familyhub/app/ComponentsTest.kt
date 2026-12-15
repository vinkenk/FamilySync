package com.familyhub.app

import androidx.compose.material3.Button
import androidx.compose.material3.Text
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.familyhub.app.data.Emojis
import com.familyhub.app.data.SharedEvent
import com.familyhub.app.ui.components.Avatar
import com.familyhub.app.ui.components.CelebrationHost
import com.familyhub.app.ui.components.EmojiPicker
import com.familyhub.app.ui.components.LocalCelebrate
import com.familyhub.app.ui.components.StarPill
import com.familyhub.app.ui.shared.SharedPlanCard
import com.familyhub.app.ui.theme.FamilyHubTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/** UI tests for the playful building blocks, run on an Android emulator. */
@RunWith(AndroidJUnit4::class)
class ComponentsTest {
    @get:Rule val compose = createComposeRule()

    @Test fun star_pill_shows_the_count() {
        compose.setContent { FamilyHubTheme { StarPill(12) } }
        compose.onNodeWithText("⭐ 12").assertIsDisplayed()
    }

    @Test fun avatar_shows_the_animal_or_initials() {
        compose.setContent {
            FamilyHubTheme {
                androidx.compose.foundation.layout.Column {
                    Avatar("Sam Garcia", colorIndex = 1, emoji = "🦊")
                    Avatar("Ana Garcia", colorIndex = 2)
                }
            }
        }
        compose.onNodeWithText("🦊").assertIsDisplayed()
        compose.onNodeWithText("AG").assertIsDisplayed()
    }

    @Test fun tapping_an_emoji_picks_it() {
        var picked = ""
        compose.setContent {
            FamilyHubTheme {
                var selected by remember { mutableStateOf(Emojis.avatars.first()) }
                EmojiPicker(Emojis.avatars.take(6), selected, onSelect = { selected = it; picked = it })
            }
        }
        compose.onNodeWithText("🐼").performClick()
        compose.runOnIdle { assertEquals("🐼", picked) }
    }

    @Test fun celebrating_pops_up_a_cheer() {
        compose.setContent {
            FamilyHubTheme {
                CelebrationHost {
                    val celebrate = LocalCelebrate.current
                    Button(onClick = { celebrate("+1 ⭐ Great job!") }) { Text("Done") }
                }
            }
        }
        // The cheer bubble hides itself after a moment, so step the clock by hand.
        compose.mainClock.autoAdvance = false
        compose.onNodeWithText("Done").performClick()
        compose.mainClock.advanceTimeBy(600)
        compose.onNodeWithText("+1 ⭐ Great job!").assertExists()
    }

    @Test fun gradient_button_clicks_only_when_enabled() {
        var clicks = 0
        var enabled by mutableStateOf(true)
        compose.setContent {
            FamilyHubTheme(kidTheme = com.familyhub.app.ui.theme.KidTheme.LAVENDER) {
                com.familyhub.app.ui.components.GradientButton("Sign in", onClick = { clicks++ }, enabled = enabled)
            }
        }
        compose.onNodeWithText("Sign in").assertIsDisplayed().performClick()
        compose.runOnIdle { assertEquals(1, clicks); enabled = false }
        compose.onNodeWithText("Sign in").performClick()
        compose.runOnIdle { assertEquals(1, clicks) }
    }

    @Test fun the_plus_button_opens_quick_add() {
        var opened = false
        compose.setContent { FamilyHubTheme { com.familyhub.app.ui.home.QuickAddButton(onClick = { opened = true }) } }
        compose.onNodeWithContentDescription("Add something").assertIsDisplayed().performClick()
        compose.runOnIdle { assertTrue(opened) }
    }

    @Test fun shared_plan_card_names_the_other_families() {
        var opened = false
        val plan = SharedEvent(
            id = "s", title = "Beach staycation", emoji = "🏖️", notes = "",
            startMillis = 0, endMillis = 0, allDay = true, inviteCode = "STAY99",
            familyIds = listOf("me", "them"), familyNames = mapOf("me" to "Garcias", "them" to "Smiths"),
            createdByFamily = "me", createdByName = "Ana",
        )
        compose.setContent { FamilyHubTheme { SharedPlanCard(plan, myFamilyId = "me", onClick = { opened = true }) } }
        compose.onNodeWithText("Beach staycation").assertIsDisplayed()
        compose.onNodeWithText("🤝 With Smiths").assertIsDisplayed().performClick()
        compose.runOnIdle { assertTrue(opened) }
    }
}
