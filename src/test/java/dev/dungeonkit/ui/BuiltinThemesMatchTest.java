package dev.dungeonkit.ui;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

import dev.dungeonkit.core.hud.HudTheme;
import dev.dungeonkit.core.theme.BuiltinThemes;
import dev.dungeonkit.core.theme.ColourRole;
import dev.dungeonkit.core.theme.ThemeSpec;
import dev.dungeonkit.core.theme.ThemeSpec.Motion;
import dev.dungeonkit.core.theme.ThemeSpec.PanelStyle;
import java.util.Map;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;

/**
 * The built-in theme specs ({@code core.theme}) are what {@link Look} draws from; this checks they are still
 * {@link Theme}'s colours and the looks of the themes before (the plain whites in a lines theme), colour for colour.
 */
class BuiltinThemesMatchTest {
	@ParameterizedTest
	@EnumSource(HudTheme.class)
	void everyColourIsWhatTheUiDraws(HudTheme theme) {
		Look look = Look.of(theme, true);
		ThemeSpec spec = BuiltinThemes.of(theme);
		Map<ColourRole, Integer> ui = new java.util.EnumMap<>(ColourRole.class);
		if (theme == HudTheme.ORBIT) {
			orbit(look, spec);
			return;
		}
		boolean plain = theme != HudTheme.CRYPTLIGHT;
		ui.put(ColourRole.SURFACE, plain ? Theme.PLAIN_BG : Theme.BG_PANEL);
		ui.put(ColourRole.RAISED, Theme.BG_RAISED);
		ui.put(ColourRole.INSET, Theme.BG_PANEL);
		ui.put(ColourRole.BORDER, Theme.BORDER);
		ui.put(ColourRole.BORDER_HOVER, Theme.BORDER_HOVER);
		ui.put(ColourRole.EDGE_LIT, 0); // drawn nowhere; kept so old packs parse
		ui.put(ColourRole.SHADE, Theme.SHADE);
		ui.put(ColourRole.ACCENT, Theme.ACCENT);
		ui.put(ColourRole.ACCENT_DEEP, Theme.ACCENT_DEEP);
		ui.put(ColourRole.ACCENT_TEXT, plain ? Theme.PLAIN_PRIMARY : Theme.ACCENT);
		ui.put(ColourRole.GOLD, Theme.GOLD);
		ui.put(ColourRole.GOLD_DEEP, Theme.GOLD_DEEP);
		ui.put(ColourRole.TEXT_PRIMARY, plain ? Theme.PLAIN_PRIMARY : Theme.TEXT_PRIMARY);
		ui.put(ColourRole.TEXT_SECONDARY, plain ? Theme.PLAIN_SECONDARY : Theme.TEXT_SECONDARY);
		ui.put(ColourRole.TEXT_MUTED, plain ? Theme.PLAIN_MUTED : Theme.TEXT_MUTED);
		ui.put(ColourRole.TITLE, switch (theme) {
			case CRYPTLIGHT, ORBIT -> Theme.TEXT_PRIMARY;
			case VIGIL -> Theme.ACCENT;
			case COMPETITIVE -> Theme.PLAIN_SECONDARY;
		});
		ui.put(ColourRole.SUCCESS, Theme.SUCCESS);
		ui.put(ColourRole.WARNING, Theme.WARNING);
		ui.put(ColourRole.DANGER, Theme.DANGER);
		ui.put(ColourRole.INFO, Theme.INFO);
		ui.put(ColourRole.SUCCESS_COLOURBLIND, Theme.SUCCESS_CB);
		ui.put(ColourRole.DANGER_COLOURBLIND, Theme.DANGER_CB);
		ui.put(ColourRole.HEALER, Theme.CLASS_HEALER);
		ui.put(ColourRole.MAGE, Theme.CLASS_MAGE);
		ui.put(ColourRole.BERSERK, Theme.CLASS_BERSERK);
		ui.put(ColourRole.ARCHER, Theme.CLASS_ARCHER);
		ui.put(ColourRole.TANK, Theme.CLASS_TANK);
		ui.put(ColourRole.TRACK, Theme.TRACK);
		ui.put(ColourRole.SCRIM, Theme.SCRIM);
		ui.put(ColourRole.CHAT_PREFIX, Theme.ACCENT);
		assertEquals(ui, spec.colours());
		assertSame(spec, look.spec(), "the look draws the built-in spec itself");
		assertEquals(plain ? Theme.PLAIN_BG : Theme.BG_PANEL, look.surface());
		assertEquals(plain ? Theme.PLAIN_PRIMARY : Theme.TEXT_PRIMARY, look.text(Theme.TEXT_PRIMARY));
		assertEquals(plain ? Theme.PLAIN_PRIMARY : Theme.ACCENT, look.text(Theme.ACCENT));
		assertEquals(plain ? Theme.PLAIN_SECONDARY : Theme.TEXT_SECONDARY, look.text(Theme.TEXT_SECONDARY));
		assertEquals(plain ? Theme.PLAIN_MUTED : Theme.TEXT_MUTED, look.text(Theme.TEXT_MUTED));
		assertEquals(Theme.SUCCESS, look.text(Theme.SUCCESS), "a colour that means something stays");
	}

	/** Orbit: its own material ({@link Theme}'s {@code ORBIT_*}), and every colour that means something as in the others. */
	private static void orbit(Look look, ThemeSpec spec) {
		ThemeSpec stone = BuiltinThemes.CRYPTLIGHT;
		Map<ColourRole, Integer> want = new java.util.EnumMap<>(stone.colours());
		want.put(ColourRole.SURFACE, Theme.ORBIT_BG);
		want.put(ColourRole.RAISED, Theme.ORBIT_RAISED);
		want.put(ColourRole.INSET, Theme.ORBIT_BG);
		want.put(ColourRole.BORDER, Theme.ORBIT_BORDER);
		want.put(ColourRole.BORDER_HOVER, Theme.ORBIT_MUTED);
		want.put(ColourRole.SHADE, Theme.ORBIT_SHADE);
		want.put(ColourRole.ACCENT, Theme.ORBIT_ACCENT);
		want.put(ColourRole.ACCENT_DEEP, Theme.ORBIT_ACCENT_DEEP);
		want.put(ColourRole.ACCENT_TEXT, Theme.ORBIT_ACCENT);
		want.put(ColourRole.TEXT_PRIMARY, Theme.ORBIT_PRIMARY);
		want.put(ColourRole.TEXT_SECONDARY, Theme.ORBIT_SECONDARY);
		want.put(ColourRole.TEXT_MUTED, Theme.ORBIT_MUTED);
		want.put(ColourRole.TITLE, Theme.ORBIT_PRIMARY);
		want.put(ColourRole.CHAT_PREFIX, Theme.ORBIT_ACCENT);
		assertEquals(want, spec.colours());
		assertSame(spec, look.spec());
		assertEquals(Theme.ORBIT_PRIMARY, look.text(Theme.TEXT_PRIMARY));
		assertEquals(Theme.ORBIT_ACCENT, look.text(Theme.ACCENT), "the accent is the brand in Orbit, as in Cryptlight");
		assertEquals(Theme.ORBIT_ACCENT, look.paint(Theme.ACCENT));
		assertEquals(Theme.SUCCESS, look.text(Theme.SUCCESS), "a colour that means something stays");
		assertEquals(Theme.GOLD, look.paint(Theme.GOLD), "gold stays the one warm colour");
		assertEquals(Theme.ORBIT_RULE, look.rule());
		assertTrue(look.dotted() && look.square() && !look.flat() && !look.plain());
	}

	@ParameterizedTest
	@EnumSource(HudTheme.class)
	void styleIsWhatTheLookDoes(HudTheme theme) {
		Look look = Look.of(theme, true);
		ThemeSpec spec = BuiltinThemes.of(theme);
		assertEquals(look.plain(), spec.panel() == PanelStyle.LINES);
		assertEquals(look.edge(), spec.edge());
		assertEquals(look.motion(), spec.motion() == Motion.FULL);
		assertEquals(look.alertEntry(), spec.motion() == Motion.ALERTS);
		assertEquals(look.plain() ? 3 : Theme.PAD_X, spec.padX());
		assertEquals(look.plain() ? 2 : Theme.PAD_Y, spec.padY());
		assertEquals(look.plain() ? 0 : Theme.ROW_GAP, spec.lineGap());
		assertEquals(look.plain() ? 1 : (int) Theme.DISPLAY_SCALE, spec.bigNumber());
		assertEquals(theme == HudTheme.COMPETITIVE, Look.of(theme, false) != look, "only a switchable background changes the look");
	}
}
