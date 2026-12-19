package dev.dungeonkit.ui;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

import dev.dungeonkit.core.model.DungeonClass;
import java.util.HashSet;
import java.util.Set;
import org.junit.jupiter.api.Test;

class ThemeTest {
	private static int alpha(int argb) {
		return argb >>> 24;
	}

	@Test
	void surfaceAlphasMatchDesign() {
		assertEquals(219, alpha(Theme.BG_PANEL)); // 86% of 255 = 219.3
		assertEquals(242, alpha(Theme.BG_RAISED)); // 95% = 242.25
		assertEquals(255, alpha(Theme.BORDER)); // one opaque line
		assertEquals(26, alpha(Theme.TRACK)); // 10% = 25.5, rounds up
		assertEquals(0x15171A, Theme.rgb(Theme.BG_PANEL)); // deepslate
		assertEquals(0xFFFFFF, Theme.rgb(Theme.TRACK));
	}

	@Test
	void argbClampsAndKeepsRgb() {
		assertEquals(0xFF123456, Theme.argb(1.5f, 0x123456));
		assertEquals(0x00123456, Theme.argb(-1f, 0x123456));
		assertEquals(0x00ABCDEF, Theme.argb(0f, 0xFFABCDEF));
	}

	@Test
	void tintIsTwentyPercentOfTheSameColour() {
		int t = Theme.tint(Theme.ACCENT);
		assertEquals(51, alpha(t));
		assertEquals(Theme.rgb(Theme.ACCENT), Theme.rgb(t));
	}

	@Test
	void seriesColoursAreDistinctTokens_notVerdicts_andRepeat() {
		Set<Integer> seen = new HashSet<>();
		for (int n = 1; n <= Theme.seriesSize(); n++) {
			int c = Theme.series(n);
			assertTrue(seen.add(c), "duplicate series colour " + n);
			assertNotEquals(Theme.SUCCESS, c);
			assertNotEquals(Theme.DANGER, c);
		}
		assertEquals(Theme.series(1), Theme.series(Theme.seriesSize() + 1));
		assertEquals(Theme.ACCENT, Theme.series(1));
	}

	@Test
	void everyClassHasItsOwnColour() {
		Set<Integer> seen = new HashSet<>();
		for (DungeonClass c : DungeonClass.values()) seen.add(Theme.classColour(c));
		assertEquals(DungeonClass.values().length, seen.size());
		assertEquals(0xFFFF7AB6, Theme.classColour(DungeonClass.HEALER));
		assertEquals(0xFF7BD88F, Theme.classColour(DungeonClass.TANK));
		assertEquals(Theme.TEXT_MUTED, Theme.classColour(null));
	}

	@Test
	void tierColours() {
		assertEquals(Theme.GOLD, Theme.tierColour("S+"), "gold is for what was earned");
		assertEquals(Theme.TEXT_PRIMARY, Theme.tierColour("S"));
		assertEquals(0xFF58A6FF, Theme.tierColour("a"));
		assertEquals(0xFF3FB950, Theme.tierColour(" B "));
		assertEquals(Theme.TEXT_SECONDARY, Theme.tierColour("C"));
		assertEquals(Theme.TEXT_SECONDARY, Theme.tierColour("D"));
		assertEquals(Theme.TEXT_MUTED, Theme.tierColour("?"));
		assertEquals(Theme.TEXT_MUTED, Theme.tierColour(null));
	}

	@Test
	void colourblindSwapsSuccessAndDanger() {
		assertEquals(Theme.SUCCESS, Theme.success(false));
		assertEquals(Theme.DANGER, Theme.danger(false));
		assertEquals(0xFF58A6FF, Theme.success(true));
		assertEquals(0xFFFF9F43, Theme.danger(true));
		assertNotEquals(Theme.success(true), Theme.danger(true));
		assertEquals(Theme.success(true), Theme.verdict(true, true));
		assertEquals(Theme.danger(false), Theme.verdict(false, false));
	}

	@Test
	void verdictPrefixIsGlyphAndOneSpaceOrNothing() {
		assertEquals("", Theme.verdictPrefix(true, false));
		assertEquals("", Theme.verdictPrefix(false, false));
		assertEquals("▲ ", Theme.verdictPrefix(true, true));
		assertEquals("▼ ", Theme.verdictPrefix(false, true));
		assertSame(Theme.verdictPrefix(true, true), Theme.verdictPrefix(true, true), "constant, not rebuilt");
	}

	@Test
	void mixBlendsEveryChannelAndClamps() {
		assertEquals(Theme.BORDER, Theme.mix(Theme.BORDER, Theme.BORDER_HOVER, 0f));
		assertEquals(Theme.BORDER_HOVER, Theme.mix(Theme.BORDER, Theme.BORDER_HOVER, 1f));
		assertEquals(Theme.BORDER_HOVER, Theme.mix(Theme.BORDER, Theme.BORDER_HOVER, 3f));
		assertEquals(Theme.BORDER, Theme.mix(Theme.BORDER, Theme.BORDER_HOVER, -1f));
		assertEquals(0x80808080, Theme.mix(0x00000000, 0xFFFFFFFF, 0.5f));
		assertEquals(0xFF000080, Theme.mix(0xFF0000FF, 0xFF000000, 0.5f), "alpha kept, blue halved");
	}

	/** The brightest thing a panel can lie over, and the darkest. */
	private static final int SNOW = 0xFFFFFF, NIGHT = 0x000000;

	@Test
	void textIsReadableOnPanelsOverSnowAndInTheDark() {
		for (int surface : new int[] {Theme.BG_PANEL, Theme.BG_RAISED}) {
			for (int world : new int[] {SNOW, NIGHT}) {
				int bg = Contrast.over(surface, world);
				String where = Integer.toHexString(bg);
				assertTrue(Contrast.ratio(Theme.TEXT_PRIMARY, bg) >= 7, "primary on " + where);
				for (int c : new int[] {Theme.TEXT_SECONDARY, Theme.ACCENT, Theme.GOLD, Theme.WARNING, Theme.INFO, Theme.SUCCESS}) {
					assertTrue(Contrast.ratio(c, bg) >= 4.5, Integer.toHexString(c) + " on " + where);
				}
				for (int c : new int[] {Theme.TEXT_MUTED, Theme.DANGER}) {
					assertTrue(Contrast.ratio(c, bg) >= 3, Integer.toHexString(c) + " on " + where);
				}
			}
		}
	}

	/** A hovered card or button stands on the one wash; its texts stay readable on it. */
	@Test
	void textsAreReadableOnTheHoverWash() {
		for (int world : new int[] {SNOW, NIGHT}) {
			int card = Contrast.over(Theme.BG_PANEL, Contrast.over(Theme.BG_RAISED, world));
			int hot = Contrast.over(Theme.hover(Theme.ACCENT), card);
			assertTrue(Contrast.ratio(Theme.TEXT_PRIMARY, hot) >= 7);
			assertTrue(Contrast.ratio(Theme.TEXT_SECONDARY, hot) >= 4.5);
			assertTrue(Contrast.ratio(Theme.ACCENT, hot) >= 4.5, "a hovered Done button");
		}
	}

	/** One border, opaque, and a quieter rule under a header: the rule separates, the border outlines. */
	@Test
	void theRuleIsQuieterThanTheBorder() {
		assertEquals(0xFF, alpha(Theme.BORDER), "one opaque line, no bevel");
		assertEquals(0xFF, alpha(Theme.RULE));
		int raised = Contrast.over(Theme.BG_RAISED, NIGHT);
		assertTrue(Contrast.ratio(Theme.BORDER, raised) > Contrast.ratio(Theme.RULE, raised));
		assertTrue(Contrast.ratio(Theme.RULE, raised) > 1.05, "but there");
	}

	/** The HUD editor's grid is there to align to; the guide that says "snapped" must win over it at a glance. */
	@Test
	void theGridIsQuieterThanAGuide() {
		for (int world : new int[] {SNOW, 0x202020}) {
			int scrim = Contrast.over(Theme.SCRIM, world);
			double grid = Contrast.ratio(Contrast.over(Theme.GRID_LINE, scrim), scrim);
			double guide = Contrast.ratio(Contrast.over(Theme.ACCENT, scrim), scrim);
			assertTrue(grid < 1.25, "quiet: " + grid);
			assertTrue(grid > 1.02, "but there: " + grid);
			assertTrue(guide > grid * 1.2, guide + " against " + grid);
		}
	}

	/** Soul says "on, chosen, focus" and nothing else, gold says "earned". */
	@Test
	void theAccentAndGoldAreNoOtherMeaning() {
		int[] meanings = {Theme.SUCCESS, Theme.WARNING, Theme.DANGER, Theme.INFO, Theme.DANGER_CB, Theme.CLASS_HEALER,
				Theme.CLASS_MAGE, Theme.CLASS_BERSERK, Theme.CLASS_ARCHER, Theme.CLASS_TANK};
		for (int m : meanings) {
			assertTrue(Contrast.distance(Theme.ACCENT, m) >= 60, "accent and " + Integer.toHexString(m));
		}
		assertNotEquals(Theme.GOLD, Theme.WARNING);
		assertNotEquals(Theme.GOLD, Theme.CLASS_ARCHER);
	}

	/** The deep accent (a switch that is on) and gold's foot are darker than their colour. */
	@Test
	void theDeepTonesAreDarker() {
		assertTrue(Contrast.luminance(Theme.ACCENT) > 2 * Contrast.luminance(Theme.ACCENT_DEEP));
		assertTrue(Contrast.luminance(Theme.GOLD) > 2 * Contrast.luminance(Theme.GOLD_DEEP));
	}

	/** No violet left in the chrome: every chrome colour is far from the old brand. */
	@Test
	void noVioletLeftInTheChrome() {
		for (int c : new int[] {Theme.ACCENT, Theme.ACCENT_DEEP, Theme.BG_PANEL, Theme.BG_RAISED, Theme.BORDER, Theme.RULE,
				Theme.TEXT_PRIMARY, Theme.TEXT_SECONDARY, Theme.TEXT_MUTED}) {
			int r = (c >> 16) & 0xFF, g = (c >> 8) & 0xFF, b = c & 0xFF;
			assertTrue(!(b > g + 12 && r > g), "violet-ish: " + Integer.toHexString(c));
		}
	}

	/** A part that must be one fill has to look like the two fills it stands for. */
	@Test
	void overIsWhatTwoFillsLookLike() {
		int top = Theme.hover(Theme.ACCENT);
		int both = Theme.over(top, Theme.BG_PANEL);
		for (int ground : new int[] {0xFFFFFF, 0x000000, 0x916363}) {
			int expected = Contrast.over(top, Contrast.over(Theme.BG_PANEL, ground));
			assertTrue(Contrast.distance(expected, Contrast.over(both, ground)) <= 3, Integer.toHexString(ground));
		}
		assertEquals(Theme.ACCENT, Theme.over(Theme.ACCENT, Theme.BG_PANEL), "opaque covers");
		assertEquals(Theme.BG_PANEL, Theme.over(0, Theme.BG_PANEL), "nothing on top changes nothing");
		assertEquals(0, Theme.over(0, 0));
	}
}
