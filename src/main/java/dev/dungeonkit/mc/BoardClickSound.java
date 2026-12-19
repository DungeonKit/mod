package dev.dungeonkit.mc;

import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.sounds.SoundEvents;

/**
 * The terminal board's soft tick for a click it sent (docs/DESIGN.md "Sound"): a high note-block hat on the UI channel,
 * so the player's Master and Interface sliders scale it. Not an alert: one per sent click, and a tile can't be clicked
 * again before the server answers, so it never rattles. Client thread only.
 */
final class BoardClickSound {
	static final float PITCH = 1.8f;
	static final float VOLUME = 0.35f;

	private BoardClickSound() {}

	static void play() {
		Minecraft.getInstance().getSoundManager()
				.play(SimpleSoundInstance.forUI(SoundEvents.NOTE_BLOCK_HAT.value(), PITCH, VOLUME));
	}
}
