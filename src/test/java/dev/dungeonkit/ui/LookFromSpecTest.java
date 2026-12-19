package dev.dungeonkit.ui;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotSame;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

import dev.dungeonkit.core.hud.HudTheme;
import dev.dungeonkit.core.theme.BuiltinThemes;
import dev.dungeonkit.core.theme.ThemeFile;
import dev.dungeonkit.core.theme.ThemeResolver;
import dev.dungeonkit.core.theme.ThemeSpec;
import java.util.List;
import org.junit.jupiter.api.Test;

/** A {@link Look} answers from its {@link ThemeSpec}, so a pack draws like a built-in with its own values. */
class LookFromSpecTest {
	private static ThemeSpec pack(String id, String json) {
		var parsed = ThemeFile.parse(id, json);
		return ThemeResolver.resolve(List.of(parsed.draft())).themes().get(id).spec();
	}

	@Test
	void builtInsGiveTheirConstants() {
		assertSame(Look.CRYPTLIGHT, Look.of(HudTheme.CRYPTLIGHT, false));
		assertSame(Look.VIGIL, Look.of(HudTheme.VIGIL, false));
		assertSame(Look.COMPETITIVE, Look.of(HudTheme.COMPETITIVE, true));
		assertSame(Look.COMPETITIVE_BARE, Look.of(HudTheme.COMPETITIVE, false));
		assertEquals("COMPETITIVE_BARE", Look.COMPETITIVE_BARE.name());
	}

	@Test
	void aPackDrawsItsOwnColours() {
		ThemeSpec ember = pack("ember", """
				{"extends": "vigil", "panel": {"style": "lines"}, "colours": {"accent": "#FF8A3D", "title": "#FF8A3D", "textPrimary": "#FFF4EA",
				 "textMuted": "#808080", "surface": "#D9140C08"}}""");
		Look look = Look.of(ember, true);
		assertSame(ember, look.spec());
		assertEquals("ember", look.name());
		assertTrue(look.plain());
		assertTrue(look.edge());
		assertTrue(look.alertEntry());
		assertFalse(look.motion());
		assertEquals(0xD9140C08, look.surface());
		assertEquals(0xFFFF8A3D, look.title(false));
		assertEquals(Theme.GOLD, look.title(true), "earned is gold in every theme with the edge");
		assertEquals(0xFFFFF4EA, look.text(Theme.TEXT_PRIMARY));
		assertEquals(0xFF808080, look.text(Theme.TEXT_MUTED));
		assertEquals(Theme.PLAIN_SECONDARY, look.text(Theme.TEXT_SECONDARY), "what the pack leaves is Vigil's");
		assertEquals(Theme.DANGER, look.text(Theme.DANGER));
	}

	@Test
	void aSlabPackChangesTheSlabsText() {
		Look look = Look.of(pack("warm", "{\"colours\": {\"textPrimary\": \"#FFEEDD\", \"surface\": \"#E0101010\"}}"), true);
		assertFalse(look.plain(), "no extends is Cryptlight");
		assertTrue(look.motion());
		assertEquals(0xFFFFEEDD, look.text(Theme.TEXT_PRIMARY));
		assertEquals(Theme.ACCENT, look.text(Theme.ACCENT), "Cryptlight's accent text is the accent");
		assertEquals(0xE0101010, look.surface());
	}

	@Test
	void aPackIsOneObjectWhileItIsDrawn() {
		ThemeSpec a = pack("a", "{\"extends\": \"competitive\"}");
		Look on = Look.of(a, true);
		Look off = Look.of(a, false);
		assertSame(on, Look.of(a, true), "Panel lays out again when the look is another object");
		assertSame(off, Look.of(a, false));
		assertNotSame(on, off);
		assertTrue(on.background());
		assertFalse(off.background(), "Competitive's background is the player's switch");
		ThemeSpec b = pack("b", "{\"extends\": \"competitive\"}");
		assertNotSame(on, Look.of(b, true));
		assertSame(b, Look.of(b, true).spec());
	}

	@Test
	void theBackgroundFollowsTheSwitchOnlyWhereTheThemeSaysSo() {
		ThemeSpec always = pack("always", "{\"extends\": \"vigil\"}");
		assertSame(Look.of(always, true), Look.of(always, false), "Vigil's background is always there");
		assertTrue(Look.of(always, false).background());
		ThemeSpec never = pack("never", "{\"extends\": \"competitive\", \"panel\": {\"background\": \"never\"}}");
		assertFalse(Look.of(never, true).background());
	}

	/** Old packs that chose an alert with a sigil or a line load as before; their alerts are the title alone. */
	@Test
	void anOldPacksAlertStyleStillLoads() {
		for (String style : List.of("sigil", "line", "plain")) {
			ThemeSpec old = pack("old" + style, "{\"extends\": \"vigil\", \"alert\": \"" + style + "\"}");
			assertEquals(BuiltinThemes.VIGIL.panel(), old.panel(), style);
			assertEquals(BuiltinThemes.VIGIL.colours(), old.colours(), style);
		}
	}
}
