package com.familyhub.app

import com.familyhub.app.calls.CallApp
import com.familyhub.app.calls.CallLinks
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class CallLinksTest {
    // ---------------------------------------------------------------- Family call link

    @Test fun call_links_are_kept_as_they_are() {
        assertEquals("https://m.me/j/AbCdEf123", CallLinks.cleanLink("https://m.me/j/AbCdEf123"))
        assertEquals("https://meet.google.com/abc-defg-hij", CallLinks.cleanLink("  https://meet.google.com/abc-defg-hij \n"))
    }

    @Test fun the_link_is_found_in_a_pasted_invite() {
        assertEquals("https://m.me/j/AbCd", CallLinks.cleanLink("Join my group chat on Messenger: https://m.me/j/AbCd"))
        assertEquals("https://zoom.us/j/123456", CallLinks.cleanLink("Join Zoom Meeting https://zoom.us/j/123456."))
    }

    @Test fun links_without_https_are_made_secure() {
        assertEquals("https://meet.google.com/abc-defg-hij", CallLinks.cleanLink("meet.google.com/abc-defg-hij"))
        assertEquals("https://chat.whatsapp.com/Xyz", CallLinks.cleanLink("http://chat.whatsapp.com/Xyz"))
    }

    @Test fun an_empty_link_removes_the_family_call() {
        assertEquals("", CallLinks.cleanLink("   "))
    }

    @Test fun things_that_are_not_web_links_are_refused() {
        assertNull(CallLinks.cleanLink("call grandma"))
        assertNull(CallLinks.cleanLink("javascript:alert(1)"))
        assertNull(CallLinks.cleanLink("intent://call#Intent;end"))
        assertNull(CallLinks.cleanLink("file:///sdcard/secret.txt"))
        assertNull(CallLinks.cleanLink("https://localhost/call"))
        assertNull(CallLinks.cleanLink("https://someone:password@m.me/j/x"))
        assertNull(CallLinks.cleanLink("https://m.me/j/" + "x".repeat(CallLinks.MAX_LINK_LENGTH)))
    }

    @Test fun the_app_is_recognised_from_the_link() {
        assertEquals(CallApp.MESSENGER, CallLinks.appFor("https://m.me/j/AbCd"))
        assertEquals(CallApp.MESSENGER, CallLinks.appFor("https://www.messenger.com/t/123"))
        assertEquals(CallApp.WHATSAPP, CallLinks.appFor("https://chat.whatsapp.com/Xyz"))
        assertEquals(CallApp.WHATSAPP, CallLinks.appFor("https://call.whatsapp.com/video/Xyz"))
        assertEquals(CallApp.MEET, CallLinks.appFor("https://meet.google.com/abc-defg-hij"))
        assertEquals(CallApp.ZOOM, CallLinks.appFor("https://us02web.zoom.us/j/123"))
        assertEquals(CallApp.TEAMS, CallLinks.appFor("https://teams.live.com/meet/123"))
        assertEquals(CallApp.OTHER, CallLinks.appFor("https://example.com/call"))
        // Look-alike addresses aren't mistaken for the real thing.
        assertEquals(CallApp.OTHER, CallLinks.appFor("https://notzoom.us/j/1"))
        assertEquals(CallApp.OTHER, CallLinks.appFor("https://m.me.example.com/j/1"))
    }

    // ---------------------------------------------------------------- Messenger usernames

    @Test fun messenger_usernames_are_kept() {
        assertEquals("ana.garcia", CallLinks.cleanMessengerName("ana.garcia"))
        assertEquals("ana.garcia", CallLinks.cleanMessengerName(" @ana.garcia "))
        assertEquals("100012345678", CallLinks.cleanMessengerName("100012345678"))
    }

    @Test fun usernames_are_found_in_pasted_links() {
        assertEquals("ana.garcia", CallLinks.cleanMessengerName("https://m.me/ana.garcia"))
        assertEquals("ana.garcia", CallLinks.cleanMessengerName("m.me/ana.garcia"))
        assertEquals("ana.garcia", CallLinks.cleanMessengerName("https://www.facebook.com/ana.garcia"))
        assertEquals("ana.garcia", CallLinks.cleanMessengerName("https://m.facebook.com/ana.garcia?ref=bookmarks"))
        assertEquals("100012345678", CallLinks.cleanMessengerName("https://www.facebook.com/profile.php?id=100012345678"))
        assertEquals("ana.garcia", CallLinks.cleanMessengerName("https://www.messenger.com/t/ana.garcia"))
    }

    @Test fun an_empty_username_removes_it() {
        assertEquals("", CallLinks.cleanMessengerName(""))
    }

    @Test fun things_that_are_not_usernames_are_refused() {
        assertNull(CallLinks.cleanMessengerName("ana garcia"))
        assertNull(CallLinks.cleanMessengerName("ana/../x"))
        assertNull(CallLinks.cleanMessengerName("..."))
        assertNull(CallLinks.cleanMessengerName("https://example.com/ana"))
        assertNull(CallLinks.cleanMessengerName("https://m.me/j/AbCd"))
        assertNull(CallLinks.cleanMessengerName("facebook.com"))
        assertNull(CallLinks.cleanMessengerName("x".repeat(CallLinks.MAX_USERNAME_LENGTH + 1)))
    }

    @Test fun messenger_link_opens_a_chat_with_the_person() {
        assertEquals("https://m.me/ana.garcia", CallLinks.messengerLink("ana.garcia"))
    }
}
