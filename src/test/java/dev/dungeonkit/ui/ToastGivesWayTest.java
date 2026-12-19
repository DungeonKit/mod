package dev.dungeonkit.ui;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import dev.dungeonkit.core.hud.HudPositions;
import dev.dungeonkit.core.hud.Rect;
import dev.dungeonkit.core.hud.ToastSpots;
import dev.dungeonkit.ui.hud.HudElement;
import dev.dungeonkit.ui.hud.HudLayout;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;

/** A toast that was up before the panels, as the first one is for whoever joins a run while it shows (docs/DESIGN.md "Toast"). */
class ToastGivesWayTest {
	private final Toasts toasts = new Toasts(UiPrefs.fixed(true, false));
	private final HudLayout layout = new HudLayout();
	private final HudPositions positions = new HudPositions(() -> { });

	@AfterEach
	void cryptlightAgain() {
		Look.use(Look.CRYPTLIGHT);
	}

	/** One frame, as {@code HudRenderer} draws it. Returns whether the toasts were given spots. */
	private boolean frame(List<HudElement> panels) {
		layout.update(panels, positions, 1f, 480, 270);
		layout.displace(toasts);
		if (!toasts.needsPlace(480, 270)) return false;
		ToastSpots spots = new ToastSpots().begin(480, 270);
		layout.occupy(spots);
		toasts.place(spots, 480, 270, HudEditorTest::vanillaWidth);
		return true;
	}

	private static Rect rect(Toasts.Toast t) {
		return new Rect(t.x(), t.y(), t.width(), t.height());
	}

	private boolean covered(Toasts.Toast t) {
		return layout.covers(rect(t));
	}

	/** All at once in the lobby, and Party a moment later, when the tab list comes. */
	@ParameterizedTest
	@MethodSource("dev.dungeonkit.ui.Looks#themes")
	void theFirstToastMakesRoomForThePanelsOfTheLobby(Look look) {
		Look.use(look);
		for (int late = 0; late < 4; late++) {
			toasts.clear();
			boolean[] first = {false}, second = {false};
			List<HudElement> all = HudEditorTest.fivePanelLayouts(HudEditorTest::vanillaWidth, false).getFirst();
			List<HudElement> panels = new ArrayList<>();
			for (int i = 0; i < 4; i++) panels.addAll(PanelFadeTest.live(all.subList(i, i + 1), i == late ? second : first));
			Toasts.Toast t = toasts.push(Sigil.MARK, Onboarding.TITLE, Onboarding.BODY, Theme.ACCENT, 0);
			assertTrue(frame(panels));
			assertEquals(ToastSpots.TOP, t.y());
			int w = t.width(), x = t.x();
			first[0] = true;
			frame(panels);
			second[0] = true;
			frame(panels);
			assertEquals(4, layout.count());
			assertFalse(covered(t), look + " " + rect(t));
			assertEquals(w, t.width());
			assertEquals(x, t.x());
			assertFalse(frame(panels), "then it stays");
		}
	}

	/**
	 * However a panel got onto a toast (it came up, grew or moved: Crystals came up small and moved onto "jeb_ is back" at Maxor), the
	 * toast goes to a free spot, and stays there.
	 */
	@Test
	void aPanelOnAToastSendsItAwayHoweverItGotThere() {
		List<HudElement> panels = PanelFadeTest.live(HudEditorTest.fivePanelLayouts(HudEditorTest::vanillaWidth, false).getFirst().subList(0, 4), new boolean[] {true});
		layout.update(panels, positions, 1f, 480, 270);
		Toasts.Toast t = toasts.push(Sigil.MARK, "First", null, Theme.ACCENT, 0);
		toasts.place(new ToastSpots().begin(480, 270), 480, 270, HudEditorTest::vanillaWidth); // as if they had been elsewhere
		assertTrue(covered(t));
		int x = t.x(), w = t.width();
		assertTrue(frame(panels));
		assertFalse(covered(t), rect(t).toString());
		assertEquals(x, t.x());
		assertEquals(w, t.width());
		assertFalse(frame(panels), "then it stays");
	}

}
