package de.egril.defender.audio

/**
 * iOS implementation of SoundManager factory
 */
actual fun createSoundManager(): SoundManager = FileSoundManager()
