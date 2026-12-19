package dev.dungeonkit.feature;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import dev.dungeonkit.core.config.Config;
import dev.dungeonkit.core.config.FeatureSpec;
import dev.dungeonkit.core.config.OptionSpec;
import dev.dungeonkit.ui.HudEditorTest;
import dev.dungeonkit.ui.UiPrefs;
import dev.dungeonkit.ui.config.Card;
import dev.dungeonkit.ui.config.ConfigLayout;
import dev.dungeonkit.ui.config.ConfigScreenModel;
import dev.dungeonkit.ui.config.OptionRow;
import java.util.Map;
import org.junit.jupiter.api.Test;

/** Every real setting on the settings screen, in the widths of the vanilla font: nothing is cut off. */
class SettingsFitTest {
	/** GUI scale 4 on 1080p, and the window the game starts with (854x480 at scale 2). */
	private static final int[][] SCREENS = {{480, 270}, {427, 240}};

	private static ConfigScreenModel open(int[] screen) {
		Config config = new Config();
		for (FeatureSpec s : SettingsWordingTest.SPECS) config.register(s);
		ConfigScreenModel m = new ConfigScreenModel(config, Map.of(), HudEditorTest::vanillaWidth, UiPrefs.fixed(true, false));
		m.layout(screen[0], screen[1]);
		for (Card c : m.cards()) if (!c.expanded()) m.toggleExpanded(c.id());
		m.layout(screen[0], screen[1]);
		return m;
	}

	@Test
	void noNameIsCutOffAndNoDescriptionTakesMoreThanTwoLinesAtGuiScaleFour() {
		for (int[] s : SCREENS) {
			ConfigScreenModel m = open(s);
			assertEquals(SettingsWordingTest.SPECS.size() + 1, m.cards().size());
			for (Card c : m.cards()) {
				String where = s[0] + ": " + c.title();
				assertEquals(c.title(), c.shownTitle(), where);
				assertTrue(c.descLines().size() <= (s[0] >= 480 ? 2 : 3), where + " " + c.descLines());
				for (OptionRow r : c.rows()) assertEquals(r.spec().name(), r.label(), where);
			}
		}
	}

	@Test
	void everyValueFitsItsControl() {
		for (Card c : open(SCREENS[0]).cards()) {
			for (OptionRow r : c.rows()) {
				String where = c.title() + ", " + r.label();
				switch (r.spec()) {
					case OptionSpec.IntOption i -> {
						assertFits(i.min() + i.unit(), ConfigLayout.VALUE_WIDTH, where);
						assertFits(i.max() + i.unit(), ConfigLayout.VALUE_WIDTH, where);
					}
					case OptionSpec.EnumOption<?> e -> {
						for (Object v : e.type().getEnumConstants()) {
							c.options().set(e.key(), v);
							assertFits(r.valueText(), ConfigLayout.CONTROL_WIDTH - 4, where);
						}
					}
					default -> { }
				}
			}
		}
	}

	private static void assertFits(String text, int room, String where) {
		assertTrue(HudEditorTest.vanillaWidth(text) <= room, where + ": " + text);
	}
}
