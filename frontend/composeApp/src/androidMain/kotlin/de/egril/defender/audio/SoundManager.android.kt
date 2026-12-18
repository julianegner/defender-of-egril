package de.egril.defender.audio

/**
 * Android implementation of SoundManager factory
 */
actual fun createSoundManager(): SoundManager = FileSoundManager()
