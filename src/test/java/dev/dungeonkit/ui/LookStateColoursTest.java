package dev.dungeonkit.ui;

import static org.junit.jupiter.api.Assertions.assertEquals;

import dev.dungeonkit.core.theme.ThemeFile;
import dev.dungeonkit.core.theme.ThemeResolver;
import dev.dungeonkit.core.theme.ThemeSpec;
import java.util.List;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;

/**
 * A theme's state, class and gold colours reach panels, alerts, toasts and world labels through
 * {@link Look#state}, {@link Look#paint}, {@link Look#deep} and {@link Look#light}; the built-ins draw every pixel as before.
 */
class LookStateColoursTest {
	/** Every token that means something, as features hand them to the components. */
	private static final int[] STATES = {Theme.SUCCESS, Theme.WARNING, Theme.DANGER, Theme.INFO, Theme.SUCCESS_CB,
			Theme.DANGER_CB, Theme.GOLD, Theme.GOLD_DEEP, Theme.CLASS_HEALER, Theme.CLASS_MAGE, Theme.CLASS_BERSERK,
			Theme.CLASS_ARCHER, Theme.CLASS_TANK, Theme.TRACK, Theme.TIER_S_PLUS, Theme.TIER_A, Theme.TIER_B};

	@AfterEach
	void reset() {
		Look.colourblind(() -> false);
	}

	private static ThemeSpec pack(String json) {
		var parsed = ThemeFile.parse("p", json);
		return ThemeResolver.resolve(List.of(parsed.draft())).themes().get("p").spec();
	}

	@ParameterizedTest
	@MethodSource("dev.dungeonkit.ui.Looks#all")
	void aBuiltInKeepsEveryStateColour(Look look) {
		for (boolean cb : new boolean[] {false, true}) {
			Look.colourblind(() -> cb);
			for (int c : STATES) {
				assertEquals(Integer.toHexString(c), Integer.toHexString(look.state(c)), look + " state, colourblind " + cb);
				assertEquals(Integer.toHexString(c), Integer.toHexString(look.paint(c)), look + " paint");
				assertEquals(Integer.toHexString(c), Integer.toHexString(look.text(c)), look + " text");
			}
			// Orbit's accent is starlight, its own material (BuiltinThemesMatchTest); every other built-in keeps soul fire.
			if (look == Look.ORBIT) {
				assertEquals(Theme.ORBIT_ACCENT, look.paint(Theme.ACCENT), "Orbit paints starlight");
				assertEquals(Theme.ORBIT_ACCENT_DEEP, look.paint(Theme.ACCENT_DEEP), "and its deep starlight");
			} else {
				for (int c : new int[] {Theme.ACCENT, Theme.ACCENT_DEEP}) {
					assertEquals(c, look.paint(c), look + " paint of the accent");
				}
			}
			for (int n = 1; n <= Theme.seriesSize(); n++) assertEquals(Theme.series(n), look.label(Theme.series(n)), "series " + n);
		}
	}

	@Test
	void aPacksStatesClassesAndGoldReachTheHud() {
		Look look = Look.of(pack("""
				{"colours": {"danger": "#FF2BD6", "mage": "#1FD1B8", "gold": "#FFB000", "goldDeep": "#804000", "accent": "#FF8A3D",
				 "accentDeep": "#7A2E08", "track": "#33FFFFFF", "success": "#00FF00"}}"""), true);
		assertEquals(0xFFFF2BD6, look.text(Theme.DANGER), "a red delta in Splits");
		assertEquals(0xFFFF2BD6, look.paint(Theme.danger(false)));
		assertEquals(0xFF1FD1B8, look.paint(Theme.classColour(dev.dungeonkit.core.model.DungeonClass.MAGE)), "Party's dot");
		assertEquals(0xFF1FD1B8, look.label(Theme.CLASS_MAGE), "the class tag over a teammate");
		assertEquals(0xFFFFB000, look.text(Theme.tierColour("S+")));
		assertEquals(0xFF804000, look.paint(Theme.GOLD_DEEP), "the pack's goldDeep");
		assertEquals(0xFF7A2E08, look.paint(Theme.ACCENT_DEEP));
		assertEquals(0xFFFF8A3D, look.paint(Theme.ACCENT), "the edge is the pack's accent");
		assertEquals(0xFF00FF00, look.paint(Theme.SUCCESS), "a bar is the mapped colour, flat");
		assertEquals(0x33FFFFFF, look.paint(Theme.TRACK));
		assertEquals(Theme.WARNING, look.text(Theme.WARNING), "what the pack leaves is Cryptlight's");
		assertEquals(0x2EFF2BD6, look.labelTint(Theme.argb(0.18f, Theme.DANGER)), "a box's fill keeps its alpha");
	}

	@Test
	void theBlueIsInfoOrColourblindSuccess() {
		Look look = Look.of(pack("{\"colours\": {\"info\": \"#00FFFF\", \"successColourblind\": \"#0000FF\", \"dangerColourblind\": \"#FFFF00\"}}"), true);
		assertEquals(0xFF00FFFF, look.state(Theme.INFO));
		assertEquals(0xFF00FFFF, look.text(Theme.success(true)), "one ARGB: without colourblind mode it reads as info");
		Look.colourblind(() -> true);
		assertEquals(0xFF0000FF, look.text(Theme.success(true)), "good must read as the pack's colourblind good");
		assertEquals(0xFF0000FF, look.paint(Theme.INFO));
		assertEquals(0xFFFFFF00, look.text(Theme.danger(true)));
	}

	@Test
	void theAccentIsTheBrandOnFillsAndTheTextAccentOnText() {
		Look look = Look.of(pack("{\"extends\": \"competitive\", \"colours\": {\"accent\": \"#FF8A3D\"}}"), true);
		assertEquals(0xFFFF8A3D, look.paint(Theme.ACCENT));
		assertEquals(look.colour(dev.dungeonkit.core.theme.ColourRole.ACCENT_TEXT), look.text(Theme.ACCENT));
		assertEquals(Theme.ACCENT, look.label(Theme.ACCENT), "series 1 in the world stays");
	}
}
