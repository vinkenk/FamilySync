package com.familyhub.app.voice

import android.content.Context
import android.speech.tts.TextToSpeech
import java.util.Locale

/**
 * The app talking back ("Okay, I'm logging it!"), using the phone's own
 * text-to-speech: free and works offline. Can be turned off under Family.
 */
object Speaker : TextToSpeech.OnInitListener {
    private var tts: TextToSpeech? = null
    private var ready = false
    private val waiting = mutableListOf<String>()

    private fun prefs(context: Context) = context.applicationContext.getSharedPreferences("voice", Context.MODE_PRIVATE)
    fun isOn(context: Context) = prefs(context).getBoolean("talkBack", true)
    fun setOn(context: Context, on: Boolean) {
        prefs(context).edit().putBoolean("talkBack", on).apply()
        if (!on) tts?.stop()
    }

    fun say(context: Context, text: String) {
        if (!isOn(context) || text.isBlank()) return
        if (tts == null) tts = TextToSpeech(context.applicationContext, this)
        if (ready) speakNow(text) else waiting += text
    }

    override fun onInit(status: Int) {
        val engine = tts ?: return
        if (status != TextToSpeech.SUCCESS) {
            waiting.clear()
            return
        }
        // Replies are in English, like the sentences the app understands.
        if (engine.isLanguageAvailable(Locale.US) >= TextToSpeech.LANG_AVAILABLE) engine.language = Locale.US
        engine.setPitch(1.1f)
        ready = true
        waiting.forEach(::speakNow)
        waiting.clear()
    }

    private fun speakNow(text: String) {
        tts?.speak(text, TextToSpeech.QUEUE_FLUSH, null, "familysync-reply")
    }
}
