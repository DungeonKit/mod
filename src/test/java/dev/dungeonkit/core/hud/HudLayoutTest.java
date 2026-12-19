package dev.dungeonkit.core.hud;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import dev.dungeonkit.core.config.Config;
import dev.dungeonkit.core.config.ResetCommand;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.atomic.AtomicInteger;
import org.junit.jupiter.api.Test;

class HudLayoutTest {
	private static final float EPS = 1e-6f;

	// Anchors and positions

	@Test
	void anchorGridIsComplete() {
		for (int c = 0; c < 3; c++) {
			for (int r = 0; r < 3; r++) {
				HudAnchor a = HudAnchor.of(c, r);
				assertEquals(c, a.column());
				assertEquals(r, a.row());
			}
		}
	}

	@Test
	void toScreenPerAnchor() {
		// 100x50 element on a 480x270 screen, 4px in from the anchor edge.
		assertEquals(new Rect(4, 4, 100, 50), HudPosition.of(HudAnchor.TOP_LEFT, 4, 4).toScreen(480, 270, 100, 50));
		assertEquals(new Rect(376, 4, 100, 50), HudPosition.of(HudAnchor.TOP_RIGHT, 4, 4).toScreen(480, 270, 100, 50));
		assertEquals(new Rect(4, 216, 100, 50), HudPosition.of(HudAnchor.BOTTOM_LEFT, 4, 4).toScreen(480, 270, 100, 50));
		assertEquals(new Rect(376, 216, 100, 50),
				HudPosition.of(HudAnchor.BOTTOM_RIGHT, 4, 4).toScreen(480, 270, 100, 50));
		assertEquals(new Rect(190, 110, 100, 50), HudPosition.of(HudAnchor.CENTRE, 0, 0).toScreen(480, 270, 100, 50));
		assertEquals(new Rect(200, 100, 100, 50), HudPosition.of(HudAnchor.CENTRE, 10, -10).toScreen(480, 270, 100, 50));
	}

	@Test
	void rightAnchoredElementStaysAtTheRightWhenTheScreenGrows() {
		HudPosition p = HudPosition.fromScreen(370, 6, 100, 50, 480, 270, 1f);
		assertEquals(HudAnchor.TOP_RIGHT, p.anchor());
		assertEquals(10, p.x());
		assertEquals(6, p.y());
		// GUI scale 4 → 2 on 1920x1080: the screen doubles, the gap to the right edge stays 10.
		assertEquals(new Rect(850, 6, 100, 50), p.toScreen(960, 540, 100, 50));
	}

	@Test
	void fromScreenPicksTheNearestThird() {
		assertEquals(HudAnchor.TOP_LEFT, HudPosition.fromScreen(0, 0, 20, 20, 300, 300, 1f).anchor());
		assertEquals(HudAnchor.CENTRE, HudPosition.fromScreen(140, 140, 20, 20, 300, 300, 1f).anchor());
		assertEquals(HudAnchor.BOTTOM_RIGHT, HudPosition.fromScreen(280, 280, 20, 20, 300, 300, 1f).anchor());
		assertEquals(HudAnchor.TOP, HudPosition.fromScreen(140, 0, 20, 20, 300, 300, 1f).anchor());
		assertEquals(HudAnchor.LEFT, HudPosition.fromScreen(0, 140, 20, 20, 300, 300, 1f).anchor());
	}

	@Test
	void fromScreenRoundTripsEveryOnScreenPosition() {
		int sw = 427, sh = 240, w = 61, h = 33; // odd sizes on purpose: centre maths uses integer division
		for (int x = 0; x <= sw - w; x += 7) {
			for (int y = 0; y <= sh - h; y += 5) {
				HudPosition p = HudPosition.fromScreen(x, y, w, h, sw, sh, 1f);
				assertEquals(new Rect(x, y, w, h), p.toScreen(sw, sh, w, h), "at " + x + "," + y);
			}
		}
	}

	@Test
	void positionsStayOnScreen() {
		// Saved far off to the right of a now-smaller screen: pulled back on.
		assertEquals(new Rect(380, 220, 100, 50), HudPosition.of(HudAnchor.TOP_LEFT, 900, 900).toScreen(480, 270, 100, 50));
		// Negative offsets from the right edge would push it off the right side.
		assertEquals(380, HudPosition.of(HudAnchor.TOP_RIGHT, -40, 0).toScreen(480, 270, 100, 50).x());
		// Bigger than the screen: pinned to the top-left.
		assertEquals(new Rect(0, 0, 600, 300), HudPosition.of(HudAnchor.BOTTOM_RIGHT, 4, 4).toScreen(480, 270, 600, 300));
		// fromScreen clamps too.
		HudPosition p = HudPosition.fromScreen(-30, 500, 100, 50, 480, 270, 1f);
		assertEquals(new Rect(0, 220, 100, 50), p.toScreen(480, 270, 100, 50));
	}

	@Test
	void leftAndTopMatchToScreen() {
		HudPosition p = HudPosition.of(HudAnchor.BOTTOM, 3, 9);
		Rect r = p.toScreen(480, 270, 77, 41);
		assertEquals(r.x(), p.left(480, 77));
		assertEquals(r.y(), p.top(270, 41));
	}

	@Test
	void thirdsHandleDegenerateScreens() {
		assertEquals(0, HudAnchor.third(5, 0));
		assertEquals(0, HudAnchor.third(0, 3));
		assertEquals(1, HudAnchor.third(1, 3));
		assertEquals(2, HudAnchor.third(2, 3));
	}

	// Scale

	@Test
	void scaleClampsWithoutRounding() {
		assertEquals(0.5f, HudScale.clamp(0.1f));
		assertEquals(2.0f, HudScale.clamp(9f));
		assertEquals(1.0f, HudScale.clamp(Float.NaN));
		assertEquals(0.75f, HudScale.clamp(0.75f));
		assertEquals(2f / 3f, HudScale.clamp(2f / 3f));
		assertEquals(0.5f, new HudPosition(HudAnchor.TOP_LEFT, 0, 0, 0.01f).scale());
	}

	@Test
	void sharpPercentagesPerGuiScale() {
		assertEquals(List.of(100, 200), HudScale.sharpPercents(1));
		assertEquals(List.of(50, 100, 150, 200), HudScale.sharpPercents(2));
		assertEquals(List.of(67, 100, 133, 167, 200), HudScale.sharpPercents(3));
		assertEquals(List.of(50, 75, 100, 125, 150, 175, 200), HudScale.sharpPercents(4));
		assertEquals(HudScale.sharpPercents(1), HudScale.sharpPercents(0), "no window yet");
		assertTrue(HudScale.isSharp(75, 4));
		assertFalse(HudScale.isSharp(70, 4));
		assertFalse(HudScale.isSharp(75, 2));
		assertTrue(HudScale.isSharp(67, 3));
		assertFalse(HudScale.isSharp(50, 1));
	}

	@Test
	void everySharpPercentageIsDrawnWithWholePixels() {
		for (int gui = 1; gui <= 9; gui++) {
			for (int p : HudScale.sharpPercents(gui)) {
				float pixels = HudScale.factor(p, gui) * gui;
				assertEquals(Math.round(pixels), pixels, 1e-6f, p + "% at " + gui);
				assertTrue(p >= 50 && p <= 200);
			}
		}
		assertEquals(0.67f, HudScale.factor(67, 4), "a third only where there are thirds");
		assertEquals(0.7f, HudScale.factor(70, 4), "any other value is drawn as it was saved");
		assertEquals(1f, HudScale.factor(100, 3));
	}

	@Test
	void nearestAndNextSharpPercentage() {
		assertEquals(75, HudScale.nearestSharp(70, 4));
		assertEquals(50, HudScale.nearestSharp(62, 4));
		assertEquals(67, HudScale.nearestSharp(50, 3));
		assertEquals(100, HudScale.nearestSharp(50, 1));
		assertEquals(200, HudScale.nearestSharp(199, 1));

		assertEquals(125, HudScale.stepPercent(100, 1, 4));
		assertEquals(75, HudScale.stepPercent(100, -1, 4));
		assertEquals(75, HudScale.stepPercent(70, 1, 4), "from a value between two");
		assertEquals(50, HudScale.stepPercent(70, -1, 4));
		assertEquals(200, HudScale.stepPercent(200, 1, 4));
		assertEquals(50, HudScale.stepPercent(50, -1, 3), "nothing sharp below");
		assertEquals(125, HudScale.stepPercent(100, 15, 4));
		assertEquals(125, HudScale.stepPercent(100, 15, 8), "two steps of an eighth");
		assertEquals(200, HudScale.stepPercent(190, 15, 4), "the last one if none is far enough");
		assertEquals(50, HudScale.stepPercent(63, -15, 8));
	}

	/** What is drawn is the product: for every GUI scale and global scale, also one that isn't sharp itself. */
	@Test
	void theWheelStopsWhereTheProductIsSharp() {
		for (int gui = 1; gui <= 6; gui++) {
			for (int percent = 50; percent <= 200; percent++) {
				float global = HudScale.factor(percent, gui);
				String at = percent + "% at " + gui;
				for (int dir = -1; dir <= 1; dir += 2) {
					float s = 1f;
					int steps = 0;
					for (float next; (next = HudScale.step(s, dir, global, gui)) != s; s = next) {
						assertTrue(dir > 0 ? next > s : next < s, at);
						assertTrue(next >= 0.5f && next <= 2f, at);
						float pixels = next * global * gui;
						assertEquals(Math.round(pixels), pixels, 1e-4f, at);
						assertTrue(++steps < 40, at);
					}
				}
				if (HudScale.isSharp(percent, gui)) {
					float up = HudScale.step(1f, 1, global, gui), down = HudScale.step(1f, -1, global, gui);
					if (up != 1f) assertEquals(1f, HudScale.step(up, -1, global, gui), at + ": there and back, exactly");
					if (down != 1f) assertEquals(1f, HudScale.step(down, 1, global, gui), at + ": there and back, exactly");
				}
			}
		}
	}

	@Test
	void theWheelsSteps() {
		assertEquals(1.25f, HudScale.step(1f, 1, 1f, 4));
		assertEquals(0.75f, HudScale.step(1f, -1, 1f, 4));
		assertEquals(1.5f, HudScale.step(1f, 1, 1f, 2));
		assertEquals(4f / 3f, HudScale.step(1f, 1, 1f, 3));
		assertEquals(2f, HudScale.step(1f, 1, 1f, 1));
		assertEquals(1f, HudScale.step(1f, -1, 1f, 1), "half a pixel is none");
		assertEquals(4f / 3f, HudScale.step(1f, 1, 0.75f, 4), "three quarters become a whole");
		assertEquals(1.25f, HudScale.step(1.2f, 1, 1f, 4), "saved in tenths before 111");
		assertEquals(1f, HudScale.step(1.2f, -1, 1f, 4));
		assertEquals(1.75f, HudScale.step(1f, 3.0, 1f, 4));
		assertEquals(2f, HudScale.step(1f, 30, 1f, 4));
		assertEquals(0.5f, HudScale.step(1f, -30, 1f, 4));
		assertEquals(2f, HudScale.step(2f, 1, 1f, 4));
		assertEquals(2f, HudScale.step(2f, 1, 0.7f, 4), "above the last sharp one it doesn't turn back");
	}

	@Test
	void fractionalTrackpadScrollStillMovesOneStep() {
		assertEquals(1.25f, HudScale.step(1f, 0.2, 1f, 4));
		assertEquals(0.75f, HudScale.step(1f, -0.3, 1f, 4));
		assertEquals(1.2f, HudScale.step(1.2f, 0, 1f, 4));
		assertEquals(1.2f, HudScale.step(1.2f, Double.NaN, 1f, 4));
	}

	/** Also thirds and the tenths of before 111: a saved scale comes back as it was. */
	@Test
	void savedScalesLoadUnchanged() {
		HudPositions saved = new HudPositions(() -> { });
		for (float s : new float[] {0.5f, 0.7f, 0.75f, 2f / 3f, 1.1f, 4f / 3f, 2f}) {
			saved.apply(Map.of("x", HudPosition.of(HudAnchor.TOP_LEFT, 4, 4).withScale(s)));
			HudPositions read = new HudPositions(() -> { });
			read.readSilently(JsonParser.parseString(saved.toJson().toString()));
			assertEquals(s, read.get("x").orElseThrow().scale());
		}
	}

	@Test
	void scaledSizeRoundsUpToWholePixels() {
		assertEquals(100, HudScale.size(100, 1f));
		assertEquals(150, HudScale.size(100, 1.5f));
		assertEquals(37, HudScale.size(73, 0.5f));
		assertEquals(110, HudScale.size(100, 1.1f)); // 1.1f * 100 = 110.00000238... must not become 111
		assertEquals(0, HudScale.size(0, 2f));
		assertEquals(1, HudScale.size(1, 0.5f));
	}

	@Test
	void scaleLabel() {
		assertEquals("1.0×", HudScale.label(1f));
		assertEquals("0.5×", HudScale.label(0.5f));
		assertEquals("1.7×", HudScale.label(1.7f));
		assertEquals("2.0×", HudScale.label(5f));
		assertEquals("0.75×", HudScale.label(0.75f));
		assertEquals("1.33×", HudScale.label(4f / 3f));
		assertEquals("1.05×", HudScale.label(1.05f));
	}

	// Snapping

	@Test
	void snapsToScreenEdgesAndCentre() {
		Snapper.Snap s = Snapper.snap(new Rect(3, 100, 50, 20), 480, 270, List.of(), 0);
		assertEquals(0, s.x());
		assertEquals(0, s.guideX());
		assertFalse(s.hasGuideY());
		assertEquals(100, s.y());

		// Right edge 3px from the screen's right edge.
		s = Snapper.snap(new Rect(427, 100, 50, 20), 480, 270, List.of(), 0);
		assertEquals(430, s.x());
		assertEquals(480, s.guideX());

		// Centre 2px off the screen's centre line.
		s = Snapper.snap(new Rect(213, 124, 50, 20), 480, 270, List.of(), 0);
		assertEquals(215, s.x());
		assertEquals(240, s.guideX());
		assertEquals(125, s.y());
		assertEquals(135, s.guideY());
	}

	@Test
	void snapsToOtherElementsEdges() {
		Rect other = new Rect(200, 40, 80, 30);
		// Left edge 3px right of the other's right edge → flush.
		Snapper.Snap s = Snapper.snap(new Rect(283, 90, 40, 20), 480, 270, List.of(other), 0);
		assertEquals(280, s.x());
		assertEquals(280, s.guideX());
		// Top 2px below the other's bottom → flush.
		s = Snapper.snap(new Rect(100, 72, 40, 20), 480, 270, List.of(other), 0);
		assertEquals(70, s.y());
		assertEquals(70, s.guideY());
	}

	@Test
	void picksTheClosestLineAndPrefersTheScreenOnATie() {
		// Left edge at 3: screen edge 0 is 3 away, other's right edge at 5 is 2 away → the element wins.
		// (Other spans -10..5, centre -3: out of reach.)
		Snapper.Snap s = Snapper.snap(new Rect(3, 100, 40, 20), 480, 270, List.of(new Rect(-10, 0, 15, 5)), 0);
		assertEquals(5, s.x());
		// Tie (both 2 away): screen first.
		s = Snapper.snap(new Rect(2, 100, 40, 20), 480, 270, List.of(new Rect(-12, 0, 16, 4)), 0);
		assertEquals(0, s.x());
		assertEquals(0, s.guideX());
	}

	@Test
	void outOfReachDoesNotSnap() {
		Snapper.Snap s = Snapper.snap(new Rect(5 + Snapper.THRESHOLD, 50, 40, 20), 480, 270, List.of(), 0);
		assertEquals(5 + Snapper.THRESHOLD, s.x());
		assertFalse(s.hasGuideX());
		s = Snapper.snap(new Rect(Snapper.THRESHOLD, 50, 40, 20), 480, 270, List.of(), 0);
		assertEquals(0, s.x());
		assertTrue(s.hasGuideX());
	}

	@Test
	void gridAppliesOnlyWhenNoLineIsInReach() {
		Snapper.Snap s = Snapper.snap(new Rect(61, 99, 40, 20), 480, 270, List.of(), 8);
		assertEquals(64, s.x());
		assertEquals(96, s.y());
		assertFalse(s.hasGuideX());
		s = Snapper.snap(new Rect(2, 99, 40, 20), 480, 270, List.of(), 8);
		assertEquals(0, s.x()); // screen edge beats the grid, with a guide
		assertTrue(s.hasGuideX());
	}

	@Test
	void snapResultStaysOnScreen() {
		Snapper.Snap s = Snapper.snap(new Rect(-50, 400, 40, 20), 480, 270, List.of(), 8);
		assertEquals(0, s.x());
		assertEquals(250, s.y());
	}

	// Persistence

	@Test
	void positionsRoundTripThroughJson() {
		AtomicInteger saves = new AtomicInteger();
		HudPositions hud = new HudPositions(saves::incrementAndGet);
		Map<String, HudPosition> changes = new HashMap<>();
		changes.put("run_overview", new HudPosition(HudAnchor.BOTTOM_RIGHT, 4, 12, 1.5f));
		changes.put("splits", HudPosition.of(HudAnchor.LEFT, 2, -30));
		hud.apply(changes);
		assertEquals(1, saves.get());

		HudPositions back = new HudPositions(() -> { });
		back.readSilently(JsonParser.parseString(hud.toJson().toString()));
		assertEquals(hud.all(), back.all());
	}

	@Test
	void applyFiresOnceAndOnlyOnChange() {
		AtomicInteger saves = new AtomicInteger();
		HudPositions hud = new HudPositions(saves::incrementAndGet);
		Map<String, HudPosition> changes = new HashMap<>();
		changes.put("a", null); // default and already default: nothing to do
		hud.apply(changes);
		assertEquals(0, saves.get());
		changes.put("a", HudPosition.of(HudAnchor.TOP, 0, 4));
		hud.apply(changes);
		hud.apply(changes); // same again: no save
		assertEquals(1, saves.get());
		changes.put("a", null); // back to default
		hud.apply(changes);
		assertEquals(2, saves.get());
		assertTrue(hud.get("a").isEmpty());
		hud.resetAll(); // nothing saved: no save
		assertEquals(2, saves.get());
	}

	@Test
	void applyLeavesUnmentionedIdsAlone() {
		HudPositions hud = new HudPositions(() -> { });
		hud.readSilently(JsonParser.parseString("{\"removed_feature\":{\"anchor\":\"TOP\",\"x\":1,\"y\":2}}"));
		Map<String, HudPosition> changes = new HashMap<>();
		changes.put("run_overview", null);
		hud.apply(changes);
		assertTrue(hud.get("removed_feature").isPresent());
	}

	@Test
	void malformedEntriesFallBackToDefault() {
		HudPositions hud = new HudPositions(() -> { });
		hud.readSilently(JsonParser.parseString("""
				{
				  "no_anchor": {"x": 1, "y": 2},
				  "bad_anchor": {"anchor": "MIDDLE_EARTH", "x": 1, "y": 2},
				  "string_x": {"anchor": "TOP", "x": "4", "y": 2},
				  "not_object": 5,
				  "lower_case": {"anchor": "bottom_left", "x": 4.6, "y": 1e9},
				  "no_scale": {"anchor": "RIGHT", "x": 0, "y": 0},
				  "bad_scale": {"anchor": "RIGHT", "x": 0, "y": 0, "scale": 40}
				}"""));
		assertTrue(hud.get("no_anchor").isEmpty());
		assertTrue(hud.get("bad_anchor").isEmpty());
		assertTrue(hud.get("string_x").isEmpty());
		assertTrue(hud.get("not_object").isEmpty());
		HudPosition lc = hud.get("lower_case").orElseThrow();
		assertEquals(HudAnchor.BOTTOM_LEFT, lc.anchor());
		assertEquals(5, lc.x());
		assertEquals(HudPositions.MAX_OFFSET, lc.y());
		assertEquals(1f, hud.get("no_scale").orElseThrow().scale(), EPS);
		assertEquals(2f, hud.get("bad_scale").orElseThrow().scale(), EPS);

		hud.readSilently(null);
		assertTrue(hud.all().isEmpty());
		hud.readSilently(JsonParser.parseString("[1,2]"));
		assertTrue(hud.all().isEmpty());
	}

	@Test
	void configSavesHudSectionAndOldFilesStillLoad() {
		Config config = new Config();
		AtomicInteger saves = new AtomicInteger();
		config.addListener(saves::incrementAndGet);
		// A file written before the HUD editor existed: no "hud" key.
		config.read(JsonParser.parseString("{\"version\":1,\"global\":{},\"features\":{}}").getAsJsonObject());
		assertTrue(config.hud().all().isEmpty());

		Map<String, HudPosition> changes = new HashMap<>();
		changes.put("run_overview", HudPosition.of(HudAnchor.TOP_RIGHT, 4, 4));
		config.hud().apply(changes);
		assertEquals(1, saves.get(), "a HUD change saves the config");

		JsonObject json = config.toJson();
		assertTrue(json.getAsJsonObject("hud").has("run_overview"));
		Config reloaded = new Config();
		reloaded.read(json);
		assertEquals(config.hud().all(), reloaded.hud().all());

		// Resetting everything leaves the layout alone (the editor has its own reset).
		new ResetCommand(reloaded).run("all");
		assertEquals(1, reloaded.hud().all().size());
		// Re-reading a file without "hud" clears positions.
		reloaded.read(new JsonObject());
		assertNull(reloaded.hud().all().get("run_overview"));
	}
}
