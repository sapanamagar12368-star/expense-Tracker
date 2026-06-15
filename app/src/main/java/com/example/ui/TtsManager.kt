package com.example.ui

import android.content.Context
import android.speech.tts.TextToSpeech
import android.util.Log
import java.util.Locale

class TtsManager(context: Context) : TextToSpeech.OnInitListener {
    private var tts: TextToSpeech? = null
    private var isInitialized = false
    private val pendingSpeechQueue = mutableListOf<String>()

    init {
        try {
            tts = TextToSpeech(context.applicationContext, this)
        } catch (e: Exception) {
            Log.e("TtsManager", "Failed to construct TextToSpeech engine", e)
        }
    }

    override fun onInit(status: Int) {
        if (status == TextToSpeech.SUCCESS) {
            val result = tts?.setLanguage(Locale.getAvailableLocales().firstOrNull { 
                it.language == "en" && (it.country == "IN" || it.country == "US")
            } ?: Locale.US)
            
            if (result == TextToSpeech.LANG_MISSING_DATA || result == TextToSpeech.LANG_NOT_SUPPORTED) {
                Log.e("TtsManager", "Language is not supported or missing data. Fallback to default Locale.")
                tts?.setLanguage(Locale.getDefault())
            }
            
            isInitialized = true
            Log.d("TtsManager", "TTS initialization success.")
            
            // Speak any pending statements
            for (text in pendingSpeechQueue) {
                speak(text)
            }
            pendingSpeechQueue.clear()
        } else {
            Log.e("TtsManager", "TTS initialization failed.")
        }
    }

    /**
     * Reads out loud the specified text
     */
    fun speak(text: String) {
        if (!isInitialized) {
            pendingSpeechQueue.add(text)
            return
        }
        try {
            // Stop current speech and play new
            tts?.speak(text, TextToSpeech.QUEUE_FLUSH, null, "FinlyUtteranceID")
        } catch (e: Exception) {
            Log.e("TtsManager", "Error executing speak", e)
        }
    }

    /**
     * Stops the speech engine immediately
     */
    fun stop() {
        try {
            tts?.stop()
        } catch (e: Exception) {
            Log.e("TtsManager", "Error stopping TTS", e)
        }
    }

    /**
     * Release engine resources
     */
    fun shutdown() {
        try {
            tts?.stop()
            tts?.shutdown()
        } catch (e: Exception) {
            Log.e("TtsManager", "Error shutting down TTS", e)
        }
    }
}
