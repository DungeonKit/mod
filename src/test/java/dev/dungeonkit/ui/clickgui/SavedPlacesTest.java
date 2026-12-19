package dev.dungeonkit.ui.clickgui;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.google.gson.JsonParser;
import dev.dungeonkit.core.config.Category;
import java.util.Map;
import java.util.Set;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

/** The ClickGUI's saved places (docs/DESIGN.md "ClickGUI", "Remember places"). */
class SavedPlacesTest {
	@Test
	void whatIsWrittenReadsBackTheSame() {
		SavedPlaces saved = new SavedPlaces(Map.of(Category.BOSS, new PanelPlace(0.5, 0.25), Category.HUD,
				new PanelPlace(1, 0)), Set.of(Category.PUZZLES, Category.HUD));
		SavedPlaces back = SavedPlaces.fromJson(JsonParser.parseString(saved.toJson().toString()));
		assertEquals(saved, back);
		assertEquals("{\"version\":1,\"panels\":{\"boss\":{\"x\":0.5,\"y\":0.25},\"hud\":{\"x\":1.0,\"y\":0.0}},"
				+ "\"folded\":[\"puzzles\",\"hud\"]}", saved.toJson().toString());
	}

	@ParameterizedTest
	@ValueSource(strings = {"null", "[]", "3", "{}", "{\"panels\":7,\"folded\":{}}", "{\"panels\":{\"boss\":\"x\"}}",
			"{\"panels\":{\"nope\":{\"x\":0.5,\"y\":0.5}}}", "{\"panels\":{\"boss\":{\"x\":\"a\",\"y\":0.5}}}",
			"{\"panels\":{\"boss\":{\"x\":0.5}}}", "{\"folded\":[1,null,\"nope\",{}]}"})
	void badTextGivesTheStartLayout(String text) {
		assertTrue(SavedPlaces.fromJson(JsonParser.parseString(text)).isEmpty(), text);
	}

	@Test
	void aPartlyBrokenFileKeepsWhatItCanReadAndClampsTheRest() {
		SavedPlaces s = SavedPlaces.fromJson(JsonParser.parseString(
				"{\"panels\":{\"boss\":{\"x\":4,\"y\":-1},\"run_info\":7},\"folded\":[\"hud\",\"HUD\",5]}"));
		assertEquals(Map.of(Category.BOSS, new PanelPlace(1, 0)), s.places());
		assertEquals(Set.of(Category.HUD), s.folds());
	}

	@Test
	void aModelSavedAndRestoredHasItsPanelsBack() {
		dev.dungeonkit.core.config.Config config = new dev.dungeonkit.core.config.Config();
		// Only categories with features get a panel.
		for (var f : dev.dungeonkit.feature.SettingsWordingTest.SPECS) config.register(f);
		ClickGuiModel gui = new ClickGuiModel(config, dev.dungeonkit.ui.UiPrefs.fixed(true, false));
		gui.layout(960, 540);
		ClickPanel boss = gui.panel(Category.BOSS);
		gui.press(boss.header().x() + 3, boss.header().y() + 3, ClickGuiModel.LEFT);
		gui.drag(300, 200);
		gui.release();
		gui.fold(gui.panel(Category.ALERTS), true);
		SavedPlaces saved = SavedPlaces.fromJson(JsonParser.parseString(SavedPlaces.of(gui).toJson().toString()));

		ClickGuiModel again = new ClickGuiModel(config, dev.dungeonkit.ui.UiPrefs.fixed(true, false));
		again.restore(saved);
		again.layout(960, 540);
		assertEquals(boss.box().x(), again.panel(Category.BOSS).box().x());
		assertEquals(boss.box().y(), again.panel(Category.BOSS).box().y());
		assertTrue(again.panel(Category.ALERTS).folded());
	}
}
