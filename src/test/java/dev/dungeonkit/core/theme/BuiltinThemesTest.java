package dev.dungeonkit.core.theme;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import dev.dungeonkit.core.config.ThemeDefaults;
import dev.dungeonkit.core.hud.HudTheme;
import dev.dungeonkit.core.theme.ThemeSpec.Background;
import dev.dungeonkit.core.theme.ThemeSpec.Corner;
import dev.dungeonkit.core.theme.ThemeSpec.Motion;
import dev.dungeonkit.core.theme.ThemeSpec.PanelStyle;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;

class BuiltinThemesTest {
	@Test
	void oneSpecPerHudThemeInThePickersOrder() {
		assertEquals(List.of(HudTheme.values()).stream().map(t -> BuiltinThemes.of(t)).toList(), BuiltinThemes.ALL);
		for (HudTheme t : HudTheme.values()) {
			assertEquals(t.name().toLowerCase(), BuiltinThemes.of(t).id());
			assertEquals(Optional.of(BuiltinThemes.of(t)), BuiltinThemes.byId(t.name()));
			assertTrue(BuiltinThemes.of(t).builtIn());
		}
		assertEquals(Optional.empty(), BuiltinThemes.byId("ember"));
		assertEquals(Optional.of(BuiltinThemes.CRYPTLIGHT), BuiltinThemes.byId(BuiltinThemes.DEFAULT));
	}

	@ParameterizedTest
	@EnumSource(HudTheme.class)
	void theirDefaultsAreThemeDefaults(HudTheme t) {
		assertEquals(ThemeDefaults.overrides(t), BuiltinThemes.of(t).defaults());
	}

	@Test
	void whatTheThemesSectionSays() {
		ThemeSpec c = BuiltinThemes.CRYPTLIGHT, v = BuiltinThemes.VIGIL, k = BuiltinThemes.COMPETITIVE;
		assertEquals(PanelStyle.SLAB, c.panel());
		assertEquals(Motion.FULL, c.motion());
		assertEquals(2, c.bigNumber());
		// Vigil is Cryptlight's layout to the pixel (header, big number, rows), drawn flat with an edge and square corners.
		assertEquals(List.of(c.panel(), c.padX(), c.padY(), c.lineGap(), c.bigNumber(), c.icons()),
				List.of(v.panel(), v.padX(), v.padY(), v.lineGap(), v.bigNumber(), v.icons()));
		assertEquals(Corner.SQUARE, v.corner());
		assertEquals(List.of(true, false), List.of(v.edge(), k.edge()));
		assertEquals(Background.ALWAYS, v.background());
		assertEquals(Background.SWITCHABLE, k.background());
		assertEquals(Motion.ALERTS, v.motion());
		assertEquals(Motion.NONE, k.motion());
		assertEquals(v.colour(ColourRole.ACCENT), v.colour(ColourRole.TITLE));
		assertEquals(k.colour(ColourRole.TEXT_SECONDARY), k.colour(ColourRole.TITLE));
		assertEquals(c.colour(ColourRole.ACCENT), c.colour(ColourRole.ACCENT_TEXT));
		assertEquals(k.colour(ColourRole.TEXT_PRIMARY), k.colour(ColourRole.ACCENT_TEXT));
		Map<ColourRole, Integer> differ = new EnumMap<>(ColourRole.class);
		for (ColourRole r : ColourRole.values()) {
			if (v.colour(r) != k.colour(r)) differ.put(r, v.colour(r));
		}
		assertEquals(Map.of(ColourRole.TITLE, v.colour(ColourRole.ACCENT)), differ, "Vigil's colours are Competitive's but the title");
	}

	/** Orbit: Cryptlight's structure and motion in its own material (docs/DESIGN.md "Orbit, the space theme"). */
	@Test
	void orbitIsCryptlightsStructureInAnotherMaterial() {
		ThemeSpec c = BuiltinThemes.CRYPTLIGHT, o = BuiltinThemes.ORBIT;
		assertEquals(List.of(c.panel(), c.edge(), c.background(), c.padX(), c.padY(), c.lineGap(), c.bigNumber(),
				c.motion()), List.of(o.panel(), o.edge(), o.background(), o.padX(), o.padY(), o.lineGap(),
				o.bigNumber(), o.motion()));
		assertEquals(Corner.SQUARE, o.corner());
		assertEquals(ThemeSpec.Icons.ORBIT, o.icons(), "its own sigils: planet, rocket, satellite, comet");
		assertEquals(ThemeSpec.Rule.DOTTED, o.rule());
		for (ThemeSpec t : List.of(c, BuiltinThemes.VIGIL, BuiltinThemes.COMPETITIVE)) {
			assertEquals(ThemeSpec.Rule.SOLID, t.rule(), t.id() + ": nothing else is dotted");
		}
		assertEquals(Map.of(), o.defaults(), "no own defaults");
		assertEquals(0xFFA9BCFF, o.colour(ColourRole.ACCENT), "starlight");
		assertEquals(o.colour(ColourRole.ACCENT), o.colour(ColourRole.ACCENT_TEXT), "the accent is the brand, as in Cryptlight");
		assertEquals(o.colour(ColourRole.ACCENT), o.colour(ColourRole.CHAT_PREFIX));
		for (ColourRole r : List.of(ColourRole.GOLD, ColourRole.GOLD_DEEP, ColourRole.SUCCESS, ColourRole.WARNING,
				ColourRole.DANGER, ColourRole.INFO, ColourRole.HEALER, ColourRole.MAGE, ColourRole.BERSERK, ColourRole.ARCHER,
				ColourRole.TANK, ColourRole.TRACK, ColourRole.SCRIM)) {
			assertEquals(c.colour(r), o.colour(r), r.key() + " means the same in every theme");
		}
		for (ColourRole r : List.of(ColourRole.SURFACE, ColourRole.RAISED, ColourRole.BORDER, ColourRole.ACCENT,
				ColourRole.TEXT_PRIMARY, ColourRole.TEXT_SECONDARY, ColourRole.TEXT_MUTED)) {
			assertTrue(c.colour(r) != o.colour(r), r.key() + " is Orbit's own");
		}
		int hue = hue(o.colour(ColourRole.ACCENT));
		assertTrue(hue > 215 && hue < 240, "starlight is blue, never violet: " + hue);
	}

	/** The hue of {@code argb} in degrees. */
	private static int hue(int argb) {
		float[] hsb = java.awt.Color.RGBtoHSB(argb >> 16 & 0xFF, argb >> 8 & 0xFF, argb & 0xFF, null);
		return Math.round(hsb[0] * 360);
	}

	@Test
	void aSpecNeedsEveryColour() {
		var colours = new EnumMap<>(BuiltinThemes.CRYPTLIGHT.colours());
		colours.remove(ColourRole.SCRIM);
		var e = org.junit.jupiter.api.Assertions.assertThrows(IllegalArgumentException.class, () -> new ThemeSpec("x", "x", "",
				null, PanelStyle.SLAB, ThemeSpec.Corner.CUT, ThemeSpec.Rule.SOLID, false, Background.ALWAYS, 6, 4, 2, 2, Motion.FULL,
				ThemeSpec.Icons.SIGILS, colours, Map.of()));
		assertTrue(e.getMessage().contains("scrim"));
	}
}
