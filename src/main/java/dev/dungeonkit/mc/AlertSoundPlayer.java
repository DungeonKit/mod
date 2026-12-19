package dev.dungeonkit.mc;

import dev.dungeonkit.core.alerts.Severity;
import dev.dungeonkit.core.alerts.SoundCue;
import dev.dungeonkit.core.alerts.SoundGate;
import dev.dungeonkit.core.alerts.SoundOut;
import java.util.function.ObjIntConsumer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.client.sounds.SoundManager;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.Util;

/**
 * Plays alert sounds as UI sounds (not positional, on the UI channel, so the player's Master and Interface sliders scale them),
 * at most once a second per severity ({@link SoundGate}). Client thread only.
 */
public final class AlertSoundPlayer implements SoundOut {
	private final SoundGate gate = new SoundGate();

	@Override
	public void play(Severity severity, float volume) {
		SoundManager sounds = Minecraft.getInstance().getSoundManager();
		play(severity, volume, Util.getMillis(), (sound, delay) -> {
			if (delay > 0) sounds.playDelayed(sound, delay);
			else sounds.play(sound);
		});
	}

	/** @param to gets each sound with its delay in ticks */
	void play(Severity severity, float volume, long nowMs, ObjIntConsumer<SimpleSoundInstance> to) {
		if (volume <= 0f || !gate.allow(severity, nowMs)) return;
		for (SoundCue.Note n : SoundCue.notes(severity)) {
			to.accept(SimpleSoundInstance.forUI(event(n.instrument()), n.pitch(), volume), n.delayTicks());
		}
	}

	private static SoundEvent event(SoundCue.Instrument instrument) {
		return switch (instrument) {
			case CHIME -> SoundEvents.NOTE_BLOCK_CHIME.value();
			case PLING -> SoundEvents.NOTE_BLOCK_PLING.value();
			case BELL -> SoundEvents.NOTE_BLOCK_BELL.value();
		};
	}
}
