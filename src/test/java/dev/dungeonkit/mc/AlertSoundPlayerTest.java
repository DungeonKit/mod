package dev.dungeonkit.mc;

import static org.junit.jupiter.api.Assertions.assertEquals;

import dev.dungeonkit.core.alerts.Severity;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.SharedConstants;
import net.minecraft.client.resources.sounds.AbstractSoundInstance;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.server.Bootstrap;
import net.minecraft.sounds.SoundSource;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

/** The game's own sounds and registries, only without a sound engine to hear them. */
class AlertSoundPlayerTest {
	private record Heard(String id, float pitch, float volume, int delay) {}

	private final AlertSoundPlayer player = new AlertSoundPlayer();
	private final List<Heard> heard = new ArrayList<>();

	/** The sound events are in a registry, which the game fills when it starts. */
	@BeforeAll
	static void registries() {
		SharedConstants.tryDetectVersion();
		Bootstrap.bootStrap();
	}

	private void play(Severity severity, float volume, long nowMs) {
		player.play(severity, volume, nowMs, (s, delay) -> {
			assertEquals(SoundSource.UI, s.getSource());
			heard.add(new Heard(s.getIdentifier().toString(), field(s, "pitch"), field(s, "volume"), delay));
		});
	}

	/** The getters want the sound files. */
	private static float field(SimpleSoundInstance s, String name) {
		try {
			var f = AbstractSoundInstance.class.getDeclaredField(name);
			f.setAccessible(true);
			return f.getFloat(s);
		} catch (ReflectiveOperationException e) {
			throw new AssertionError(e);
		}
	}

	@Test
	void eachSeverityHasItsNotesAtTheChosenVolume() {
		play(Severity.INFO, 0.7f, 0);
		assertEquals(List.of(new Heard("minecraft:block.note_block.chime", 1.2f, 0.7f, 0)), heard);
		heard.clear();
		play(Severity.WARNING, 0.5f, 0);
		assertEquals(List.of(new Heard("minecraft:block.note_block.pling", 1.0f, 0.5f, 0),
				new Heard("minecraft:block.note_block.pling", 1.5f, 0.5f, 3)), heard);
		heard.clear();
		play(Severity.CRITICAL, 1f, 0);
		assertEquals(List.of(new Heard("minecraft:block.note_block.bell", 0.7f, 1f, 0)), heard);
	}

	@Test
	void oncePerSecondAndASilentOneDoesNotCount() {
		play(Severity.INFO, 0f, 1_000);
		assertEquals(0, heard.size());
		play(Severity.INFO, 1f, 1_000);
		play(Severity.INFO, 1f, 1_999);
		assertEquals(1, heard.size());
		play(Severity.INFO, 1f, 2_000);
		assertEquals(2, heard.size());
	}
}
