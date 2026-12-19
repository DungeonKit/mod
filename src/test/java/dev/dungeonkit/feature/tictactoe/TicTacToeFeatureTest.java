package dev.dungeonkit.feature.tictactoe;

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
import dev.dungeonkit.core.puzzle.tictactoe.Board;
import dev.dungeonkit.core.puzzle.tictactoe.Mark;
import dev.dungeonkit.core.puzzle.tictactoe.TicTacToeWall;
import dev.dungeonkit.core.puzzle.tictactoe.TicTacToeWall.Buttons;
import dev.dungeonkit.core.puzzle.tictactoe.TicTacToeWall.Frame;
import dev.dungeonkit.ui.Look;
import dev.dungeonkit.ui.Panel;
import dev.dungeonkit.ui.Theme;
import dev.dungeonkit.ui.UiPrefs;
import dev.dungeonkit.ui.WorldHighlight;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Optional;
import java.util.OptionalDouble;
import java.util.OptionalInt;
import java.util.Set;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicReference;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;

class TicTacToeFeatureTest {
	private static final Floor F5 = new Floor(false, 5);

	private final Config config = new Config();
	private final AtomicReference<DungeonState> state = new AtomicReference<>(DungeonState.OUTSIDE);
	private final AtomicBoolean colourblind = new AtomicBoolean();
	private final AtomicInteger measures = new AtomicInteger();
	private final TicTacToeFeature feature = new TicTacToeFeature(config, state::get, s -> {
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
		return new DungeonState(true, true, Optional.of(F5), phase, OptionalInt.of(30), OptionalInt.of(200),
				List.of(), Optional.empty(), OptionalInt.empty(), OptionalDouble.empty(), OptionalInt.empty(),
				OptionalInt.empty(), OptionalInt.of(3), puzzles, 0, false, false, false, Optional.empty(),
				Optional.empty(),
				OptionalInt.empty(), Optional.empty());
	}

	private static DungeonState open() {
		return at(List.of(new Puzzle("Tic Tac Toe", Puzzle.State.PENDING)));
	}

	private void feed(DungeonState s) {
		state.set(s);
		feature.onState(s);
	}

	/** Frames for {@code board} on a wall facing north; top left at x 10, y 70, z -20. Blank frames left out. */
	private static List<Frame> wall(String board) {
		Board b = Board.parse(board);
		List<Frame> out = new ArrayList<>();
		for (int cell = 0; cell < Board.CELLS; cell++) {
			out.add(new Frame(10 - cell % 3, 70 - cell / 3, -20, 0, -1, b.at(cell)));
		}
		return out;
	}

	private FeatureSettings settings() {
		return config.feature(TicTacToeFeature.SPEC.id()).orElseThrow();
	}

	@Test
	void specIsAPuzzleFeatureWithAHighlightOption() {
		assertEquals(Category.PUZZLES, TicTacToeFeature.SPEC.category());
		assertTrue(TicTacToeFeature.SPEC.enabledByDefault());
		assertEquals(List.of("square_highlight"), TicTacToeFeature.SPEC.options().stream().map(o -> o.key()).toList());
		assertEquals(HudStack.COLUMN, feature.defaultPosition());
	}

	@Test
	void hiddenUntilTheWallIsRead() {
		assertNull(feature.live(), "outside");
		assertFalse(feature.scanDue(1), "outside: no scan");
		feed(open());
		assertTrue(feature.scanDue(1));
		assertNull(feature.live(), "puzzle open, wall not read yet");
		feature.scan(1, List.of(), Buttons.NONE);
		assertNull(feature.live(), "no frames near the player");
	}

	@Test
	void noScanWhileThePuzzleIsNotOpen() {
		feed(at(List.of(new Puzzle("Three Weirdos", Puzzle.State.PENDING))));
		assertFalse(feature.scanDue(1));
		feed(at(List.of(new Puzzle("Tic Tac Toe", Puzzle.State.SOLVED))));
		assertFalse(feature.scanDue(1));
		feed(open());
		settings().setEnabled(false);
		assertFalse(feature.scanDue(1), "feature off");
	}

	@Test
	void scansAFewTimesASecond() {
		feed(open());
		feature.scan(100, List.of(), Buttons.NONE);
		assertFalse(feature.scanDue(100 + TicTacToeWall.RESCAN_TICKS - 1));
		assertTrue(feature.scanDue(100 + TicTacToeWall.RESCAN_TICKS));
	}

	@Test
	void playersTurnShowsTheBestSquareAndHighlightsIt() {
		feed(open());
		feature.scan(1, wall("X../.../..."), Buttons.NONE);
		Panel p = feature.live();
		assertNotNull(p);
		assertEquals("Board", p.title());
		assertEquals("Draw", p.status());
		assertEquals(Theme.TEXT_PRIMARY, p.statusColour());
		assertEquals("Play", p.rowAt(0).label());
		assertEquals("Centre", p.rowAt(0).shownValue());
		assertEquals(Theme.SUCCESS, p.rowAt(0).shownColour());
		assertEquals("Your mark", p.rowAt(1).label());
		assertEquals("O", p.rowAt(1).shownValue());

		List<WorldHighlight> h = feature.highlights();
		assertEquals(1, h.size());
		assertEquals(WorldHighlight.wallSquare(9, 69, -20, 0, -1, Theme.SUCCESS), h.get(0));
		assertSame(h, feature.highlights(), "same list until something changes");
	}

	@Test
	void botsTurnShowsUnknownAndNoHighlight() {
		feed(open());
		feature.scan(1, wall("X../.O./..."), Buttons.NONE);
		Panel p = feature.live();
		assertNotNull(p);
		assertEquals(Theme.UNKNOWN, p.status());
		assertEquals(Theme.TEXT_MUTED, p.statusColour());
		assertEquals(Theme.UNKNOWN, p.rowAt(0).shownValue());
		assertEquals(Theme.TEXT_MUTED, p.rowAt(0).shownColour());
		assertTrue(feature.highlights().isEmpty());
	}

	@Test
	void winAndLossAreColouredWithGlyphsInColourblindMode() {
		feed(open());
		feature.scan(1, wall("X.X/OO./X.."), Buttons.NONE);
		Panel p = feature.live();
		assertEquals("Right", p.rowAt(0).shownValue());
		assertEquals("Win", p.status());
		assertEquals(Theme.SUCCESS, p.statusColour());
		colourblind.set(true);
		p = feature.live();
		assertEquals(Theme.verdictPrefix(true, true) + "Win", p.status());
		assertEquals(Theme.SUCCESS_CB, p.statusColour());
		assertEquals(Theme.SUCCESS_CB, p.rowAt(0).shownColour());
		assertEquals(Theme.SUCCESS_CB, feature.highlights().get(0).outline());

		feature.scan(10, wall("XX./XO./..O"), Buttons.NONE);
		p = feature.live();
		assertEquals(Theme.verdictPrefix(false, true) + "Loss", p.status());
		assertEquals(Theme.DANGER_CB, p.statusColour());
		colourblind.set(false);
		assertEquals("Loss", feature.live().status());
		assertEquals(Theme.DANGER, feature.live().statusColour());
	}

	@Test
	void unchangedFramesDoNotRemeasure() {
		feed(open());
		feature.scan(1, wall("X../.../..."), Buttons.NONE);
		feature.live();
		List<WorldHighlight> h = feature.highlights();
		int before = measures.get();
		feature.scan(10, wall("X../.../..."), Buttons.NONE);
		feature.live();
		feature.live();
		assertEquals(before, measures.get());
		assertSame(h, feature.highlights());
	}

	@Test
	void highlightOptionOffKeepsThePanel() {
		feed(open());
		feature.scan(1, wall("X../.../..."), Buttons.NONE);
		settings().options().set("square_highlight", false);
		assertTrue(feature.highlights().isEmpty());
		assertNotNull(feature.live());
	}

	@Test
	void featureOffDrawsNothingInTheWorld() {
		feed(open());
		feature.scan(1, wall("X../.../..."), Buttons.NONE);
		settings().setEnabled(false);
		assertTrue(feature.highlights().isEmpty());
	}

	@Test
	void solvedOrLeavingForgetsTheWall() {
		feed(open());
		feature.scan(1, wall("X../.../..."), Buttons.NONE);
		assertNotNull(feature.live());
		feed(at(List.of(new Puzzle("Tic Tac Toe", Puzzle.State.SOLVED))));
		assertNull(feature.live());
		assertTrue(feature.highlights().isEmpty());

		feed(open());
		assertNull(feature.live(), "a reopened puzzle starts unread");
		feature.scan(20, wall("X../.../..."), Buttons.NONE);
		assertNotNull(feature.live());
		feed(DungeonState.OUTSIDE);
		assertNull(feature.live());
		assertTrue(feature.highlights().isEmpty());
	}

	@Test
	void walkingAwayHidesThePanel() {
		feed(open());
		feature.scan(1, wall("X../.../..."), Buttons.NONE);
		feature.scan(10, List.of(), Buttons.NONE);
		assertNull(feature.live());
		assertTrue(feature.highlights().isEmpty());
	}

	@Test
	void unreadableWallIsTreatedAsNoWall() {
		feed(open());
		List<Frame> frames = new ArrayList<>(wall("X../.../..."));
		frames.set(4, new Frame(9, 69, -20, 0, -1, null)); // the centre map isn't loaded yet
		feature.scan(1, frames, Buttons.NONE);
		assertNull(feature.live());
	}

	@Test
	void previewIsTheCornerOpening() {
		Panel p = feature.preview();
		assertEquals("Board", p.title());
		assertEquals("Draw", p.status());
		assertEquals("Centre", p.rowAt(0).shownValue());
		assertEquals("O", p.rowAt(1).shownValue());
		assertNull(feature.live(), "preview never leaks into live");
		colourblind.set(true);
		assertEquals(Theme.SUCCESS_CB, feature.preview().rowAt(0).shownColour());
	}

	@Test
	void finishedGameShowsUnknown() {
		feed(open());
		feature.scan(1, wall("XXX/O../O.."), Buttons.NONE);
		assertEquals(Theme.UNKNOWN, feature.live().status());
		assertEquals(Theme.UNKNOWN, feature.live().rowAt(0).shownValue());
		assertTrue(feature.highlights().isEmpty());
	}

	/** Only the bot's mark hangs there; the other squares are buttons. */
	@Test
	void theFirstMoveIsShown() {
		feed(open());
		feature.scan(1, List.of(new Frame(9, 69, -20, 0, -1, Mark.X)),
				(x, y, z, dx, dz) -> z == -20 && dz == -1 && x >= 8 && x <= 10 && y >= 68 && y <= 70 && !(x == 9 && y == 69));
		assertEquals("Top left", feature.live().rowAt(0).shownValue());
		assertEquals(List.of(WorldHighlight.wallSquare(10, 70, -20, 0, -1, Theme.SUCCESS)), feature.highlights());
	}

	/** The tab row of a puzzle nobody solved stays pending all through the boss. */
	@Test
	void theBossAndTheScoreScreenEndIt() {
		List<Puzzle> pending = List.of(new Puzzle("Tic Tac Toe", Puzzle.State.PENDING));
		for (RunPhase phase : List.of(RunPhase.BOSS, RunPhase.END)) {
			feed(open());
			feature.scan(1, wall("X../.../..."), Buttons.NONE);
			assertNotNull(feature.live());
			feed(at(pending, phase));
			assertNull(feature.live(), phase.name());
			assertTrue(feature.highlights().isEmpty(), phase.name());
			assertFalse(feature.scanDue(100), phase.name());
		}
	}

	/** The answer changes every other second there; the panel and those beside it stand still. */
	@ParameterizedTest
	@MethodSource("dev.dungeonkit.ui.Looks#themes")
	void asWideForEveryAnswer(Look look) {
		Look.use(look);
		feed(open());
		Set<String> answers = new HashSet<>();
		Set<Integer> widths = new HashSet<>();
		widths.add(feature.preview().width());
		for (String board : List.of("X../.../...", "X../.O./..X", "X.X/OO./X..", ".../.X./...", ".../OO./XX.", "X../.O./...", "XX./OO./X..",
				"X.O/.X./...", ".../.OX/..X")) {
			feature.scan(1, wall(board), Buttons.NONE);
			answers.add(feature.live().rowAt(0).shownValue());
			widths.add(feature.live().width());
			livePanelStartsAnew();
		}
		assertTrue(answers.size() >= 4, answers.toString());
		assertEquals(1, widths.size(), widths.toString());
	}

	/** Away and back: the width is worked out again. */
	private void livePanelStartsAnew() {
		feature.scan(2, List.of(), Buttons.NONE);
		assertNull(feature.live());
	}

	@AfterEach
	void defaultLook() {
		Look.use(Look.CRYPTLIGHT);
	}
}
