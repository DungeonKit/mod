package dev.dungeonkit.feature.puzzles;

import static dev.dungeonkit.core.puzzle.PuzzleStatusTest.state;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import dev.dungeonkit.core.config.Config;
import dev.dungeonkit.core.dungeon.DungeonState;
import dev.dungeonkit.core.dungeon.RunPhase;
import dev.dungeonkit.core.model.Floor;
import dev.dungeonkit.core.model.Puzzle;
import dev.dungeonkit.core.model.Puzzle.State;
import dev.dungeonkit.ui.Panel;
import dev.dungeonkit.ui.Theme;
import dev.dungeonkit.ui.UiPrefs;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicLong;
import java.util.concurrent.atomic.AtomicReference;
import org.junit.jupiter.api.Test;

class PuzzleStatusFeatureTest {
	private static final Floor F7 = new Floor(false, 7);
	private static final Puzzle MAZE_DONE = new Puzzle("Teleport Maze", State.SOLVED);
	private static final Puzzle QUIZ_FAILED = new Puzzle("Quiz", State.FAILED);
	private static final Puzzle QUIZ_OPEN = new Puzzle("Quiz", State.PENDING);
	private static final Puzzle HIDDEN = new Puzzle("???", State.PENDING);

	private final Config config = new Config();
	private final AtomicInteger measures = new AtomicInteger();
	private final AtomicLong clock = new AtomicLong(1_000);
	private final AtomicReference<DungeonState> state = new AtomicReference<>(DungeonState.OUTSIDE);
	private final PuzzleStatusFeature feature = feature(false);

	private PuzzleStatusFeature feature(boolean colourblind) {
		return new PuzzleStatusFeature(colourblind ? new Config() : config, state::get, s -> {
			measures.incrementAndGet();
			return s.length() * 6;
		}, UiPrefs.fixed(false, colourblind), clock::get);
	}

	private void clearing(Integer count, Puzzle... puzzles) {
		state.set(state(F7, RunPhase.CLEARING, count, puzzles));
	}

	private static List<String> rows(Panel p) {
		List<String> out = new ArrayList<>();
		for (int i = 0; i < p.rowCount(); i++) out.add(p.rowAt(i).label() + " " + p.rowAt(i).shownValue());
		return out;
	}

	@Test
	void oneRowPerPuzzleInTheTabListsOrder() {
		clearing(3, QUIZ_OPEN, MAZE_DONE, HIDDEN);
		Panel p = feature.live();
		assertEquals("Puzzles", p.title());
		assertEquals("1/3", p.status());
		assertEquals(Theme.TEXT_PRIMARY, p.statusColour());
		assertEquals(List.of("Quiz ✦", "Teleport Maze ✔", "1 not found ✦"), rows(p));
		assertEquals(Theme.TEXT_PRIMARY, p.rowAt(0).shownColour());
		assertEquals(Theme.TEXT_SECONDARY, p.rowAt(0).labelColour());
		assertEquals(Theme.SUCCESS, p.rowAt(1).shownColour());
		assertEquals(Theme.TEXT_MUTED, p.rowAt(1).labelColour(), "done: stands back");
	}

	@Test
	void aFailedOneTurnsTheHeaderIntoItsCost() {
		clearing(2, QUIZ_FAILED, MAZE_DONE);
		Panel p = feature.live();
		assertEquals("-10", p.status());
		assertEquals(Theme.DANGER, p.statusColour());
		assertEquals("Quiz ✖", rows(p).get(0));
		assertEquals(Theme.DANGER, p.rowAt(0).shownColour());
		clearing(2, QUIZ_OPEN, MAZE_DONE);
		assertEquals("1/2", feature.live().status(), "reset");
	}

	@Test
	void thePanelGrowsWithTheClock() {
		clearing(1, QUIZ_OPEN);
		int one = feature.live().height();
		clearing(2, QUIZ_OPEN, MAZE_DONE);
		assertEquals(one, feature.live().height());
		clock.addAndGet(Theme.MOTION_MOVE_MS);
		assertEquals(one + Theme.LINE_HEIGHT + Theme.ROW_GAP, feature.live().height());
	}

	@Test
	void severalNobodyHasFoundShareARow() {
		clearing(3, HIDDEN, QUIZ_OPEN, HIDDEN);
		assertEquals(List.of("Quiz ✦", "2 not found ✦"), rows(feature.live()));
	}

	@Test
	void onesTheTabOnlyCountsAreUnknownNotOpen() {
		clearing(4, MAZE_DONE, QUIZ_OPEN);
		Panel p = feature.live();
		assertEquals(List.of("Teleport Maze ✔", "Quiz ✦", "2 not listed —"), rows(p));
		assertEquals(Theme.TEXT_MUTED, p.rowAt(2).shownColour());
		assertEquals("1/4", p.status());
	}

	@Test
	void unknownIsADashAndNoRows() {
		clearing(null);
		Panel p = feature.live();
		assertEquals(Theme.UNKNOWN, p.status());
		assertEquals(Theme.TEXT_MUTED, p.statusColour());
		assertEquals(0, p.rowCount());
	}

	@Test
	void hiddenWhenAllAreDoneAndOutsideClearing() {
		assertNull(feature.live(), "outside");
		clearing(1, QUIZ_OPEN);
		assertNotNull(feature.live());
		clearing(1, new Puzzle("Quiz", State.SOLVED));
		assertNull(feature.live(), "all done");
		state.set(state(F7, RunPhase.BOSS, 1, QUIZ_FAILED));
		assertNull(feature.live(), "boss");
		state.set(null);
		assertNull(feature.live());
	}

	@Test
	void colourblindModeSwapsTheColoursAndKeepsTheSymbolsAndTheWidth() {
		clearing(2, QUIZ_FAILED, MAZE_DONE);
		Panel p = feature(true).live();
		assertEquals(List.of("Quiz ✖", "Teleport Maze ✔"), rows(p));
		assertEquals(Theme.DANGER_CB, p.statusColour());
		assertEquals(Theme.DANGER_CB, p.rowAt(0).shownColour());
		assertEquals(Theme.SUCCESS_CB, p.rowAt(1).shownColour());
		assertEquals(feature.live().width(), p.width());
	}

	@Test
	void solvingOneMovesNothingAndTheNextRunStartsNarrow() {
		clearing(1, QUIZ_OPEN);
		int narrow = feature.live().width();
		clearing(2, MAZE_DONE, QUIZ_OPEN);
		int wide = feature.live().width();
		assertTrue(wide > narrow);
		clearing(2, MAZE_DONE, QUIZ_FAILED);
		assertEquals(wide, feature.live().width());
		state.set(DungeonState.OUTSIDE);
		assertNull(feature.live());
		clearing(1, QUIZ_OPEN);
		assertEquals(narrow, feature.live().width());
	}

	@Test
	void theSamePuzzlesInANewStateMeasureNothing() {
		clearing(3, QUIZ_OPEN, MAZE_DONE, HIDDEN);
		feature.live();
		int before = measures.get();
		for (int i = 0; i < 100; i++) {
			clearing(3, QUIZ_OPEN, MAZE_DONE, HIDDEN);
			feature.live();
		}
		assertEquals(before, measures.get());
	}

	@Test
	void thePreviewHasOneOfEachAndIsNotTheLivePanel() {
		clearing(1, QUIZ_OPEN);
		feature.live();
		Panel p = feature.preview();
		assertEquals(List.of("Three Weirdos ✔", "Quiz ✖", "Higher Or Lower ✦", "1 not found ✦"), rows(p));
		assertEquals("-10", p.status());
		assertTrue(p.width() > 0 && p.height() > 0, "laid out");
		assertEquals(List.of("Quiz ✦"), rows(feature.live()));
	}

	@Test
	void bothPanelsFollowThePalette() {
		boolean[] colourblind = {false};
		PuzzleStatusFeature f = new PuzzleStatusFeature(new Config(), state::get, String::length, new UiPrefs() {
			@Override
			public boolean reduceMotion() {
				return false;
			}

			@Override
			public boolean colourblind() {
				return colourblind[0];
			}
		}, () -> 0L);
		clearing(1, QUIZ_FAILED);
		assertEquals(Theme.DANGER, f.preview().statusColour());
		assertEquals(Theme.DANGER, f.live().statusColour());
		colourblind[0] = true;
		assertEquals(Theme.DANGER_CB, f.preview().statusColour());
		assertEquals(Theme.DANGER_CB, f.live().statusColour());
	}

	@Test
	void offUntilItIsTurnedOn() {
		assertFalse(feature.enabled(), "the default column has no room for it at GUI scale 4");
		config.feature(PuzzleStatusFeature.SPEC.id()).orElseThrow().setEnabled(true);
		assertTrue(feature.enabled());
	}
}
