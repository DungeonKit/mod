package dev.dungeonkit.feature.creeper;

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
import dev.dungeonkit.core.puzzle.creeper.CreeperBeam;
import dev.dungeonkit.core.puzzle.creeper.CreeperBeam.Lantern;
import dev.dungeonkit.ui.Panel;
import dev.dungeonkit.ui.Theme;
import dev.dungeonkit.ui.UiPrefs;
import dev.dungeonkit.ui.WorldHighlight;
import dev.dungeonkit.ui.WorldLabel;
import dev.dungeonkit.ui.WorldLine;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Optional;
import java.util.OptionalDouble;
import java.util.OptionalInt;
import java.util.Set;
import java.util.concurrent.atomic.AtomicReference;
import org.junit.jupiter.api.Test;

/** Room geometry {@code # synthetic}: creeper feet at 0.5, 70, 0.5; four pairs. */
class CreeperBeamFeatureTest {
	private static final Floor F3 = new Floor(false, 3);

	private boolean colourblind;
	private final Config config = new Config();
	private final AtomicReference<DungeonState> state = new AtomicReference<>(DungeonState.OUTSIDE);
	private final CreeperBeamFeature feature = new CreeperBeamFeature(config, state::get, s -> s.length() * 6,
			new UiPrefs() {
				@Override
				public boolean reduceMotion() {
					return false;
				}

				@Override
				public boolean colourblind() {
					return colourblind;
				}
			});

	private static DungeonState at(List<Puzzle> puzzles) {
		return at(RunPhase.CLEARING, puzzles);
	}

	private static DungeonState at(RunPhase phase, List<Puzzle> puzzles) {
		return new DungeonState(true, true, Optional.of(F3), phase, OptionalInt.of(30), OptionalInt.of(200),
				List.of(), Optional.empty(), OptionalInt.empty(), OptionalDouble.empty(), OptionalInt.empty(),
				OptionalInt.empty(), OptionalInt.of(3), puzzles, 0, false, false, false, Optional.empty(),
				Optional.empty(),
				OptionalInt.empty(), Optional.empty());
	}

	private static DungeonState open() {
		return at(List.of(new Puzzle("Creeper Beams", Puzzle.State.PENDING)));
	}

	private void feed(DungeonState s) {
		state.set(s);
		feature.onState(s);
	}

	private static List<Lantern> room() {
		return List.of(new Lantern(-12, 70, 0), new Lantern(12, 70, 0), new Lantern(0, 71, -12),
				new Lantern(0, 70, 12), new Lantern(-9, 68, -9), new Lantern(9, 72, 9), new Lantern(0, 64, 0),
				new Lantern(0, 79, 0));
	}

	private void scan(long tick, double px, List<Lantern> lanterns) {
		feature.scan(tick, px, 70, 0.5, true, 0.5, 70, 0.5, lanterns);
	}

	private FeatureSettings settings() {
		return config.feature(CreeperBeamFeature.SPEC.id()).orElseThrow();
	}

	@Test
	void specIsAPuzzleFeatureWithLineAndNumberOptions() {
		assertEquals(Category.PUZZLES, CreeperBeamFeature.SPEC.category());
		assertTrue(CreeperBeamFeature.SPEC.enabledByDefault());
		assertEquals(List.of("pair_lines", "pair_numbers"),
				CreeperBeamFeature.SPEC.options().stream().map(o -> o.key()).toList());
		assertEquals(HudStack.COLUMN, feature.defaultPosition());
	}

	@Test
	void hiddenOutsideThePuzzle_noScan() {
		assertNull(feature.live());
		assertFalse(feature.scanDue(1));
		feed(at(List.of(new Puzzle("Creeper Beams", Puzzle.State.SOLVED))));
		assertFalse(feature.scanDue(1));
		feed(open());
		settings().setEnabled(false);
		assertFalse(feature.scanDue(1));
		assertNull(feature.live());
	}

	@Test
	void scansTwiceASecond() {
		feed(open());
		assertTrue(feature.scanDue(1));
		scan(100, 0, room());
		assertFalse(feature.scanDue(100 + CreeperBeam.RESCAN_TICKS - 1));
		assertTrue(feature.scanDue(100 + CreeperBeam.RESCAN_TICKS));
	}

	/** The tab row is pending from the moment the room is found until it is solved: no panel of dashes elsewhere. */
	@Test
	void upOnlyWhileTheCreeperIsInRange() {
		feed(open());
		assertNull(feature.live(), "puzzle open, creeper not looked for yet");
		feature.scan(1, 0, 70, 0, false, 0, 0, 0, List.of());
		assertNull(feature.live(), "no creeper in range");
		scan(11, 0, List.of());
		Panel p = feature.live();
		assertNotNull(p, "the creeper is there, its lanterns not yet");
		assertEquals("Creeper", p.title());
		assertEquals(Theme.UNKNOWN, p.status());
		assertEquals(Theme.TEXT_MUTED, p.statusColour());
		assertEquals(Theme.UNKNOWN, p.rowAt(0).shownValue());
		assertTrue(feature.highlights().isEmpty());
		assertTrue(feature.lines().isEmpty());
		assertTrue(feature.labels().isEmpty());
		scan(21, 0, room());
		assertEquals("0/4", feature.live().status());
		feature.scan(31, 0, 70, 0, false, 0, 0, 0, List.of());
		assertNull(feature.live(), "walked out of range");
		assertTrue(feature.highlights().isEmpty());
		scan(41, 0, room());
		assertEquals("0/4", feature.live().status(), "back in range, the same room");
	}

	@Test
	void pairsAreOutlinedJoinedAndNumbered() {
		feed(open());
		scan(1, 11, room());
		Panel p = feature.live();
		assertEquals("0/4", p.status());
		assertEquals(Theme.TEXT_PRIMARY, p.statusColour());
		assertEquals("Nearest", p.rowAt(0).label());
		assertEquals("Left", p.rowAt(1).label());
		assertEquals("4", p.rowAt(1).shownValue());

		List<WorldHighlight> h = feature.highlights();
		assertEquals(8, h.size());
		assertSame(h, feature.highlights(), "cached until something changes");
		Set<Integer> colours = new HashSet<>();
		for (int i = 0; i < h.size(); i += 2) {
			assertEquals(h.get(i).outline(), h.get(i + 1).outline(), "both lanterns of a pair share a colour");
			assertTrue(h.get(i).filled());
			colours.add(h.get(i).outline());
		}
		assertEquals(4, colours.size(), "a colour per pair");

		List<WorldLine> lines = feature.lines();
		assertEquals(4, lines.size());
		assertSame(lines, feature.lines());

		List<WorldLabel> labels = feature.labels();
		assertEquals(8, labels.size());
		List<String> texts = new ArrayList<>();
		for (WorldLabel l : labels) texts.add(l.text());
		assertEquals(List.of("1", "1", "2", "2", "3", "3", "4", "4"), texts);
	}

	@Test
	void nearestPairIsNamedWithItsColourDot() {
		feed(open());
		scan(1, 11.5, room()); // next to the east lantern (12, 70, 0): east-west is pair 1
		Panel.Row r = feature.live().rowAt(0);
		assertEquals("Pair 1", r.shownValue());
		assertEquals(Theme.series(1), r.dot());
	}

	@Test
	void solvedPairDisappears_counterMoves_numbersStay() {
		feed(open());
		scan(1, 0, room());
		List<Lantern> left = new ArrayList<>(room());
		left.remove(new Lantern(-12, 70, 0));
		left.remove(new Lantern(12, 70, 0));
		scan(20, 0, left);
		Panel p = feature.live();
		assertEquals("1/4", p.status());
		assertEquals("3", p.rowAt(1).shownValue());
		assertEquals(6, feature.highlights().size());
		assertEquals("2", feature.labels().get(0).text(), "pair 2 keeps its number");
	}

	@Test
	void optionsTurnOffLinesAndNumbers_boxesStay() {
		feed(open());
		scan(1, 0, room());
		settings().options().set("pair_lines", false);
		settings().options().set("pair_numbers", false);
		assertTrue(feature.lines().isEmpty());
		assertTrue(feature.labels().isEmpty());
		assertEquals(8, feature.highlights().size());
	}

	@Test
	void leavingThePuzzleForgetsTheRoom() {
		feed(open());
		scan(1, 0, room());
		feed(at(List.of(new Puzzle("Creeper Beams", Puzzle.State.SOLVED))));
		assertNull(feature.live());
		assertTrue(feature.highlights().isEmpty());
		feed(open());
		assertNull(feature.live(), "a new room waits for its creeper");
		scan(2, 0, List.of());
		assertEquals(Theme.UNKNOWN, feature.live().status(), "a new room starts unknown");
	}

	@Test
	void labelSitsInFrontOfTheLanternTowardItsPartner() {
		WorldLabel l = CreeperBeamFeature.label(new Lantern(-12, 70, 0), new Lantern(12, 70, 0), 3);
		assertEquals(-11.5 + CreeperBeamFeature.LABEL_OUT, l.x(), 1e-9);
		assertEquals(70.5, l.y(), 1e-9);
		assertEquals(0.5, l.z(), 1e-9);
		assertEquals(Theme.series(3), l.colour());
	}

	@Test
	void previewShowsTwoOfFourDone() {
		Panel p = feature.preview();
		assertEquals("Creeper", p.title());
		assertEquals("2/4", p.status());
		assertEquals("Pair 3", p.rowAt(0).shownValue());
		assertEquals("2", p.rowAt(1).shownValue());
	}

	@Test
	void missingTabRowHidesButKeepsTheRoom() {
		feed(open());
		scan(1, 0, room());
		List<Lantern> left = new ArrayList<>(room());
		left.remove(new Lantern(-12, 70, 0));
		left.remove(new Lantern(12, 70, 0));
		scan(20, 0, left);
		feed(at(List.of())); // a tab list read halfway through an update
		assertNull(feature.live());
		assertTrue(feature.highlights().isEmpty());
		assertFalse(feature.scanDue(40));
		feed(open());
		assertEquals("1/4", feature.live().status());
		assertEquals("2", feature.labels().get(0).text());
	}

	@Test
	void leavingTheDungeonForgetsTheRoomAndItsScan() {
		feed(open());
		feature.lanternScan().full(1, 0, 70, 0, room());
		scan(1, 0, room());
		feed(DungeonState.OUTSIDE);
		assertTrue(feature.lanternScan().watched().isEmpty());
		feed(open());
		assertNull(feature.live());
		scan(2, 0, List.of());
		assertEquals(Theme.UNKNOWN, feature.live().status());
	}

	/** The party left it unsolved: the tab list keeps it open, but there is no way back. */
	@Test
	void theBossEndsAPuzzleLeftOpen() {
		for (RunPhase phase : List.of(RunPhase.BOSS, RunPhase.END)) {
			feed(open());
			scan(1, 0, room());
			assertNotNull(feature.live());
			feed(at(phase, open().puzzles()));
			assertNull(feature.live(), phase + "");
			assertTrue(feature.highlights().isEmpty());
			assertFalse(feature.scanDue(1_000));
		}
	}

	@Test
	void creeperOutOfRangeForcesAFullScanOnReturn() {
		feed(open());
		feature.lanternScan().full(1, 0, 70, 0, room());
		feature.scan(11, 0, 70, 0, false, 0, 0, 0, List.of());
		assertTrue(feature.lanternScan().watched().isEmpty());
	}

	@Test
	void colourblindModeAlwaysShowsNumbers() {
		feed(open());
		scan(1, 0, room());
		settings().options().set("pair_numbers", false);
		assertTrue(feature.labels().isEmpty());
		colourblind = true;
		assertEquals(8, feature.labels().size());
	}

	@Test
	void allDoneReadsNone_notUnknown() {
		feed(open());
		scan(1, 0, room());
		scan(11, 0, List.of());
		Panel p = feature.live();
		assertEquals("4/4", p.status());
		assertEquals("None", p.rowAt(0).shownValue());
		assertEquals("0", p.rowAt(1).shownValue());
	}

	@Test
	void diagonalLabelClearsTheBlockAsFarAsAStraightOne() {
		WorldLabel l = CreeperBeamFeature.label(new Lantern(-9, 70, -9), new Lantern(9, 70, 9), 1);
		assertEquals(-8.5 + CreeperBeamFeature.LABEL_OUT, l.x(), 1e-9);
		assertEquals(-8.5 + CreeperBeamFeature.LABEL_OUT, l.z(), 1e-9);
	}

	@Test
	void labelUnderACeilingLanternHangsBelowIt() {
		// The anchor is the text's bottom, so the whole line has to fit under the block.
		WorldLabel l = CreeperBeamFeature.label(new Lantern(0, 79, 0), new Lantern(0, 64, 0), 1);
		assertTrue(l.y() + WorldLabel.MAX_HEIGHT < 79, "top of the text at " + (l.y() + WorldLabel.MAX_HEIGHT));
	}
}
