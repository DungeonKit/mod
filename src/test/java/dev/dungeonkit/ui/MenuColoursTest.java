package dev.dungeonkit.ui;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotSame;
import static org.junit.jupiter.api.Assertions.assertSame;

import dev.dungeonkit.core.theme.ThemeFile;
import dev.dungeonkit.core.theme.ThemeResolver;
import dev.dungeonkit.core.theme.ThemeSpec;
import java.util.List;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;

/** The menus follow the theme and every built-in draws them exactly as before, colour for colour. */
class MenuColoursTest {
	private static ThemeSpec pack(String id, String json) {
		var parsed = ThemeFile.parse(id, json);
		return ThemeResolver.resolve(List.of(parsed.draft())).themes().get(id).spec();
	}

	@AfterEach
	void back() {
		Look.use(Look.CRYPTLIGHT);
	}

	@ParameterizedTest
	@MethodSource("dev.dungeonkit.ui.Looks#all")
	void everyBuiltInIsTheOldConstants(Look look) {
		MenuColours m = MenuColours.of(look);
		if (look == Look.ORBIT) {
			assertEquals(new MenuColours(Theme.ORBIT_RAISED, Theme.ORBIT_BG, Theme.ORBIT_BORDER, Theme.ORBIT_MUTED, Theme.ORBIT_RULE,
					Theme.ORBIT_SHADE, Theme.SCRIM, Theme.ORBIT_ACCENT, Theme.ORBIT_ACCENT_DEEP, Theme.tint(Theme.ORBIT_ACCENT),
					Theme.hover(Theme.ORBIT_ACCENT), Theme.argb(0.22f, Theme.ORBIT_BORDER), true, true, Theme.ORBIT_PRIMARY,
					Theme.ORBIT_SECONDARY, Theme.ORBIT_MUTED), m, "Orbit's menus are its own material, text and all");
			assertEquals(Theme.ORBIT_SECONDARY, m.text(Theme.TEXT_SECONDARY), "no bone on navy");
			return;
		}
		assertEquals(new MenuColours(Theme.BG_RAISED, Theme.BG_PANEL, Theme.BORDER, Theme.BORDER_HOVER, Theme.RULE,
				Theme.SHADE, Theme.SCRIM, Theme.ACCENT, Theme.ACCENT_DEEP, Theme.tint(Theme.ACCENT), Theme.hover(Theme.ACCENT),
				Theme.GRID_LINE, false, look.square(), Theme.TEXT_PRIMARY, Theme.TEXT_SECONDARY, Theme.TEXT_MUTED), m, look.name());
		assertEquals(Theme.TEXT_MUTED, m.text(Theme.TEXT_MUTED), "on stone the menus' text is Cryptlight's bone");
		assertEquals(Theme.GOLD, m.text(Theme.GOLD), "only the text tokens change");
		assertEquals(Theme.BUTTON_FILL, m.inset(), "buttons stand on the inset");
	}

	@Test
	void aPackColoursTheMenus() {
		ThemeSpec ember = pack("ember", """
				{"extends": "vigil", "colours": {"raised": "#F22A160C", "inset": "#D61A0E06", "border": "#99A0522A",
				 "borderHover": "#FFC08060", "scrim": "#80200800", "accent": "#FF8A3D", "accentDeep": "#B0451A"}}""");
		MenuColours m = MenuColours.of(Look.of(ember, true));
		assertEquals(0xF22A160C, m.raised());
		assertEquals(0xD61A0E06, m.inset());
		assertEquals(0x99A0522A, m.border());
		assertEquals(0xFFC08060, m.borderHover());
		assertEquals(0x80200800, m.scrim());
		assertEquals(0xFFFF8A3D, m.accent());
		assertEquals(0xFFB0451A, m.accentDeep());
		assertEquals(0x33FF8A3D, m.accentTint(), "the glow is the accent at 20%");
		assertEquals(0x1CFF8A3D, m.hover(), "the hover wash is the accent at 11%");
		assertEquals(Theme.rule(0x99A0522A, 0xF22A160C), m.rule(), "the rule is worked out from the pack's border and raised");
		assertEquals(0x38A0522A, m.gridLine(), "the grid is the border at 22%");
		assertEquals(Theme.SHADE, m.shade(), "what the pack leaves is its parent's");
		assertEquals(ember.colour(dev.dungeonkit.core.theme.ColourRole.TEXT_PRIMARY), m.textPrimary(),
				"a pack with its own raised material has its own text in the menus");
	}

	@Test
	void currentFollowsTheLookAndKeepsItsObject() {
		ThemeSpec ember = pack("ember", "{\"colours\": {\"accent\": \"#FF8A3D\"}}");
		Look.use(Look.of(ember, true));
		MenuColours first = MenuColours.current();
		assertEquals(0xFFFF8A3D, first.accent());
		assertSame(first, MenuColours.current(), "nothing new each frame");
		Look.use(Look.VIGIL);
		assertNotSame(first, MenuColours.current());
		assertEquals(Theme.ACCENT, MenuColours.current().accent());
	}
}
