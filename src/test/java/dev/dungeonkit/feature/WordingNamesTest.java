package dev.dungeonkit.feature;

import static org.junit.jupiter.api.Assertions.*;

import dev.dungeonkit.core.config.FeatureSpec;
import dev.dungeonkit.core.dungeon.DungeonTracker;
import dev.dungeonkit.core.event.ChatLineEvent;
import dev.dungeonkit.core.event.EventBus;
import dev.dungeonkit.core.event.ScoreboardEvent;
import dev.dungeonkit.core.event.TrackerBinding;
import dev.dungeonkit.core.parse.ScoreboardParser;
import dev.dungeonkit.core.wording.WordingCheck;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;
import org.junit.jupiter.api.Test;

/** {@code /dk debug features} calls the features what the settings call them. */
class WordingNamesTest {
	@Test
	void everyRowIsNamedLikeItsFeature() {
		EventBus bus = new EventBus((e, ex) -> fail(ex));
		new TrackerBinding(new DungeonTracker(), bus);
		WordingCheck check = new WordingCheck();
		check.subscribe(bus);
		List<String> side = List.of("The Catacombs (M7)");
		bus.post(new ScoreboardEvent("SKYBLOCK", side, ScoreboardParser.parse("SKYBLOCK", side)));
		for (String l : List.of("[NPC] Mort: Here, I found this map when I first entered the dungeon.", "[BOSS] Maxor: WELL!",
				"[BOSS] Goldor: Who dares?", "Your Phoenix Pet saved you from certain death!", "☠ Defeated Necron in 06m 12s")) {
			bus.post(new ChatLineEvent(l));
		}
		Set<String> names = SettingsWordingTest.SPECS.stream().map(FeatureSpec::name).collect(Collectors.toSet());
		Set<String> rows = check.rows().stream().map(WordingCheck.Row::feature).collect(Collectors.toSet());
		assertEquals(10, rows.size(), "a run without its text names every feature: " + rows);
		assertEquals(Set.of(), rows.stream().filter(r -> !names.contains(r)).collect(Collectors.toSet()));
	}
}
