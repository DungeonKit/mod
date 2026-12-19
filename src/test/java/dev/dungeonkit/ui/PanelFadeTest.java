package dev.dungeonkit.ui;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

import dev.dungeonkit.core.alerts.Severity;
import dev.dungeonkit.core.alerts.Subtitle;
import dev.dungeonkit.core.hud.HudPosition;
import dev.dungeonkit.core.hud.HudPositions;
import dev.dungeonkit.core.hud.Rect;
import dev.dungeonkit.ui.hud.HudElement;
import dev.dungeonkit.ui.hud.HudLayout;
import dev.dungeonkit.ui.hud.PanelFade;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;

/** Panels under the centred alert step back, and only those (docs/DESIGN.md "Alert"). */
class PanelFadeTest {
	/** GUI scale 2, 3 and 4 on 1080p. */
	private static final int[][] SCREENS = {{960, 540}, {640, 360}, {480, 270}};
	private static final long UP = 1_000;

	private final Alerts alerts = new Alerts(UiPrefs.fixed(false, false));
	private final HudPositions positions = new HudPositions(() -> { });

	@AfterEach
	void cryptlightAgain() {
		Look.use(Look.CRYPTLIGHT);
	}

	/** {@code e} as it is in a run: up, with its sample data. */
	record Live(HudElement e, boolean[] up) implements HudElement {
		@Override
		public String id() {
			return e.id();
		}

		@Override
		public String name() {
			return e.name();
		}

		@Override
		public HudPosition defaultPosition() {
			return e.defaultPosition();
		}

		@Override
		public boolean enabled() {
			return true;
		}

		@Override
		public Panel preview() {
			return e.preview();
		}

		@Override
		public Panel live() {
			return up[0] ? e.preview() : null;
		}
	}

	static List<HudElement> live(List<HudElement> panels, boolean[] up) {
		List<HudElement> out = new ArrayList<>();
		for (HudElement e : panels) out.add(new Live(e, up));
		return out;
	}

	private void show(String title, String detail, long now) {
		alerts.clear();
		alerts.show(Sigil.KEY, title, detail == null ? null : Subtitle.detail(detail), Theme.TEXT_PRIMARY, Severity.INFO, now);
	}

	private Rect area(int w, int h, long now) {
		return alerts.area(w, h, HudEditorTest::vanillaWidth, now);
	}

	@ParameterizedTest
	@MethodSource("dev.dungeonkit.ui.Looks#themes")
	void aPanelThatMeetsTheAlertFadesAndNoOther(Look look) {
		Look.use(look);
		String[][] texts = {{"Wither key", "Picked up by Steve"}, {"Blood opened", null}, {"Enter boss by 13:59", null},
				{"Wither key", "Picked up by WWWWWWWWWWWWWWWW"}};
		HudLayout layout = new HudLayout();
		for (int[] s : SCREENS) {
			int faded = 0, stayed = 0;
			for (boolean colourblind : new boolean[] {false, true}) {
				for (List<HudElement> five : HudEditorTest.fivePanelLayouts(HudEditorTest::vanillaWidth, colourblind)) {
					layout.update(live(five, new boolean[] {true}), positions, 1f, s[0], s[1]);
					assertEquals(5, layout.count());
					for (String[] t : texts) {
						show(t[0], t[1], 0);
						Rect a = area(s[0], s[1], UP);
						PanelFade fade = new PanelFade(UiPrefs.fixed(false, colourblind));
						fade.begin();
						for (int i = 0; i < layout.count(); i++) {
							Rect p = new Rect(layout.x(i), layout.y(i), layout.panel(i).width(), layout.panel(i).height());
							String what = five.get(i).id() + " " + p + " and " + t[0] + " " + a + " on " + s[0];
							assertEquals(p.overlaps(a) ? PanelFade.UNDER_ALERT : 1f, fade.alpha(layout, i, a, UP), 1e-6f, what);
							if (p.overlaps(a)) faded++;
							else stayed++;
						}
					}
				}
			}
			assertTrue(stayed > 0, "some stay on " + s[0]);
			if (s[0] == 480) assertTrue(faded > 0, "at GUI scale 4 the alert lies on panels");
		}
	}

	/** Title at 2x with its 2 px shadow, subtitle with 1 px; nothing else. */
	@Test
	void theAreaIsWhatTheAlertDraws() {
		int top = Alerts.top(270);
		show("Wither key", "Picked up by Steve", 0);
		int title = HudEditorTest.vanillaWidth("Wither key") * 2;
		assertEquals(new Rect(240 - title / 2, top, title + 2, Alerts.HEIGHT), area(480, 270, UP));
		assertSame(area(480, 270, UP), area(480, 270, UP + 1), "nothing new per frame");

		show("Wither key", "Picked up by WWWWWWWWWWWWWWWW", 0);
		int small = HudEditorTest.vanillaWidth("Picked up by WWWWWWWWWWWWWWWW");
		assertTrue(small > title + 2);
		assertEquals(240 - small / 2, area(480, 270, UP).x());
		assertEquals(small + 1, area(480, 270, UP).w());

		show("Blood opened", null, 0);
		assertEquals(Theme.HERO_HEIGHT, area(480, 270, UP).h(), "the title alone, no line under it");
		show("i", null, 0);
		assertEquals(HudEditorTest.vanillaWidth("i") * 2 + 2, area(480, 270, UP).w(), "no sigil to make it wider");

		Look.use(Look.COMPETITIVE);
		show("Wither key", "Picked up by Steve", 0);
		assertEquals(top, area(480, 270, UP).y());
		assertEquals(Alerts.HEIGHT, area(480, 270, UP).h());
		show("Blood opened", null, 0);
		assertEquals(Theme.HERO_HEIGHT, area(480, 270, UP).h());
	}

	/** They come back while it fades out, not after it. With Reduce motion it doesn't fade, so they stay back to its end. */
	@Test
	void theAreaIsFreeAsSoonAsTheAlertLeaves() {
		assertNull(area(480, 270, 0));
		show("Wither key", null, 0);
		long leaves = Theme.MOTION_ENTER_MS + Alerts.DEFAULT_HOLD_MS;
		assertTrue(area(480, 270, leaves - 1) != null);
		assertNull(area(480, 270, leaves));
		assertTrue(alerts.visible(leaves));

		Alerts still = new Alerts(UiPrefs.fixed(true, false));
		still.show(Sigil.KEY, "Wither key", null, Theme.TEXT_PRIMARY, Severity.INFO, 0);
		assertTrue(still.area(480, 270, HudEditorTest::vanillaWidth, still.totalMs() - 1) != null);
		assertNull(still.area(480, 270, HudEditorTest::vanillaWidth, still.totalMs()));
	}

	private static float first(PanelFade fade, HudLayout layout, Rect alert, long now) {
		fade.begin();
		return fade.alpha(layout, 0, alert, now);
	}

	@Test
	void fadesThereAndBackAndHoldsWhileOneAlertFollowsAnother() {
		HudLayout layout = new HudLayout();
		boolean[] up = {true};
		List<HudElement> panels = live(HudEditorTest.fivePanelLayouts(HudEditorTest::vanillaWidth, false).getFirst(), up);
		layout.update(panels, positions, 1f, 480, 270);
		Rect on = new Rect(layout.x(0), layout.y(0), 1, 1), elsewhere = new Rect(-5, -5, 1, 1);
		PanelFade fade = new PanelFade(UiPrefs.fixed(false, false));
		assertEquals(1f, first(fade, layout, null, 0));
		assertEquals(1f, first(fade, layout, on, 100));
		float half = first(fade, layout, on, 100 + Theme.MOTION_ENTER_MS / 2);
		assertTrue(half < 1f && half > PanelFade.UNDER_ALERT, "on its way: " + half);
		assertEquals(PanelFade.UNDER_ALERT, first(fade, layout, on, 100 + Theme.MOTION_ENTER_MS), 1e-6f);
		assertEquals(PanelFade.UNDER_ALERT, first(fade, layout, new Rect(on.x(), on.y(), 9, 9), 400), 1e-6f, "the next alert");
		assertEquals(PanelFade.UNDER_ALERT, first(fade, layout, elsewhere, 500), 1e-6f, "starts back from where it is");
		assertEquals(1f, first(fade, layout, elsewhere, 500 + Theme.MOTION_ENTER_MS), 1e-6f);

		PanelFade still = new PanelFade(UiPrefs.fixed(true, false));
		assertEquals(1f, first(still, layout, null, 0));
		assertEquals(PanelFade.UNDER_ALERT, first(still, layout, on, 1), 1e-6f, "at once");
		assertEquals(1f, first(still, layout, null, 2), 1e-6f);
	}

	/** Otherwise it would flash up over the alert, or come back faded long after it. */
	@Test
	void aPanelThatComesUpIsAtOnceAsItHasToBe() {
		HudLayout layout = new HudLayout();
		boolean[] late = {false};
		List<HudElement> all = HudEditorTest.fivePanelLayouts(HudEditorTest::vanillaWidth, false).getFirst();
		List<HudElement> panels = new ArrayList<>(live(all.subList(0, 1), late));
		panels.addAll(live(all.subList(1, 5), new boolean[] {true}));
		Rect everywhere = new Rect(0, 0, 480, 270);
		PanelFade fade = new PanelFade(UiPrefs.fixed(false, false));
		layout.update(panels, positions, 1f, 480, 270);
		assertEquals(1, layout.element(0), "the first isn't up");
		assertEquals(1f, first(fade, layout, null, 0));

		late[0] = true;
		layout.update(panels, positions, 1f, 480, 270);
		assertEquals(0, layout.element(0));
		fade.begin();
		assertEquals(PanelFade.UNDER_ALERT, fade.alpha(layout, 0, everywhere, 10), 1e-6f);
		assertEquals(1f, fade.alpha(layout, 1, everywhere, 10), "this one was there and begins to fade");

		late[0] = false;
		layout.update(panels, positions, 1f, 480, 270);
		fade.begin();
		late[0] = true;
		layout.update(panels, positions, 1f, 480, 270);
		assertEquals(1f, first(fade, layout, null, 20), "gone for a frame, the alert too");
	}
}
