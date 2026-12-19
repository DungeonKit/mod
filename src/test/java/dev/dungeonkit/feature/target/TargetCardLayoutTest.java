package dev.dungeonkit.feature.target;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import dev.dungeonkit.core.config.Config;
import dev.dungeonkit.core.hud.HudStack;
import dev.dungeonkit.core.hud.Rect;
import dev.dungeonkit.core.target.Target;
import dev.dungeonkit.core.target.TargetKind;
import dev.dungeonkit.ui.HudEditorTest;
import dev.dungeonkit.ui.Look;
import dev.dungeonkit.ui.Panel;
import dev.dungeonkit.ui.UiPrefs;
import dev.dungeonkit.ui.VanillaHud;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;

/**
 * The target card's default spot (docs/DESIGN.md "Type and spacing"): below right of the crosshair, clear of it, the hotbar and the boss bar on every
 * screen of the layout tests; clear of the chat except at GUI scale 4 on 16:9 and in a small window, where nothing below the
 * middle is. A long teammate line keeps it clear of the crosshair too.
 */
class TargetCardLayoutTest {
	/** As DefaultLayoutTest: 1080p at GUI scale 2, 3, 4; 21:9 at 2, 3, 4; 854×480 at Auto. */
	private static final int[][] SCREENS = {{960, 540}, {640, 360}, {480, 270}, {1280, 540}, {853, 360}, {640, 270}, {427, 240}};

	@AfterEach
	void cryptlightAgain() {
		Look.use(Look.CRYPTLIGHT);
	}

	@ParameterizedTest
	@MethodSource("dev.dungeonkit.ui.Looks#themes")
	void itStandsBelowRightOfTheCrosshairOnNothingOfTheGame(Look look) {
		Look.use(look);
		TargetCardFeature card = new TargetCardFeature(new Config(), () -> 0L, HudEditorTest::vanillaWidth, UiPrefs.fixed(false, false));
		Panel wide = new Panel(HudEditorTest::vanillaWidth);
		TargetCardFeature.fill(wide, new Target(1, TargetKind.TEAMMATE, "Technoblade_Fan99", -1, -1, "Berserk 50, dead", null));
		for (Panel p : new Panel[] {card.preview(), wide.layout()}) {
			for (int[] s : SCREENS) {
				int w = s[0], h = s[1];
				Rect r = TargetCardFeature.DEFAULT_POSITION.toScreen(w, h, p.width(), p.height());
				String what = look + " " + w + "x" + h + " " + r;
				assertTrue(r.x() >= w / 2 + HudStack.CROSSHAIR_CLEARANCE, "right of the crosshair: " + what);
				assertTrue(r.y() >= h / 2 + HudStack.CROSSHAIR_CLEARANCE, "below it: " + what);
				assertFalse(VanillaHud.overlap(r, VanillaHud.hotbar(w, h)), "hotbar: " + what);
				assertFalse(VanillaHud.overlap(r, VanillaHud.bossBar(w)), "boss bar: " + what);
				boolean small = (w == 480 && h == 270) || (w == 427 && h == 240);
				if (!small) assertFalse(VanillaHud.overlap(r, VanillaHud.chat(h)), "chat: " + what);
			}
		}
	}
}
