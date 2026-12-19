package dev.dungeonkit.feature;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import dev.dungeonkit.core.config.Config;
import dev.dungeonkit.core.hud.HudTheme;
import dev.dungeonkit.feature.runoverview.RunOverview;
import dev.dungeonkit.ui.HudEditorTest;
import dev.dungeonkit.ui.Look;
import dev.dungeonkit.ui.Panel;
import dev.dungeonkit.ui.Theme;
import dev.dungeonkit.ui.UiPrefs;
import dev.dungeonkit.ui.config.Card;
import dev.dungeonkit.ui.config.ConfigScreenModel;
import dev.dungeonkit.ui.hud.HudElement;
import dev.dungeonkit.ui.hud.HudScene;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

/** Every panel of the mod in every theme, with its sample data and in the widths of the vanilla font. */
class PanelThemesTest {
	private record Text(String text, int x, int argb) {}

	@AfterEach
	void cryptlightAgain() {
		Look.use(Look.CRYPTLIGHT);
	}

	private static List<HudElement> elements() {
		return StartWithoutFontTest.ELEMENTS.stream().map(make -> make.apply(HudEditorTest::vanillaWidth)).toList();
	}

	private static List<Panel> previews(HudElement e) {
		List<Panel> out = new ArrayList<>(List.of(e.preview()));
		if (e.altPreview() != null) {
			out.add(e.altPreview().panel());
			out.add(e.altPreview().narrow());
		}
		for (HudScene scene : e.scenes()) if (!out.contains(e.preview(scene))) out.add(e.preview(scene));
		return out;
	}

	private static TreeMap<Integer, List<Text>> lines(Panel p) {
		TreeMap<Integer, List<Text>> lines = new TreeMap<>();
		p.texts((s, x, y, argb) -> lines.computeIfAbsent(y, k -> new ArrayList<>()).add(new Text(s, x, argb)));
		return lines;
	}

	@Test
	void competitiveClipsNothingAndWritesNothingOverAnother() {
		Look.use(Look.COMPETITIVE);
		for (HudElement e : elements()) {
			for (Panel p : previews(e)) {
				if (p.card() != null) continue; // a form of its own, not lines: TargetCardTest
				TreeMap<Integer, List<Text>> lines = lines(p);
				assertFalse(lines.isEmpty(), e.id());
				int y = 2;
				for (Map.Entry<Integer, List<Text>> line : lines.entrySet()) {
					assertEquals(y, line.getKey(), e.id() + ": no line is left empty");
					y += p.columnName() == null ? 10 : 9; // the table's lines are closer
					int x = 3;
					for (Text t : line.getValue().stream().sorted((a, b) -> a.x - b.x).toList()) {
						String what = e.id() + ": " + line.getValue();
						assertTrue(t.x >= x, what);
						x = t.x + HudEditorTest.vanillaWidth(t.text) + 4;
					}
					assertTrue(x - 4 <= p.width() - 3, e.id() + " is " + p.width() + " wide: " + line.getValue());
				}
				assertEquals(lines.lastKey() + 9 + 2, p.height(), e.id());
			}
		}
	}

	/** docs/DESIGN.md "Themes", Measured: lower in every case, and only three get wider. */
	@Test
	void competitiveTakesLessRoom() {
		List<String> wider = new ArrayList<>();
		for (HudElement e : elements()) {
			if (e.preview().card() != null) continue; // a form of its own: TargetCardTest
			Look.use(Look.CRYPTLIGHT);
			int w = e.preview().width(), h = e.preview().height();
			Look.use(Look.COMPETITIVE);
			assertTrue(e.preview().height() <= h * 0.8, e.id() + " " + h + " to " + e.preview().height());
			if (e.preview().width() > w) wider.add(e.id() + " " + w + " to " + e.preview().width());
		}
		assertEquals(List.of("run_overview 100 to 103", "score_estimate 96 to 116", "room_secrets 94 to 98"), wider);
	}

	/**
	 * docs/DESIGN.md "Themes", Vigil: Competitive's lines to the pixel, so every layout that holds for one holds for the other. Only
	 * the title has another colour: the accent, or gold once the panel has earned it.
	 */
	@Test
	void vigilIsCryptlightsLayoutToThePixel() {
		// Vigil keeps the slab's layout (header, big number, label left and value right) and only draws it flat, so
		// every place and layout test of Cryptlight holds for it.
		for (HudElement e : elements()) {
			for (int i = 0; i < previews(e).size(); i++) {
				Look.use(Look.CRYPTLIGHT);
				Panel c = previews(e).get(i);
				int w = c.width(), h = c.height(), room = c.roomHeight();
				Look.use(Look.VIGIL);
				Panel v = previews(e).get(i);
				assertEquals(w, v.width(), e.id());
				assertEquals(h, v.height(), e.id());
				assertEquals(room, v.roomHeight(), e.id());
				assertEquals(c.heroY(), v.heroY(), e.id());
			}
		}
	}

	private static List<Text> all(TreeMap<Integer, List<Text>> lines) {
		List<Text> out = new ArrayList<>();
		lines.values().forEach(out::addAll);
		return out;
	}

	/** There and back: Cryptlight is to the pixel what it was. */
	@Test
	void cryptlightIsTheSameAfterASwitch() {
		for (HudElement e : elements()) {
			for (int i = 0; i < previews(e).size(); i++) {
				Look.use(Look.CRYPTLIGHT);
				Panel p = previews(e).get(i);
				int w = p.width(), h = p.height();
				Look.use(Look.COMPETITIVE_BARE);
				previews(e);
				Look.use(Look.CRYPTLIGHT);
				previews(e);
				assertEquals(w, p.width(), e.id());
				assertEquals(h, p.height(), e.id());
			}
		}
	}

	@Test
	void onlySplitsHasNoTitleLine() {
		Look.use(Look.COMPETITIVE);
		List<String> without = new ArrayList<>();
		for (HudElement e : elements()) {
			Panel p = e.preview();
			if (!lines(p).firstEntry().getValue().getFirst().text.equals(p.title() + ":")) without.add(e.id());
		}
		assertEquals(List.of("run_splits"), without);
	}

	/** The settings screen is open while the theme is chosen: its cards take the new size of their preview on the next frame. */
	@Test
	void theSettingsScreenFollowsTheChoice() {
		Config config = new Config();
		Look.follow(config);
		RunOverview run = new RunOverview(config, () -> null, HudEditorTest::vanillaWidth, UiPrefs.fixed(true, false));
		ConfigScreenModel m = new ConfigScreenModel(config, Map.of(run.id(), run), HudEditorTest::vanillaWidth, UiPrefs.fixed(true, false));
		m.layout(960, 540);
		m.toggleExpanded(run.id());
		m.layout(960, 540);
		Card card = m.cards().stream().filter(c -> c.id().equals(run.id())).findFirst().orElseThrow();
		int before = card.preview().h();
		config.global().set(Config.THEME, HudTheme.COMPETITIVE);
		m.layout(960, 540);
		assertTrue(card.preview().h() < before, before + " to " + card.preview().h());
		assertEquals(Look.COMPETITIVE, run.preview().look());
	}
}
