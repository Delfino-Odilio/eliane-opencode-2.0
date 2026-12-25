package com.eliane.v2.voice

import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import android.speech.tts.TextToSpeech
import java.util.Locale

/**
 * Voz pt-BR: SpeechRecognizer (STT) + TextToSpeech nativos, sem rede propria.
 * Preservar velocidade: TTS com QUEUE_FLUSH e interrupcao imediata (stop()).
 * TODO Fase 3: ElevenLabs opcional (chave do usuario via SecureStore),
 * conversa continua e testes de latencia em aparelho real.
 */
class VoiceController(context: Context) {
    private val appContext = context.applicationContext
    private var recognizer: SpeechRecognizer? = null
    private var tts: TextToSpeech? = null
    @Volatile var ttsPronto = false; private set

    fun initTts() {
        if (tts != null) return
        tts = TextToSpeech(appContext) { status ->
            if (status == TextToSpeech.SUCCESS) {
                tts?.language = Locale("pt", "BR"); ttsPronto = true
            }
        }
    }

    fun falar(texto: String) {
        if (ttsPronto) tts?.speak(texto, TextToSpeech.QUEUE_FLUSH, null, "eliane")
    }
    fun interromperFala() { tts?.stop() }

    fun ouvir(onTexto: (String) -> Unit, onErro: (String) -> Unit) {
        if (!SpeechRecognizer.isRecognitionAvailable(appContext)) {
            onErro("Reconhecimento de fala indisponivel neste aparelho."); return
        }
        recognizer?.destroy()
        recognizer = SpeechRecognizer.createSpeechRecognizer(appContext).apply {
            setRecognitionListener(object : RecognitionListener {
                override fun onResults(results: Bundle?) {
                    val texto = results?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                        ?.firstOrNull().orEmpty()
                    if (texto.isBlank()) onErro("Nao entendi. Tente de novo.") else onTexto(texto)
                }
                override fun onError(error: Int) = onErro("Erro de microfone (codigo $error).")
                override fun onReadyForSpeech(p: Bundle?) {}
                override fun onBeginningOfSpeech() {}
                override fun onRmsChanged(v: Float) {}
                override fun onBufferReceived(b: ByteArray?) {}
                override fun onEndOfSpeech() {}
                override fun onPartialResults(p: Bundle?) {}
                override fun onEvent(t: Int, p: Bundle?) {}
            })
            startListening(Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
                putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
                putExtra(RecognizerIntent.EXTRA_LANGUAGE, "pt-BR")
            })
        }
    }

    fun liberar() { recognizer?.destroy(); tts?.shutdown(); tts = null; ttsPronto = false }
}
