package de.egril.defender.audio

/**
 * Desktop (JVM) implementation of SoundManager factory
 */
actual fun createSoundManager(): SoundManager = FileSoundManager()
