package dev.dungeonkit.core.alerts;

/** Where alert sounds go. The Minecraft side plays {@link SoundCue#notes} through the sound manager. */
@FunctionalInterface
public interface SoundOut {
	/** @param volume 0..1 */
	void play(Severity severity, float volume);
}
