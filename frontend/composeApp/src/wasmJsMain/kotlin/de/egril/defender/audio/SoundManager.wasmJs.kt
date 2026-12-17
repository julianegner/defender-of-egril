package de.egril.defender.audio

/**
 * Web/WASM implementation of SoundManager factory
 */
actual fun createSoundManager(): SoundManager = FileSoundManager()
