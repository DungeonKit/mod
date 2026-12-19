package dev.dungeonkit.feature.blaze;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

import dev.dungeonkit.core.config.Category;
import dev.dungeonkit.core.config.Config;
import dev.dungeonkit.core.config.FeatureSettings;
import dev.dungeonkit.core.dungeon.DungeonState;
import dev.dungeonkit.core.dungeon.RunPhase;
import dev.dungeonkit.core.hud.HudStack;
import dev.dungeonkit.core.model.Floor;
import dev.dungeonkit.core.model.Puzzle;
import dev.dungeonkit.core.puzzle.blaze.HigherOrLower;
import dev.dungeonkit.core.puzzle.blaze.HigherOrLower.Blaze;
import dev.dungeonkit.ui.Panel;
import dev.dungeonkit.ui.Theme;
import dev.dungeonkit.ui.UiPrefs;
import dev.dungeonkit.ui.WorldHighlight;
import dev.dungeonkit.ui.WorldLabel;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.OptionalDouble;
import java.util.OptionalInt;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicReference;
import org.junit.jupiter.api.Test;

class HigherOrLowerFeatureTest {
	private static final Floor F3 = new Floor(false, 3);

	private final Config config = new Config();
	private final AtomicReference<DungeonState> state = new AtomicReference<>(DungeonState.OUTSIDE);
	private final AtomicBoolean colourblind = new AtomicBoolean();
	private final AtomicInteger measures = new AtomicInteger();
	private final HigherOrLowerFeature feature = new HigherOrLowerFeature(config, state::get, s -> {
		measures.incrementAndGet();
		return s.length() * 6;
	}, new UiPrefs() {
		@Override
		public boolean reduceMotion() {
			return false;
		}

		@Override
		public boolean colourblind() {
			return colourblind.get();
		}
	});

	private static DungeonState at(List<Puzzle> puzzles) {
		return at(puzzles, RunPhase.CLEARING);
	}

	private static DungeonState at(List<Puzzle> puzzles, RunPhase phase) {
		return new DungeonState(true, true, Optional.of(F3), phase, OptionalInt.of(30), OptionalInt.of(200),
				List.of(), Optional.empty(), OptionalInt.empty(), OptionalDouble.empty(), OptionalInt.empty(),
				OptionalInt.empty(), OptionalInt.of(3), puzzles, 0, false, false, false, Optional.empty(),
				Optional.empty(),
				OptionalInt.empty(), Optional.empty());
	}

	private static DungeonState open() {
		return at(List.of(new Puzzle("Higher Or Lower", Puzzle.State.PENDING)));
	}

	private void feed(DungeonState s) {
		state.set(s);
		feature.onState(s);
	}

	/** Blazes 1..n with these healths, blaze i at x = i. */
	private static List<Blaze> room(long... health) {
		List<Blaze> out = new ArrayList<>();
		for (int i = 0; i < health.length; i++) out.add(new Blaze(i + 1, health[i], i + 1, 70, 0));
		return out;
	}

	private static List<Blaze> without(List<Blaze> all, int... ids) {
		List<Blaze> out = new ArrayList<>(all);
		for (int id : ids) out.removeIf(b -> b.id() == id);
		return out;
	}

	private int tick;

	private void scan(List<Blaze> blazes) {
		tick += HigherOrLower.RESCAN_TICKS;
		feature.scan(tick, 0, 70, 0, blazes);
	}

	private FeatureSettings settings() {
		return config.feature(HigherOrLowerFeature.SPEC.id()).orElseThrow();
	}

	@Test
	void specIsAPuzzleFeatureWithAHighlightOption() {
		assertEquals(Category.PUZZLES, HigherOrLowerFeature.SPEC.category());
		assertTrue(HigherOrLowerFeature.SPEC.enabledByDefault());
		assertEquals(List.of("blaze_highlight", "blaze_numbers"),
				HigherOrLowerFeature.SPEC.options().stream().map(o -> o.key()).toList());
		assertEquals(HudStack.COLUMN, feature.defaultPosition());
	}

	@Test
	void hiddenUntilBlazesAreSeen() {
		assertNull(feature.live(), "outside");
		assertFalse(feature.scanDue(1), "outside: no scan");
		feed(open());
		assertTrue(feature.scanDue(1));
		assertNull(feature.live(), "puzzle open, nothing seen yet");
		scan(List.of());
		assertNull(feature.live(), "no blazes near the player");
		assertTrue(feature.highlights().isEmpty());
	}

	@Test
	void noScanWhileThePuzzleIsNotOpen() {
		feed(at(List.of(new Puzzle("Tic Tac Toe", Puzzle.State.PENDING))));
		assertFalse(feature.scanDue(1));
		feed(at(List.of(new Puzzle("Higher Or Lower", Puzzle.State.SOLVED))));
		assertFalse(feature.scanDue(1));
		feed(at(List.of(new Puzzle("Higher or Lower", Puzzle.State.PENDING))));
		assertTrue(feature.scanDue(1), "name compared ignoring case");
		settings().setEnabled(false);
		assertFalse(feature.scanDue(1), "feature off");
	}

	@Test
	void scansAFewTimesASecond() {
		feed(open());
		feature.scan(100, 0, 0, 0, List.of());
		assertFalse(feature.scanDue(100 + HigherOrLower.RESCAN_TICKS - 1));
		assertTrue(feature.scanDue(100 + HigherOrLower.RESCAN_TICKS));
	}

	@Test
	void unknownOrderShowsBothEndsOutlinedInInfo() {
		feed(open());
		scan(room(1_500, 300, 900));
		Panel p = feature.live();
		assertNotNull(p);
		assertEquals("Blaze", p.title());
		assertEquals("0/3", p.status());
		assertEquals(Theme.TEXT_PRIMARY, p.statusColour());
		assertEquals("Order", p.rowAt(0).label());
		assertEquals(Theme.UNKNOWN, p.rowAt(0).shownValue());
		assertEquals(Theme.TEXT_MUTED, p.rowAt(0).shownColour());
		assertEquals("Lowest", p.rowAt(1).label());
		assertEquals("300", p.rowAt(1).shownValue());
		assertEquals("Highest", p.rowAt(2).label());
		assertEquals("1,500", p.rowAt(2).shownValue());

		List<WorldHighlight> h = feature.highlights();
		assertEquals(2, h.size());
		assertEquals(WorldHighlight.mob(2, 70, 0, 0.6, 1.8, Theme.INFO, false), h.get(0));
		assertEquals(WorldHighlight.mob(1, 70, 0, 0.6, 1.8, Theme.INFO, false), h.get(1));
		assertSame(h, feature.highlights(), "same list until something changes");
	}

	@Test
	void afterTheFirstKillShowsNextAndThen() {
		feed(open());
		List<Blaze> all = room(1_500, 300, 900, 1_200);
		scan(all);
		scan(without(all, 2));
		Panel p = feature.live();
		assertEquals("1/4", p.status());
		assertEquals("Low first", p.rowAt(0).shownValue());
		assertEquals("Next", p.rowAt(1).label());
		assertEquals("900", p.rowAt(1).shownValue());
		assertEquals(Theme.SUCCESS, p.rowAt(1).shownColour());
		assertEquals("Then", p.rowAt(2).label());
		assertEquals("1,200", p.rowAt(2).shownValue());

		List<WorldHighlight> h = feature.highlights();
		assertEquals(List.of(WorldHighlight.mob(3, 70, 0, 0.6, 1.8, Theme.SUCCESS, true),
				WorldHighlight.mob(4, 70, 0, 0.6, 1.8, Theme.SUCCESS, false)), h);
	}

	@Test
	void highestFirstAndTheLastBlaze() {
		feed(open());
		List<Blaze> all = room(100, 200, 300);
		scan(all);
		scan(without(all, 3));
		assertEquals("High first", feature.live().rowAt(0).shownValue());
		scan(without(all, 3, 2));
		Panel p = feature.live();
		assertEquals("100", p.rowAt(1).shownValue());
		assertEquals(Theme.UNKNOWN, p.rowAt(2).shownValue(), "nothing after the last one");
		assertEquals(1, feature.highlights().size());
	}

	@Test
	void outOfOrderIsDangerWithAGlyphInColourblindMode() {
		feed(open());
		List<Blaze> all = room(100, 200, 300);
		scan(all);
		scan(without(all, 2));
		Panel p = feature.live();
		assertEquals("Broken", p.rowAt(0).shownValue());
		assertEquals(Theme.DANGER, p.rowAt(0).shownColour());
		assertEquals("Lowest", p.rowAt(1).label(), "order unknown: both ends again");
		colourblind.set(true);
		p = feature.live();
		assertEquals(Theme.verdictPrefix(false, true) + "Broken", p.rowAt(0).shownValue());
		assertEquals(Theme.DANGER_CB, p.rowAt(0).shownColour());
	}

	@Test
	void colourblindNextHasAGlyphAndSwappedColour() {
		feed(open());
		List<Blaze> all = room(100, 200, 300);
		scan(all);
		scan(without(all, 1));
		colourblind.set(true);
		Panel p = feature.live();
		assertEquals(Theme.verdictPrefix(true, true) + "200", p.rowAt(1).shownValue());
		assertEquals(Theme.SUCCESS_CB, p.rowAt(1).shownColour());
		assertEquals(Theme.SUCCESS_CB, feature.highlights().get(0).outline());
	}

	@Test
	void unchangedScansDoNotRemeasure() {
		feed(open());
		List<Blaze> all = room(100, 200, 300);
		scan(all);
		feature.live();
		List<WorldHighlight> h = feature.highlights();
		int before = measures.get();
		scan(room(100, 200, 300));
		feature.live();
		feature.live();
		assertEquals(before, measures.get());
		assertSame(h, feature.highlights());
	}

	@Test
	void highlightOptionOffKeepsThePanel() {
		feed(open());
		scan(room(100, 200));
		settings().options().set("blaze_highlight", false);
		assertTrue(feature.highlights().isEmpty());
		assertNotNull(feature.live());
	}

	@Test
	void solvingOrLeavingForgetsTheRoom() {
		feed(open());
		List<Blaze> all = room(100, 200);
		scan(all);
		scan(without(all, 1));
		feed(at(List.of(new Puzzle("Higher Or Lower", Puzzle.State.SOLVED))));
		assertNull(feature.live());
		assertTrue(feature.highlights().isEmpty());
		feed(open());
		scan(room(100, 200));
		assertEquals("0/2", feature.live().status(), "a fresh room");
		feed(DungeonState.OUTSIDE);
		assertNull(feature.live());
	}

	@Test
	void walkingOutOfTheRoomHidesWithoutKilling() {
		feed(open());
		scan(room(100, 200));
		feature.scan(tick + 10, 200, 70, 0, List.of());
		assertNull(feature.live());
		scan(room(100, 200));
		assertEquals("0/2", feature.live().status());
	}

	@Test
	void featureOffHidesEverything() {
		feed(open());
		scan(room(100, 200));
		settings().setEnabled(false);
		assertNull(feature.live());
		assertTrue(feature.highlights().isEmpty());
	}

	@Test
	void previewIsAPlayedRoom() {
		Panel p = feature.preview();
		assertEquals("Blaze", p.title());
		assertEquals("3/10", p.status());
		assertEquals("Low first", p.rowAt(0).shownValue());
		assertEquals("980", p.rowAt(1).shownValue());
		assertEquals("1,100", p.rowAt(2).shownValue());
		colourblind.set(true);
		assertEquals(Theme.verdictPrefix(true, true) + "980", feature.preview().rowAt(1).shownValue());
	}

	// Labels

	private static final double HEAD = 70 + 1.8 + WorldLabel.MOB_GAP;

	@Test
	void unknownOrderLabelsOnlyTheEnds() {
		feed(open());
		scan(room(1_500, 300, 900));
		List<WorldLabel> l = feature.labels();
		assertEquals(List.of(new WorldLabel("Lowest", 2, HEAD, 0, Theme.INFO),
				new WorldLabel("Highest", 1, HEAD, 0, Theme.INFO)), l);
		assertSame(l, feature.labels(), "same list until something changes");
	}

	@Test
	void knownOrderNumbersEveryBlazeNextInSuccess() {
		feed(open());
		List<Blaze> all = room(1_500, 300, 900, 1_200);
		scan(all);
		scan(without(all, 2));
		assertEquals(List.of(new WorldLabel("1", 3, HEAD, 0, Theme.SUCCESS),
				new WorldLabel("2", 4, HEAD, 0, Theme.TEXT_PRIMARY), new WorldLabel("3", 1, HEAD, 0, Theme.TEXT_PRIMARY)),
				feature.labels());
		scan(without(all, 2, 3));
		assertEquals(List.of(new WorldLabel("1", 4, HEAD, 0, Theme.SUCCESS),
				new WorldLabel("2", 1, HEAD, 0, Theme.TEXT_PRIMARY)), feature.labels(), "renumbered after a kill");
	}

	@Test
	void labelsFollowColourblindMode() {
		feed(open());
		List<Blaze> all = room(100, 200, 300);
		scan(all);
		scan(without(all, 1));
		List<WorldLabel> before = feature.labels();
		colourblind.set(true);
		List<WorldLabel> after = feature.labels();
		assertEquals(Theme.SUCCESS_CB, after.get(0).colour());
		assertEquals(before.size(), after.size());
	}

	@Test
	void numbersOptionOffKeepsBoxesAndPanel() {
		feed(open());
		scan(room(100, 200));
		assertEquals(2, feature.labels().size());
		settings().options().set(HigherOrLowerFeature.NUMBERS_KEY, false);
		assertTrue(feature.labels().isEmpty());
		assertEquals(2, feature.highlights().size());
		assertNotNull(feature.live());
	}

	@Test
	void noLabelsOutsideTheRoomOrWhenOff() {
		assertTrue(feature.labels().isEmpty(), "outside");
		feed(open());
		scan(room(100, 200));
		settings().setEnabled(false);
		assertTrue(feature.labels().isEmpty(), "feature off");
		settings().setEnabled(true);
		feed(at(List.of(new Puzzle("Higher Or Lower", Puzzle.State.SOLVED))));
		assertTrue(feature.labels().isEmpty(), "solved");
	}

	@Test
	void placesPastTenStillNumber() {
		assertEquals("1", HigherOrLowerFeature.place(0));
		assertEquals("10", HigherOrLowerFeature.place(9));
		assertEquals("11", HigherOrLowerFeature.place(10));
	}

	/** A puzzle left unsolved stays pending in the tab list all through the boss; there are no blazes to look for there. */
	@Test
	void theBossFightClosesThePuzzle() {
		feed(open());
		scan(room(100, 200, 300));
		assertNotNull(feature.live());
		for (RunPhase phase : new RunPhase[] {RunPhase.BOSS, RunPhase.END}) {
			feed(at(List.of(new Puzzle("Higher Or Lower", Puzzle.State.PENDING)), phase));
			assertFalse(feature.scanDue(1_000), phase.toString());
			assertNull(feature.live(), phase.toString());
			assertTrue(feature.highlights().isEmpty(), phase.toString());
			assertTrue(feature.labels().isEmpty(), phase.toString());
		}
	}

	/** Every answer fits the width the panel has from the start, in both palettes: it never grows during the room. */
	@Test
	void theWidestAnswersFitThePreviewsWidth() {
		for (boolean cb : new boolean[] {false, true}) {
			colourblind.set(cb);
			HigherOrLowerFeature f = new HigherOrLowerFeature(new Config(), state::get,
					dev.dungeonkit.ui.HudEditorTest::vanillaWidth, UiPrefs.fixed(false, cb));
			int preview = f.preview().width();
			feed(open());
			List<Blaze> all = room(25_000, 24_000, 23_500, 100);
			f.onState(open());
			f.scan(5, 0, 70, 0, all);
			assertEquals(preview, f.live().width(), "unknown, " + cb);
			f.scan(10, 0, 70, 0, without(all, 1));
			assertEquals(preview, f.live().width(), "highest first, " + cb);
			f.scan(15, 0, 70, 0, without(all, 1, 4));
			assertTrue(f.live().rowAt(0).shownValue().endsWith(HigherOrLowerFeature.OUT_OF_ORDER));
			assertEquals(preview, f.live().width(), "out of order, " + cb);
		}
	}
}
