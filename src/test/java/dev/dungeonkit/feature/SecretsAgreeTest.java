package dev.dungeonkit.feature;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import dev.dungeonkit.core.config.Config;
import dev.dungeonkit.core.dungeon.DungeonState;
import dev.dungeonkit.core.dungeon.RunPhase;
import dev.dungeonkit.core.model.Floor;
import dev.dungeonkit.core.model.Puzzle;
import dev.dungeonkit.core.score.MissingPoint;
import dev.dungeonkit.feature.runoverview.RunOverview;
import dev.dungeonkit.feature.score.ScoreHud;
import dev.dungeonkit.ui.Panel;
import dev.dungeonkit.ui.UiPrefs;
import java.util.List;
import java.util.Optional;
import java.util.OptionalDouble;
import java.util.OptionalInt;
import java.util.concurrent.atomic.AtomicReference;
import org.junit.jupiter.api.Test;

/** The Secrets rows of Run overview and Score and the Before-boss check count to one number, whatever the run is like. */
class SecretsAgreeTest {
	private static String secrets(Panel p) {
		for (int i = 0; i < p.rowCount(); i++) if ("Secrets".equals(p.rowAt(i).label())) return p.rowAt(i).shownValue();
		throw new AssertionError("no Secrets row");
	}

	@Test
	void oneNumberInEveryState() {
		AtomicReference<DungeonState> state = new AtomicReference<>();
		UiPrefs prefs = UiPrefs.fixed(true, false); // numbers jump, so each state shows its own
		RunOverview run = new RunOverview(new Config(), state::get, String::length, prefs);
		ScoreHud score = new ScoreHud(new Config(), state::get, null, () -> 0L, String::length, prefs);
		int missing = 0, met = 0;
		for (String code : List.of("E", "F1", "F3", "F6", "F7", "M5")) {
			for (int failed = 0; failed <= 4; failed++) {
				for (int deaths : new int[] {0, 1, 6}) {
					for (int crypts : new int[] {0, 5}) {
						for (int seconds : new int[] {300, 1_100}) {
							for (int found = 1; found <= 45; found++) {
								// As the tab shows it, with one decimal.
								double percent = Math.round(found * 1000.0 / 45) / 10.0;
								DungeonState s = new DungeonState(true, true, Floor.parse(code), RunPhase.CLEARING,
										OptionalInt.of(80), OptionalInt.of(seconds), List.of(), Optional.empty(),
										OptionalInt.of(found), OptionalDouble.of(percent), OptionalInt.of(crypts),
										OptionalInt.of(deaths), OptionalInt.of(4),
										java.util.Collections.nCopies(failed, new Puzzle("Quiz", Puzzle.State.FAILED)), 0, false,
										false, false, Optional.empty(), Optional.empty(), OptionalInt.empty(), Optional.empty());
								state.set(s);
								String shown = secrets(run.live());
								assertEquals(shown, secrets(score.live()), s.toString());
								int needed = Integer.parseInt(shown.split("/")[1]);
								List<MissingPoint> open = MissingPoint.of(s).stream()
										.filter(m -> m.kind() == MissingPoint.Kind.SECRETS).toList();
								if (found >= needed) {
									assertEquals(List.of(), open, s.toString());
									met++;
								} else {
									assertEquals(needed - found, open.getFirst().count(), s.toString());
									assertTrue(open.getFirst().worth() > 0, s.toString());
									missing++;
								}
							}
						}
					}
				}
			}
		}
		assertTrue(missing > 1_000 && met > 1_000, missing + " missing, " + met + " met");
	}
}
