@file:OptIn(kotlin.js.ExperimentalWasmJsInterop::class)

package de.egril.defender.audio

import defender_of_egril.composeapp.generated.resources.Res
import kotlinx.coroutines.DelicateCoroutinesApi
import kotlinx.coroutines.GlobalScope
import kotlinx.coroutines.launch

/**
 * External JS functions for Blob and Audio API
 */
@JsFun("(url) => URL.revokeObjectURL(url)")
external fun revokeObjectURL(url: String)

@JsFun("(src) => new Audio(src)")
external fun createAudio(src: String): JsAny

@JsFun("(audio, volume) => audio.volume = volume")
external fun setAudioVolume(
    audio: JsAny,
    volume: Double,
)

// play() returns a Promise that rejects with NotAllowedError when the browser blocks autoplay;
// the rejection must be handled, otherwise it surfaces as an unhandled promise rejection.
@JsFun("(audio) => { audio.play().catch((e) => console.debug('Audio playback blocked:', e)); }")
external fun playAudio(audio: JsAny)

/**
 * Web/WASM implementation of file-based sound manager
 */

private val audioCache = mutableMapOf<String, String>()

actual fun initializeAudioSystem() {
    // No specific initialization needed for web
}

actual fun playSoundFile(
    fileName: String,
    volume: Float,
) {
    @OptIn(DelicateCoroutinesApi::class)
    GlobalScope.launch {
        try {
            // Use the resource URL directly: copying the audio bytes one by one through JS interop
            // (up to ~7 MB per file) blocked the main thread and made the UI stutter while loading.
            val dataUrl =
                audioCache.getOrPut(fileName) {
                    try {
                        Res.getUri("files/sounds/$fileName")
                    } catch (e: Exception) {
                        println("Could not load sound: $fileName - ${e.message}")
                        e.printStackTrace()
                        ""
                    }
                }

            if (dataUrl.isNotEmpty()) {
                // Create and play audio element
                val audio = createAudio(dataUrl)
                setAudioVolume(audio, volume.toDouble())
                playAudio(audio)
            }
        } catch (e: Exception) {
            println("Could not play sound: $fileName - ${e.message}")
            e.printStackTrace()
        }
    }
}

actual fun releaseAudioSystem() {
    // Revoke object URLs
    audioCache.values.forEach { url ->
        try {
            revokeObjectURL(url)
        } catch (e: Exception) {
            // Ignore
        }
    }
    audioCache.clear()
}
