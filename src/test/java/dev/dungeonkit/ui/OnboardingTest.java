package dev.dungeonkit.ui;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import dev.dungeonkit.core.config.Config;
import dev.dungeonkit.core.config.ResetCommand;
import dev.dungeonkit.ui.hud.HudEditor;
import dev.dungeonkit.ui.hud.HudScene;
import java.util.concurrent.atomic.AtomicInteger;
import org.junit.jupiter.api.Test;

class OnboardingTest {
	private static final UiPrefs NORMAL = UiPrefs.fixed(false, false);

	private static Config reload(Config c) {
		Config fresh = new Config();
		fresh.read(JsonParser.parseString(c.toJson().toString()).getAsJsonObject());
		return fresh;
	}

	@Test
	void showsOnceTheFirstTimeInSkyBlock() {
		Config config = new Config();
		Toasts toasts = new Toasts(NORMAL);
		Onboarding o = new Onboarding(config, toasts);
		assertTrue(o.update(true, 0));
		assertEquals(1, toasts.visible().size());
		assertEquals(Onboarding.TITLE, toasts.visible().get(0).title());
		assertEquals(dev.dungeonkit.ui.Sigil.MARK, toasts.visible().get(0).sigil());
		assertEquals(Onboarding.BODY, toasts.visible().get(0).body());
		assertEquals(Theme.ACCENT, toasts.visible().get(0).colour());
		assertTrue(config.firstLaunchShown());
		for (int i = 1; i < 100; i++) assertFalse(o.update(true, i * 16L), "only once per install");
		assertEquals(1, toasts.visible().size() + toasts.waitingCount());
	}

	@Test
	void notOutsideSkyBlock() {
		Config config = new Config();
		Toasts toasts = new Toasts(NORMAL);
		Onboarding o = new Onboarding(config, toasts);
		assertFalse(o.update(false, 0));
		assertTrue(toasts.visible().isEmpty());
		assertFalse(config.firstLaunchShown(), "waits for SkyBlock instead of burning the flag in the main menu");
		assertTrue(o.update(true, 1000), "shows once the player reaches SkyBlock");
	}

	@Test
	void neverAgainAfterSaveAndReload() {
		Config config = new Config();
		new Onboarding(config, new Toasts(NORMAL)).update(true, 0);
		Config restarted = reload(config);
		assertTrue(restarted.firstLaunchShown());
		Toasts toasts = new Toasts(NORMAL);
		assertFalse(new Onboarding(restarted, toasts).update(true, 0));
		assertTrue(toasts.visible().isEmpty());
	}

	@Test
	void markingSavesOnceAndResetAllKeepsTheFlag() {
		Config config = new Config();
		AtomicInteger saves = new AtomicInteger();
		config.addListener(saves::incrementAndGet);
		new Onboarding(config, new Toasts(NORMAL)).update(true, 0);
		config.markFirstLaunchShown();
		assertEquals(1, saves.get(), "one save when the flag is set, none when it already was");
		new ResetCommand(config).run("all");
		assertTrue(config.firstLaunchShown(), "resetting settings doesn't replay the welcome");
	}

	@Test
	void oldFilesAndJunkValuesReadAsNotShown() {
		Config config = new Config();
		config.read(new JsonObject());
		assertFalse(config.firstLaunchShown(), "files from before the flag existed");
		JsonObject junk = new JsonObject();
		junk.addProperty("firstLaunchShown", "yes");
		config.read(junk);
		assertFalse(config.firstLaunchShown());
		JsonObject set = new JsonObject();
		set.addProperty("firstLaunchShown", true);
		config.read(set);
		assertTrue(config.firstLaunchShown());
		config.read(new JsonObject());
		assertFalse(config.firstLaunchShown(), "read replaces, like every other value");
	}

	@Test
	void welcomeCommandReplaysEvenAfterShown() {
		Config config = new Config();
		Toasts toasts = new Toasts(NORMAL);
		Onboarding o = new Onboarding(config, toasts);
		o.update(true, 0);
		o.show(10);
		assertEquals(2, toasts.visible().size());
	}

	@Test
	void hudEditorButtonTooltipsAreStableAndExplainDisabledReset() {
		assertEquals(5, HudEditor.BUTTONS.size());
		for (int i = 0; i < HudEditor.BUTTONS.size(); i++) {
			for (HudScene scene : HudScene.values()) {
				java.util.List<String> lines = HudEditor.buttonTooltip(i, true, scene);
				assertFalse(lines.isEmpty(), HudEditor.BUTTONS.get(i));
				assertTrue(lines == HudEditor.buttonTooltip(i, true, scene), "no list per frame");
				for (String line : lines) assertTrue(line.length() * 6 <= 320 - 2 * Theme.PAD_X - 2, "fits the smallest window: " + line);
			}
		}
		assertEquals(java.util.List.of("Select an element first"), HudEditor.buttonTooltip(HudEditor.BUTTON_RESET_ELEMENT, false, HudScene.ALL));
		assertTrue(HudEditor.buttonTooltip(-1, true, HudScene.ALL).isEmpty());
		assertTrue(HudEditor.buttonTooltip(99, true, HudScene.BOSS).isEmpty());
		assertEquals("Done", HudEditor.BUTTONS.get(HudEditor.BUTTON_DONE));
	}
}
