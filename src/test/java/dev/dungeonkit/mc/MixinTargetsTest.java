package dev.dungeonkit.mc;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.io.InputStream;
import java.lang.reflect.Method;
import java.lang.reflect.Modifier;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import net.minecraft.client.gui.components.BossHealthOverlay;
import net.minecraft.client.gui.font.FontManager;
import net.minecraft.client.multiplayer.ClientPacketListener;
import net.minecraft.network.protocol.game.ClientboundSetActionBarTextPacket;
import org.junit.jupiter.api.Test;

/** A mixin whose target is gone is skipped in the game, so a Minecraft update has to fail here instead. */
class MixinTargetsTest {
	@Test
	void targetsExist() throws ReflectiveOperationException {
		assertNotNull(ClientPacketListener.class.getMethod("setActionBarText", ClientboundSetActionBarTextPacket.class));
		assertEquals(Map.class, BossHealthOverlay.class.getDeclaredField("events").getType());
	}

	/**
	 * Both, because the report only notices when neither is there. The handler takes no arguments of theirs, so they have to
	 * be plain void methods.
	 */
	@Test
	void bothWaysToChangeTheFontExist() {
		for (String name : List.of("apply", "updateOptions")) {
			List<Method> found = Arrays.stream(FontManager.class.getDeclaredMethods()).filter(m -> m.getName().equals(name)).toList();
			assertEquals(1, found.size(), name);
			assertEquals(void.class, found.get(0).getReturnType(), name);
			assertFalse(Modifier.isStatic(found.get(0).getModifiers()), name);
		}
	}

	@Test
	void everyMixinIsListed() throws IOException {
		String config;
		try (InputStream in = MixinTargetsTest.class.getResourceAsStream("/dungeonkit.mixins.json")) {
			assertNotNull(in);
			config = new String(in.readAllBytes(), StandardCharsets.UTF_8);
		}
		assertTrue(config.contains('"' + MixinReport.class.getName() + '"'), "the report is the plugin");
		try (var files = Files.list(Path.of("src/main/java/dev/dungeonkit/mc/mixin"))) {
			for (Path f : files.toList()) {
				String name = f.getFileName().toString().replace(".java", "");
				assertTrue(config.contains('"' + name + '"'), name);
				assertTrue(MixinReport.mixins().contains(name), name + " is not in the report");
			}
		}
	}
}
