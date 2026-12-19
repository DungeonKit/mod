package dev.dungeonkit.feature.splits;

import static dev.dungeonkit.core.splits.SplitStates.F7;
import static dev.dungeonkit.core.splits.SplitStates.M3;
import static dev.dungeonkit.core.splits.SplitStates.M7;
import static dev.dungeonkit.core.splits.SplitStates.at;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import dev.dungeonkit.core.config.Config;
import dev.dungeonkit.core.dungeon.DungeonState;
import dev.dungeonkit.core.dungeon.DungeonTracker;
import dev.dungeonkit.core.dungeon.RunPhase;
import dev.dungeonkit.core.hud.HudStack;
import dev.dungeonkit.core.parse.ScoreboardParser;
import dev.dungeonkit.core.splits.Split;
import dev.dungeonkit.core.splits.SplitBests;
import dev.dungeonkit.core.splits.SplitStates;
import dev.dungeonkit.core.splits.SplitTable;
import dev.dungeonkit.core.splits.SplitTimes;
import dev.dungeonkit.ui.Panel;
import dev.dungeonkit.ui.Theme;
import dev.dungeonkit.ui.Toasts;
import dev.dungeonkit.ui.UiPrefs;
import dev.dungeonkit.ui.hud.HudElement;
import java.util.List;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicLong;
import java.util.function.ToIntFunction;
import java.util.stream.IntStream;
import org.junit.jupiter.api.Test;

class RunSplitsTest {
	private static final ToIntFunction<String> WIDTH = s -> s.length() * 6;
	private static final int OPEN = 0, CLEARED = 1, BOSS = 2, STORM = 3, GOLDOR = 4, NECRON = 5, END = 6;

	private final Config config = new Config();
	private final SplitBests bests = new SplitBests();
	private final AtomicInteger saves = new AtomicInteger();
	private final AtomicBoolean saveWorks = new AtomicBoolean(true);
	private final AtomicBoolean colourblind = new AtomicBoolean();
	private final Toasts toasts = new Toasts(UiPrefs.fixed(true, false));
	private final AtomicInteger measures = new AtomicInteger();
	private final AtomicLong clock = new AtomicLong(1_000);

	private RunSplits splits() {
		return splits(config);
	}

	private RunSplits splits(Config config) {
		UiPrefs prefs = new UiPrefs() {
			@Override
			public boolean reduceMotion() {
				return true;
			}

			@Override
			public boolean colourblind() {
				return colourblind.get();
			}
		};
		return new RunSplits(config, bests, this::save, toasts, clock::get, s -> {
			measures.incrementAndGet();
			return WIDTH.applyAsInt(s);
		}, prefs);
	}

	private boolean save() {
		saves.incrementAndGet();
		return saveWorks.get();
	}

	private void pastTheTable() {
		clock.addAndGet(RunSplits.TABLE_MS);
	}

	private RunSplits withoutTable() {
		Config c = new Config();
		RunSplits r = splits(c);
		c.feature(RunSplits.SPEC.id()).orElseThrow().options().set(RunSplits.TABLE_KEY, false);
		return r;
	}

	private static void feed(RunSplits r, List<DungeonState> states) {
		for (DungeonState s : states) r.onState(s);
	}

	@Test
	void hiddenOutsideADungeon() {
		RunSplits r = splits();
		assertNull(r.live());
		r.onState(DungeonState.OUTSIDE);
		assertNull(r.live());
	}

	@Test
	void unknownSplitsShowMutedDashAndNoDelta() {
		RunSplits r = splits();
		r.onState(at(F7, RunPhase.BOSS, 250, true, true));
		Panel p = r.live();
		assertEquals("Splits", p.title());
		assertEquals("F7", p.status());
		assertEquals(7, p.rowCount());
		for (int i = 0; i < 7; i++) {
			assertEquals(Theme.UNKNOWN, p.rowAt(i).shownValue());
			assertEquals(Theme.TEXT_MUTED, p.rowAt(i).shownColour());
			assertNull(p.rowAt(i).note());
		}
		assertEquals("Blood opened", p.rowAt(OPEN).label());
		assertEquals("End", p.rowAt(END).label());
	}

	@Test
	void firstRunHasTimesButNoDeltasAndSetsBests() {
		RunSplits r = splits();
		feed(r, SplitStates.run(F7, 61, 150, 212, 400));
		pastTheTable();
		Panel p = r.live();
		assertEquals("1:01", p.rowAt(OPEN).shownValue());
		assertEquals("6:40", p.rowAt(END).shownValue());
		assertNull(p.rowAt(END).note(), "no PB before the first run, so nothing to compare");
		assertEquals(1, saves.get());
		assertEquals(400_000, bests.of(F7).get(Split.END));
		assertEquals(1, toasts.visible().size() + toasts.waitingCount());
		assertEquals(RunSplits.PB_TOAST, toasts.visible().get(0).title());
		assertEquals("F7 in 6:40", toasts.visible().get(0).body());
		assertEquals(Theme.GOLD, toasts.visible().get(0).colour(), "a personal best is earned");
		assertEquals(dev.dungeonkit.ui.Sigil.SEAL, toasts.visible().get(0).sigil());
	}

	/** Gold is earned: the panel and its table are gold after a run with a new best, and only for that run. */
	@Test
	void aPersonalBestTurnsThePanelGoldUntilTheNextRun() {
		RunSplits r = splits();
		List<DungeonState> first = SplitStates.run(F7, 61, 150, 212, 400);
		feed(r, first.subList(0, first.size() - 1));
		assertFalse(r.live().gold(), "nothing earned yet");
		r.onState(first.getLast());
		assertTrue(r.live().gold(), "the table");
		assertTrue(r.usual().gold());
		assertTrue(r.narrow().gold());
		pastTheTable();
		assertTrue(r.live().gold(), "the panel");
		feed(r, SplitStates.run(F7, 58, 152, 220, 410));
		assertFalse(r.live().gold(), "a slower run, its blood split was a best but the run wasn't");
		pastTheTable();
		assertFalse(r.live().gold());
	}

	@Test
	void secondRunComparesAgainstBestsFromBeforeIt() {
		RunSplits r = splits();
		feed(r, SplitStates.run(F7, 61, 150, 212, 400));
		feed(r, SplitStates.run(F7, 58, 152, 220, 390));
		pastTheTable();
		Panel p = r.live();
		assertEquals("-3", p.rowAt(OPEN).note());
		assertEquals(Theme.SUCCESS, p.rowAt(OPEN).noteColour());
		assertEquals("+2", p.rowAt(CLEARED).note());
		assertEquals(Theme.WARNING, p.rowAt(CLEARED).noteColour());
		assertEquals("+8", p.rowAt(BOSS).note());
		assertEquals(Theme.DANGER, p.rowAt(BOSS).noteColour());
		assertEquals("-10", p.rowAt(END).note(), "against the old best, not the one this run just set");
		assertEquals(390_000, bests.of(F7).get(Split.END));
		assertEquals(150_000, bests.of(F7).get(Split.BLOOD_CLEARED), "slower split keeps its best");
		assertEquals(2, saves.get());
	}

	/** What "Last run" reads at the score screen: this run against the bests from before it, also without the table. */
	@Test
	void theFinishedTableIsTheRunAgainstTheOldBestsUntilTheNextRun() {
		RunSplits r = withoutTable();
		List<DungeonState> first = SplitStates.run(F7, 61, 150, 212, 400);
		feed(r, first.subList(0, 6));
		assertNull(r.finishedTable(), "not before the score screen");
		feed(r, first.subList(6, 7));
		assertNotNull(r.finishedTable());
		List<DungeonState> second = SplitStates.run(F7, 58, 152, 220, 390);
		feed(r, second.subList(0, 3));
		assertNull(r.finishedTable(), "the next run has begun");
		feed(r, second.subList(3, 7));
		SplitTable t = r.finishedTable();
		assertEquals(-10_000, t.rows().get(END).delta().getAsLong());
		assertEquals(Split.BOSS, t.loss().orElseThrow().split());
		r.onState(DungeonState.OUTSIDE);
		assertNull(r.finishedTable(), "nothing is followed outside");
	}

	@Test
	void colourblindDeltasUseBlueOrangeAndGlyphs() {
		RunSplits r = splits();
		feed(r, SplitStates.run(F7, 61, 150, 212, 400));
		feed(r, SplitStates.run(F7, 58, 152, 220, 390));
		colourblind.set(true);
		pastTheTable();
		Panel p = r.live();
		assertEquals(Theme.GLYPH_GOOD + " -3", p.rowAt(OPEN).note());
		assertEquals(Theme.SUCCESS_CB, p.rowAt(OPEN).noteColour());
		assertEquals(Theme.GLYPH_BAD + " +8", p.rowAt(BOSS).note());
		assertEquals(Theme.DANGER_CB, p.rowAt(BOSS).noteColour());
	}

	/** Small form: the floor until a split has a delta, then the last split's delta in its colour, also colourblind. */
	@Test
	void theSmallFormNamesTheLastSplitsDelta() {
		RunSplits r = withoutTable();
		feed(r, SplitStates.run(F7, 61, 150, 212, 400));
		List<DungeonState> second = SplitStates.run(F7, 58, 152, 220, 390);
		feed(r, second.subList(0, 3));
		Panel p = r.live();
		assertNull(p.smallValue(), "before the first split it says the floor");
		assertEquals("F7", new dev.dungeonkit.ui.hud.SmallForms().of("run_splits", p).status());
		r.onState(second.get(3));
		p = r.live();
		assertEquals("-3", p.smallValue());
		assertEquals(Theme.SUCCESS, p.smallColour());
		r.onState(second.get(4));
		p = r.live();
		assertEquals("+2", p.smallValue(), "the last split, not the best one");
		assertEquals(Theme.delta(2_000, false), p.smallColour());
		colourblind.set(true);
		r.onState(second.get(5));
		p = r.live();
		assertEquals(Theme.GLYPH_BAD + " +8", p.smallValue());
		assertEquals(Theme.DANGER_CB, p.smallColour());
		dev.dungeonkit.ui.Panel small = new dev.dungeonkit.ui.hud.SmallForms().of("run_splits", p);
		assertEquals("Splits", small.title());
		assertEquals(Theme.GLYPH_BAD + " +8", small.status());
	}

	/** A first run has no bests, so no delta: the small form says the floor all through. */
	@Test
	void aFirstRunsSmallFormSaysTheFloor() {
		RunSplits r = withoutTable();
		feed(r, SplitStates.run(F7, 61, 150, 212, 400).subList(0, 6));
		assertNull(r.live().smallValue());
	}

	@Test
	void slowerRunSavesNothingAndNoToast() {
		RunSplits r = splits();
		feed(r, SplitStates.run(F7, 61, 150, 212, 400));
		toasts.clear();
		feed(r, SplitStates.run(F7, 70, 160, 230, 450));
		assertEquals(1, saves.get());
		assertEquals(0, toasts.visible().size() + toasts.waitingCount());
	}

	@Test
	void leavingMidRunNeverWritesBests() {
		RunSplits r = splits();
		feed(r, SplitStates.run(F7, 61, 150, 212, 400).subList(0, 6));
		r.onState(DungeonState.OUTSIDE);
		assertNull(r.live());
		assertEquals(0, saves.get());
		assertTrue(bests.of(F7).isEmpty());
	}

	@Test
	void reconnectedRunNeverWritesBests() {
		RunSplits r = splits();
		r.onState(at(F7, RunPhase.CLEARING, 180, true, false));
		r.onState(at(F7, RunPhase.CLEARING, 190, true, true));
		r.onState(at(F7, RunPhase.BOSS, 250, true, true));
		r.onState(at(F7, RunPhase.END, 500, true, true));
		pastTheTable();
		assertEquals(Theme.UNKNOWN, r.live().rowAt(OPEN).shownValue());
		assertEquals("8:20", r.live().rowAt(END).shownValue());
		assertEquals(0, saves.get());
		assertTrue(bests.of(F7).isEmpty());
	}

	@Test
	void turnedOffRecordsNothing() {
		RunSplits r = splits();
		config.feature(RunSplits.SPEC.id()).orElseThrow().setEnabled(false);
		feed(r, SplitStates.run(F7, 61, 150, 212, 400));
		assertTrue(bests.of(F7).isEmpty());
		assertNull(r.live());
	}

	@Test
	void unchangedFramesMeasureNothing() {
		RunSplits r = splits();
		feed(r, SplitStates.run(F7, 61, 150, 212, 400).subList(0, 4));
		r.live();
		int before = measures.get();
		for (int i = 0; i < 100; i++) r.live();
		r.onState(at(F7, RunPhase.CLEARING, 62, true, false)); // clock tick: no split change
		r.live();
		assertEquals(before, measures.get());
	}

	@Test
	void widthResetsOnANewRun() {
		RunSplits r = splits();
		feed(r, SplitStates.run(F7, 61, 150, 212, 400));
		r.onState(at(F7, RunPhase.LOBBY, null, false, false));
		r.onState(at(F7, RunPhase.CLEARING, 0, false, false));
		int fresh = r.live().width();
		RunSplits other = splits(new Config());
		other.onState(at(F7, RunPhase.LOBBY, null, false, false));
		other.onState(at(F7, RunPhase.CLEARING, 0, false, false));
		assertEquals(other.live().width(), fresh);
	}

	@Test
	void widthHoldsStillWhileSplitsComeIn() {
		for (boolean cb : new boolean[] {false, true}) {
			colourblind.set(cb);
			RunSplits r = withoutTable();
			for (int run = 0; run < 2; run++) { // without bests, then with deltas up to +1:30
				List<DungeonState> states = SplitStates.run(F7, 61 + 9 * run, 150, 212, 700 + 90 * run);
				r.onState(states.get(0)); // the lobby: no panel
				r.onState(states.get(1));
				int width = r.live().width();
				for (DungeonState s : states.subList(1, states.size())) {
					r.onState(s);
					assertEquals(width, r.live().width(), "run " + run + ", colourblind " + cb);
				}
			}
		}
	}

	@Test
	void floorChangeSwitchesComparison() {
		RunSplits r = splits();
		feed(r, SplitStates.run(F7, 61, 150, 212, 400));
		feed(r, SplitStates.run(M3, 30, 90, 120, 300));
		pastTheTable();
		Panel p = r.live();
		assertEquals("M3", p.status());
		assertNull(p.rowAt(OPEN).note(), "no M3 bests yet");
	}

	private static List<String> labels(Panel p) {
		return IntStream.range(0, p.rowCount()).mapToObj(i -> p.rowAt(i).label()).toList();
	}

	@Test
	void otherFloorsAndAnUnknownFloorKeepTheFourRows() {
		List<String> four = List.of("Blood opened", "Blood cleared", "Boss", "End");
		RunSplits r = splits();
		r.onState(at(null, RunPhase.BOSS, null, true, true));
		assertEquals(four, labels(r.live()));
		r.onState(at(F7, RunPhase.BOSS, 250, true, true));
		assertEquals(7, r.live().rowCount(), "rows follow once the sidebar says the floor");
		feed(r, SplitStates.run(M3, 30, 90, 120, 300));
		pastTheTable();
		assertEquals(four, labels(r.live()));
	}

	@Test
	void masterSevenComparesEveryPhaseWithItsBest() {
		RunSplits r = splits();
		feed(r, SplitStates.bossRun(M7, 520, 212, 250, 300, 380, 430));
		assertEquals(430_000, bests.of(M7).get(Split.WITHER_KING));
		feed(r, SplitStates.bossRun(M7, 515, 212, 247, 303, 390, 430));
		pastTheTable();
		Panel p = r.live();
		assertEquals(List.of("Blood opened", "Blood cleared", "Boss", "Storm", "Goldor", "Necron", "Wither King", "End"),
				labels(p));
		assertEquals("4:07", p.rowAt(STORM).shownValue());
		assertEquals("-3", p.rowAt(STORM).note());
		assertEquals("+3", p.rowAt(GOLDOR).note());
		assertEquals("+10", p.rowAt(NECRON).note());
		assertEquals("7:10", p.rowAt(6).shownValue());
		assertEquals("-5", p.rowAt(7).note());
	}

	@Test
	void widthHoldsStillThroughTheBossPhases() {
		RunSplits r = withoutTable();
		List<DungeonState> states = SplitStates.bossRun(M7, 900, 212, 250, 300, 380, 430);
		r.onState(states.get(0)); // the lobby: no panel
		r.onState(states.get(1));
		int width = r.live().width();
		for (DungeonState s : states.subList(1, states.size())) {
			r.onState(s);
			assertEquals(width, r.live().width());
		}
	}

	// Rows come when they can have a value

	private static final List<String> CLEAR = List.of("Blood opened", "Blood cleared", "Boss");

	@Test
	void theLobbyHasNoPanelAndEachPhaseBringsItsRows() {
		for (boolean master : new boolean[] {false, true}) {
			RunSplits r = withoutTable();
			List<DungeonState> states = master ? SplitStates.bossRun(M7, 520, 212, 250, 300, 380, 430)
					: SplitStates.bossRun(F7, 400, 212, 250, 300, 380);
			r.onState(states.getFirst());
			assertNull(r.live(), "a header alone says nothing");
			r.onState(states.get(1));
			Panel p = r.live();
			assertEquals("Splits", p.title());
			assertEquals(master ? "M7" : "F7", p.status());
			int room = p.roomHeight(), width = p.width();
			for (DungeonState s : states.subList(1, 5)) {
				r.onState(s);
				assertEquals(CLEAR, labels(r.live()), "no best segments, so End can't say anything yet");
				assertEquals(room, r.live().roomHeight());
				assertEquals(width, r.live().width());
			}
			for (DungeonState s : states.subList(5, states.size())) {
				r.onState(s);
				assertEquals(master ? 8 : 7, r.live().rowCount());
				assertEquals(room, r.live().height(), "what was kept is what it needs");
				assertEquals(room, r.live().roomHeight());
			}
		}
	}

	@Test
	void endComesWithMortsLineWhereItCanSayWhereTheRunIsHeading() {
		RunSplits r = withoutTable();
		feed(r, SplitStates.run(M3, 61, 150, 212, 400));
		r.onState(at(M3, RunPhase.LOBBY, null, false, false));
		assertNull(r.live());
		r.onState(at(M3, RunPhase.CLEARING, 0, false, false));
		assertEquals(List.of("Blood opened", "Blood cleared", "Boss", "End"), labels(r.live()));
		assertEquals("≈6:40", last(r.live()).shownValue());
	}

	@Test
	void joinedPartWayItHasTheRowsOfThatMoment() {
		RunSplits r = splits();
		r.onState(at(F7, RunPhase.CLEARING, 180, true, false));
		assertEquals(CLEAR, labels(r.live()));
		r.onState(at(F7, RunPhase.CLEARING, 190, true, true));
		assertEquals("3:10", r.live().rowAt(CLEARED).shownValue());
		RunSplits inBoss = splits(new Config());
		inBoss.onState(SplitStates.boss(F7, 300, dev.dungeonkit.core.model.BossPhase.STORM));
		inBoss.onState(SplitStates.boss(F7, 320, dev.dungeonkit.core.model.BossPhase.GOLDOR));
		assertEquals(7, inBoss.live().rowCount());
		assertEquals("5:20", inBoss.live().rowAt(GOLDOR).shownValue());
	}

	@Test
	void aRunLostInTheClearHasItsWholeTable() {
		RunSplits r = splits();
		feed(r, SplitStates.run(F7, 61, 150, 212, 400).subList(0, 5));
		int room = r.live().roomHeight();
		assertTrue(r.live().height() < room);
		r.onState(at(F7, RunPhase.END, 200, true, true));
		assertTrue(isTable(r.live()));
		assertEquals(7, r.live().rowCount());
		assertEquals(7, r.usual().rowCount());
		assertEquals(room, r.usual().roomHeight(), "the table stands in the same room");
		pastTheTable();
		assertEquals(7, r.live().rowCount());
	}

	@Test
	void thePossibleTimeComesWithTheRowsAndHasItsRoomBefore() {
		RunSplits r = splits();
		r.onState(at(F7, RunPhase.LOBBY, null, false, false));
		showPossible(true);
		assertNull(r.live(), "the lobby has no possible time, so no row and no panel");
		showPossible(false);
		r.onState(at(F7, RunPhase.CLEARING, 0, false, false));
		int room = r.live().roomHeight(), rows = r.live().rowCount();
		showPossible(true);
		r.onState(at(F7, RunPhase.CLEARING, 1, false, false));
		assertEquals(rows + 1, r.live().rowCount());
		assertEquals(room + Theme.LINE_HEIGHT + Theme.ROW_GAP, r.live().roomHeight());
	}

	@Test
	void theBossRowsEaseIn() {
		Config c = new Config();
		RunSplits r = new RunSplits(c, bests, this::save, toasts, clock::get, WIDTH, UiPrefs.fixed(false, false));
		feed(r, SplitStates.run(F7, 61, 150, 212, 400).subList(0, 5));
		int before = r.live().height();
		clock.addAndGet(20);
		r.onState(at(F7, RunPhase.BOSS, 212, true, true));
		assertEquals(before, r.live().height());
		clock.addAndGet(Theme.MOTION_MOVE_MS / 4);
		int mid = r.live().height();
		assertTrue(mid > before && mid < r.live().roomHeight(), "on its way: " + mid);
		clock.addAndGet(Theme.MOTION_MOVE_MS);
		assertEquals(r.live().roomHeight(), r.live().height());
	}

	@Test
	void previewShowsEveryState() {
		Panel p = splits().preview();
		assertNotNull(p);
		assertEquals("F7", p.status());
		assertEquals(List.of("Blood opened", "Blood cleared", "Boss", "Storm", "Goldor", "Necron", "End"), labels(p));
		assertEquals(Theme.SUCCESS, p.rowAt(OPEN).noteColour());
		assertEquals(Theme.WARNING, p.rowAt(CLEARED).noteColour());
		assertEquals(Theme.DANGER, p.rowAt(BOSS).noteColour());
		for (int i : new int[] {STORM, GOLDOR, NECRON}) assertEquals(Theme.UNKNOWN, p.rowAt(i).shownValue());
		assertEquals("≈6:45", p.rowAt(END).shownValue());
	}

	@Test
	void previewFollowsColourblind() {
		RunSplits r = splits();
		int plain = r.preview().width();
		colourblind.set(true);
		assertEquals(Theme.GLYPH_GOOD + " -2.8", r.preview().rowAt(OPEN).note());
		assertTrue(r.preview().width() > plain);
		colourblind.set(false);
		assertEquals(plain, r.preview().width(), "shrinks back when glyphs go");
	}

	@Test
	void rowWidthIncludesTheNote() {
		Panel p = new Panel(WIDTH);
		p.row("End", "6:40");
		int without = p.layout().width();
		Panel q = new Panel(WIDTH);
		q.row("End", "6:40").note("-3.0", Theme.SUCCESS);
		assertEquals(without + 4 * 6 + Theme.NOTE_GAP, q.layout().width());
		q.clearRows();
		assertNull(q.row("End", "6:40").note(), "reused row forgets its note");
	}

	// Tenths, from our own clock

	/** A run on M3 heard from Mort's line on; {@code millis} are the times of its four splits. */
	private void timed(RunSplits r, long... millis) {
		long start = clock.addAndGet(60_000);
		r.onState(at(M3, RunPhase.LOBBY, null, false, false));
		r.onState(at(M3, RunPhase.CLEARING, 0, false, false));
		RunPhase[] phases = {RunPhase.CLEARING, RunPhase.CLEARING, RunPhase.BOSS, RunPhase.END};
		for (int i = 0; i < millis.length; i++) {
			clock.set(start + millis[i]);
			r.onState(at(M3, phases[i], (int) (millis[i] / 1000), true, i > 0));
		}
	}

	@Test
	void aRunHeardFromItsStartHasTenths() {
		RunSplits r = splits();
		timed(r, 61_250, 150_000, 212_900, 400_420);
		assertEquals("M3 in 6:40.4", toasts.visible().getFirst().body());
		timed(r, 60_000, 152_470, 212_940, 470_000);
		Panel p = r.live();
		assertEquals("1:00.0", row(p, "Blood opened").shownValue());
		assertEquals("-1.2", row(p, "Blood opened").note());
		assertEquals("+2.4", row(p, "Blood cleared").note());
		assertEquals(Theme.WARNING, row(p, "Blood cleared").noteColour());
		assertEquals("0.0", row(p, "Boss").note());
		assertEquals(Theme.SUCCESS, row(p, "Boss").noteColour());
		assertEquals("+1:09", row(p, "End").note(), "no tenth from a minute up");
		assertEquals(List.of("1:00.0", "1:32.4", "1:00.5", Theme.GLYPH_BAD + " 4:17.1"), columns(p));
		pastTheTable();
		p = r.live();
		assertEquals("1:00", row(p, "Blood opened").shownValue(), "the narrow panel keeps its tenths for the delta");
		assertEquals("-1.2", row(p, "Blood opened").note());
	}

	@Test
	void levelWithTheBestHasTheGoodGlyph() {
		colourblind.set(true);
		RunSplits r = splits();
		timed(r, 61_250, 150_000, 212_900, 400_420);
		timed(r, 61_290, 150_000, 212_900, 400_420);
		assertEquals(Theme.GLYPH_GOOD + " 0.0", row(r.live(), "Blood opened").note());
	}

	/** Bests saved before the exact clock are in whole seconds: no tenths in the delta, and no new best within the second. */
	@Test
	void anOldBestIsComparedInSecondsAndSharpened() {
		RunSplits r = splits();
		feed(r, SplitStates.run(M3, 61, 150, 212, 400));
		toasts.clear();
		timed(r, 61_250, 151_700, 210_300, 400_900);
		Panel p = r.live();
		assertEquals("0", row(p, "Blood opened").note());
		assertEquals("+1", row(p, "Blood cleared").note());
		assertEquals("-2", row(p, "Boss").note());
		assertEquals("6:40.9", row(p, "End").shownValue());
		assertFalse(p.gold());
		assertEquals(0, toasts.visible().size() + toasts.waitingCount());
		assertEquals(400_900, bests.of(M3).get(Split.END), "the next run has a tenth to compare with");
	}

	@Test
	void aSharpenedBestAloneIsSavedToo() {
		RunSplits r = splits();
		feed(r, SplitStates.run(M3, 61, 150, 212, 400));
		timed(r, 61_250, 150_700, 212_300, 400_900);
		assertEquals(2, saves.get());
	}

	@Test
	void widthHoldsStillWithTenths() {
		RunSplits r = withoutTable();
		timed(r, 61_250, 150_700, 212_300, 400_900);
		for (DungeonState s : List.of(at(M3, RunPhase.LOBBY, null, false, false), at(M3, RunPhase.CLEARING, 0, false, false))) {
			r.onState(s);
		}
		int width = r.live().width();
		timed(r, 59_900, 210_100, 290_300, 900_800);
		assertEquals("15:00", r.live().rowAt(3).shownValue());
		assertEquals(width, r.live().width());
	}

	// The table after a run

	private static boolean isTable(Panel p) {
		return p != null && "Segment".equals(p.columnName());
	}

	private static Panel.Row row(Panel p, String label) {
		return IntStream.range(0, p.rowCount()).mapToObj(p::rowAt).filter(x -> label.equals(x.label())).findFirst()
				.orElseThrow();
	}

	private static List<String> columns(Panel p) {
		return IntStream.range(0, p.rowCount()).mapToObj(i -> p.rowAt(i).column()).toList();
	}

	@Test
	void theTableShowsWhenTheRunEndsAndGoesAwayAgain() {
		RunSplits r = splits();
		List<DungeonState> states = SplitStates.run(F7, 61, 150, 212, 400);
		feed(r, states.subList(0, states.size() - 1));
		Panel before = r.live();
		assertFalse(isTable(before));
		int width = before.width();
		r.onState(states.getLast());
		assertTrue(isTable(r.live()));
		clock.addAndGet(RunSplits.TABLE_MS - 1);
		assertTrue(isTable(r.live()));
		clock.addAndGet(1);
		assertFalse(isTable(r.live()));
		assertEquals(width, r.live().width(), "back to the size it had during the run");
		assertEquals("6:40", r.live().rowAt(END).shownValue());
	}

	@Test
	void theTableHasTimeDeltaAndSegmentAndMarksTheBiggestLossOnce() {
		RunSplits r = splits();
		feed(r, SplitStates.run(M3, 61, 150, 212, 400));
		feed(r, SplitStates.run(M3, 60, 152, 229, 420));
		Panel p = r.live();
		assertEquals("Splits", p.title());
		assertEquals("M3", p.status());
		assertEquals(List.of("Blood opened", "Blood cleared", "Boss", "End"), labels(p));
		assertEquals("Segment", p.columnName());
		assertEquals(List.of("1:00", "1:32", Theme.GLYPH_BAD + " 1:17", "3:11"), columns(p));
		assertEquals("+20", row(p, "End").note());
		assertEquals("7:00", row(p, "End").shownValue());
		assertEquals(Theme.DANGER, row(p, "Boss").columnColour());
		for (String other : List.of("Blood opened", "Blood cleared", "End")) {
			assertEquals(Theme.TEXT_SECONDARY, row(p, other).columnColour(), other);
		}
	}

	@Test
	void theMarkFollowsColourblindWhileTheTableIsUp() {
		RunSplits r = splits();
		feed(r, SplitStates.run(M3, 61, 150, 212, 400));
		feed(r, SplitStates.run(M3, 60, 152, 229, 420));
		r.live();
		colourblind.set(true);
		assertEquals(Theme.DANGER_CB, row(r.live(), "Boss").columnColour());
		assertEquals(Theme.GLYPH_BAD + " 1:17", row(r.live(), "Boss").column());
		assertEquals(Theme.GLYPH_BAD + " +20", row(r.live(), "End").note());
	}

	@Test
	void aFirstRunHasSegmentsWithoutDeltasOrAMark() {
		RunSplits r = splits();
		feed(r, SplitStates.run(M3, 61, 150, 212, 400));
		Panel p = r.live();
		assertEquals(List.of("1:01", "1:29", "1:02", "3:08"), columns(p));
		for (int i = 0; i < p.rowCount(); i++) assertNull(p.rowAt(i).note());
	}

	@Test
	void anUnknownSegmentIsAMutedDash() {
		RunSplits r = splits();
		r.onState(at(F7, RunPhase.CLEARING, 180, true, false)); // rejoined: doesn't count for bests, still a table
		r.onState(at(F7, RunPhase.CLEARING, 190, true, true));
		r.onState(at(F7, RunPhase.END, 500, true, true));
		Panel p = r.live();
		assertTrue(isTable(p));
		assertEquals(Theme.UNKNOWN, row(p, "Blood cleared").column());
		assertEquals(Theme.TEXT_MUTED, row(p, "Blood cleared").columnColour());
	}

	@Test
	void theTableStaysAfterLeavingButEndsWithTheNextRun() {
		RunSplits r = splits();
		feed(r, SplitStates.run(M3, 61, 150, 212, 400));
		r.onState(DungeonState.OUTSIDE);
		assertTrue(isTable(r.live()), "players leave within seconds; the table is about the run that just ended");
		assertEquals("6:40", row(r.live(), "End").shownValue());
		r.onState(at(M3, RunPhase.LOBBY, null, false, false));
		assertFalse(isTable(r.live()));
	}

	@Test
	void leavingThenWaitingHidesThePanel() {
		RunSplits r = splits();
		feed(r, SplitStates.run(M3, 61, 150, 212, 400));
		r.onState(DungeonState.OUTSIDE);
		pastTheTable();
		assertNull(r.live());
	}

	@Test
	void aDirectRequeueEndsTheTable() {
		RunSplits r = splits();
		feed(r, SplitStates.run(M3, 61, 150, 212, 400));
		r.onState(at(M3, RunPhase.LOBBY, null, false, false));
		assertFalse(isTable(r.live()));
	}

	@Test
	void joiningAFinishedRunShowsNoTable() {
		RunSplits r = splits();
		r.onState(at(F7, RunPhase.END, 500, true, true));
		assertNotNull(r.live());
		assertFalse(isTable(r.live()));
	}

	@Test
	void theOptionTurnsTheTableOffAtOnce() {
		RunSplits r = splits();
		feed(r, SplitStates.run(M3, 61, 150, 212, 400));
		assertTrue(isTable(r.live()));
		config.feature(RunSplits.SPEC.id()).orElseThrow().options().set(RunSplits.TABLE_KEY, false);
		assertFalse(isTable(r.live()));
		assertNull(r.altPreview(), "and its preview goes with it");
	}

	@Test
	void turningTheFeatureOffDropsTheTable() {
		RunSplits r = splits();
		feed(r, SplitStates.run(M3, 61, 150, 212, 400));
		config.feature(RunSplits.SPEC.id()).orElseThrow().setEnabled(false);
		r.onState(DungeonState.OUTSIDE);
		config.feature(RunSplits.SPEC.id()).orElseThrow().setEnabled(true);
		assertNull(r.live());
	}

	@Test
	void anUnchangedTableMeasuresNothing() {
		RunSplits r = splits();
		List<DungeonState> states = SplitStates.run(F7, 61, 150, 212, 400);
		feed(r, states);
		r.live();
		r.usual();
		int before = measures.get();
		for (int i = 0; i < 100; i++) {
			r.onState(states.getLast());
			r.live();
			r.usual();
		}
		assertEquals(before, measures.get());
	}

	@Test
	void theUsualPanelIsOnlyOfferedWhileTheTableIsUpAndAsTallAsIt() {
		RunSplits r = splits();
		List<DungeonState> states = SplitStates.run(F7, 61, 150, 212, 400);
		feed(r, states.subList(0, states.size() - 1));
		int width = r.live().width();
		assertNull(r.usual());
		r.onState(states.getLast());
		Panel table = r.live();
		assertFalse(isTable(r.usual()));
		assertEquals(width, r.usual().width());
		assertEquals(table.height(), r.usual().height());
		r.onState(DungeonState.OUTSIDE);
		assertTrue(isTable(r.live()));
		assertEquals(width, r.usual().width(), "after leaving too");
		assertEquals(table.height(), r.usual().height());
		pastTheTable();
		r.live();
		assertNull(r.usual());
	}

	/** For where the full one would lie on the chat: segments and the mark, no deltas, whole seconds. */
	@Test
	void theNarrowTableSaysTheSameWithoutDeltasAndTenths() {
		RunSplits r = splits();
		assertNull(r.narrow());
		timed(r, 61_250, 150_100, 212_900, 400_420);
		pastTheTable();
		assertNull(r.narrow());
		timed(r, 61_250, 150_100, 232_900, 420_420);
		Panel full = r.live(), narrow = r.narrow();
		assertEquals(RunSplits.TOOK, narrow.columnName());
		assertEquals(full.rowCount(), narrow.rowCount());
		assertEquals(full.height(), narrow.height());
		assertTrue(narrow.width() < full.width());
		for (int i = 0; i < narrow.rowCount(); i++) {
			assertEquals(full.rowAt(i).label(), narrow.rowAt(i).label());
			assertNull(narrow.rowAt(i).note());
		}
		assertEquals("3:52", row(narrow, "Boss").shownValue());
		assertEquals(Theme.GLYPH_BAD + "1:22", row(narrow, "Boss").column());
		assertEquals("3:07", last(narrow).column());
		assertEquals("7:00", last(narrow).shownValue());
		assertEquals(Theme.delta(20_000, false), last(r.usual()).noteColour(), "the usual one keeps the deltas");
	}

	/** Or it stands elsewhere than in all later runs at GUI scale 4, where the table has no room. */
	@Test
	void theFirstRunOnAFloorIsAsWideAsTheNext() {
		RunSplits r = splits();
		List<DungeonState> states = SplitStates.run(F7, 61, 150, 212, 400);
		feed(r, states.subList(0, 3));
		int first = r.live().width();
		feed(r, states.subList(3, states.size()));
		pastTheTable();
		feed(r, states.subList(0, 3));
		assertEquals(first, r.live().width());
	}

	@Test
	void aSplitHeardAfterTheEndStillReachesTheTable() {
		RunSplits r = splits();
		r.onState(at(M3, RunPhase.LOBBY, null, false, false));
		r.onState(at(M3, RunPhase.CLEARING, 61, true, false));
		r.onState(at(M3, RunPhase.END, 400, true, false));
		assertEquals(Theme.UNKNOWN, row(r.live(), "Blood cleared").shownValue());
		r.onState(at(M3, RunPhase.END, 401, true, true));
		assertEquals("6:41", row(r.live(), "Blood cleared").shownValue());
	}

	@Test
	void theTablePreviewShowsAMarkedRowAndFollowsColourblind() {
		RunSplits r = splits();
		HudElement.AltPreview alt = r.altPreview();
		assertEquals("After a run", alt.caption());
		assertTrue(isTable(alt.panel()));
		assertEquals(7, alt.panel().rowCount());
		assertEquals(r.preview().height(), alt.panel().height());
		assertEquals(1, columns(alt.panel()).stream().filter(c -> c.startsWith(Theme.GLYPH_BAD)).count());
		assertTrue(alt.panel().width() > 0);
		int plain = alt.panel().width();
		colourblind.set(true);
		assertTrue(r.altPreview().panel().rowAt(0).note().startsWith(Theme.GLYPH_GOOD));
		colourblind.set(false);
		assertEquals(plain, r.altPreview().panel().width());
	}

	@Test
	void defaultPositionIsInTheTopLeftColumn() {
		assertEquals(HudStack.COLUMN, RunSplits.DEFAULT_POSITION);
		assertTrue(SplitTimes.of(new long[0]).isEmpty());
	}

	// Through the real tracker: which runs may set bests

	private static final String MORT = "[NPC] Mort: Here, I found this map when I first entered the dungeon.";
	private static final String TITLE_LINE = "Master Mode The Catacombs - Floor III";
	private static final String DEFEATED = "☠ Defeated The Professor in 05m 00s";

	/** A step is a sidebar ("@" without a time, "@3m 20s" with one) or a chat line. */
	private static void play(RunSplits r, DungeonTracker d, String... steps) {
		for (String step : steps) {
			if (step.equals("@")) d.onScoreboard(ScoreboardParser.parse("SKYBLOCK", List.of("The Catacombs (M3)")));
			else if (step.startsWith("@")) {
				d.onScoreboard(ScoreboardParser.parse("SKYBLOCK",
						List.of("The Catacombs (M3)", "Time Elapsed: " + step.substring(1))));
			} else d.onChatLine(step);
			r.onState(d.state());
		}
	}

	@Test
	void aLostRunSetsNoBests() {
		RunSplits r = splits();
		play(r, new DungeonTracker(), "@", MORT, "@1m 01s", "The BLOOD DOOR has been opened!", "@1m 30s", TITLE_LINE,
				"Team Score: 87 (D)", "> EXTRA STATS <");
		assertTrue(bests.of(M3).isEmpty(), "a run lost after 1:30 is no best of 1:30");
		assertEquals(0, saves.get());
		assertEquals(0, toasts.visible().size() + toasts.waitingCount());
		Panel p = r.live();
		assertTrue(isTable(p), "where the time went is worth a look all the same");
		assertEquals("1:01", row(p, "Blood opened").shownValue());
		assertEquals(Theme.UNKNOWN, row(p, "End").shownValue(), "the end was never reached");
		assertFalse(p.gold());
	}

	@Test
	void aWonRunSetsBestsOnceInWhateverOrderTheScoreScreenComes() {
		for (List<String> end : List.of(List.of(TITLE_LINE, "Team Score: 301 (S+)", DEFEATED, "> EXTRA STATS <"),
				List.of(DEFEATED, TITLE_LINE, DEFEATED))) {
			bests.clear(M3);
			saves.set(0);
			toasts.clear();
			RunSplits r = splits(new Config());
			DungeonTracker d = new DungeonTracker();
			play(r, d, "@", MORT, "@1m 01s", "The BLOOD DOOR has been opened!", "@5m 00s");
			play(r, d, end.toArray(String[]::new));
			assertEquals(300_000, bests.of(M3).get(Split.END));
			assertEquals(1, saves.get());
			assertEquals(1, toasts.visible().size() + toasts.waitingCount());
			assertEquals("5:00", row(r.live(), "End").shownValue());
			assertTrue(r.live().gold());
		}
	}

	/** Rejoining shows the sidebar before its time line is there: that looks like the lobby, but isn't one. */
	@Test
	void rejoiningThroughASidebarWithoutATimeSetsNoBests() {
		RunSplits r = splits();
		DungeonTracker d = new DungeonTracker();
		play(r, d, "@", MORT, "@1m 01s");
		d.onWorldChange();
		r.onState(d.state());
		play(r, d, "@", "@3m 20s", "[BOSS] The Professor: hello", "@5m 00s", TITLE_LINE, DEFEATED);
		assertTrue(bests.of(M3).isEmpty(), "its start wasn't seen");
		assertEquals(0, saves.get());
	}

	@Test
	void offForPartOfARunSetsNoBests() {
		RunSplits r = splits();
		DungeonTracker d = new DungeonTracker();
		play(r, d, "@", MORT, "@1m 01s");
		config.feature(RunSplits.SPEC.id()).orElseThrow().setEnabled(false);
		play(r, d, "The BLOOD DOOR has been opened!", "@2m 00s");
		config.feature(RunSplits.SPEC.id()).orElseThrow().setEnabled(true);
		play(r, d, "@2m 01s", "[BOSS] The Professor: hello", "@5m 00s", TITLE_LINE, DEFEATED);
		assertTrue(bests.of(M3).isEmpty());
		assertEquals(Theme.UNKNOWN, row(r.live(), "Blood opened").shownValue());
		assertEquals("5:00", row(r.live(), "End").shownValue());
	}

	@Test
	void aFailedSaveIsSaidAndTriedAgain() {
		RunSplits r = splits();
		saveWorks.set(false);
		feed(r, SplitStates.run(M3, 61, 150, 212, 400));
		assertTrue(toasts.visible().stream().anyMatch(t -> t.title().equals(RunSplits.NOT_SAVED)
				&& t.colour() == Theme.WARNING));
		saveWorks.set(true);
		toasts.clear();
		feed(r, SplitStates.run(M3, 70, 160, 230, 450));
		assertEquals(2, saves.get(), "no new best, but the ones from before aren't on disk");
		assertEquals(0, toasts.visible().size() + toasts.waitingCount());
		feed(r, SplitStates.run(M3, 70, 160, 230, 450));
		assertEquals(2, saves.get());
	}

	@Test
	void anUnreadableFileIsSaidOnceInTheFirstDungeon() {
		RunSplits r = splits();
		r.onBestsUnreadable();
		r.onState(DungeonState.OUTSIDE);
		assertEquals(0, toasts.visible().size());
		r.onState(at(M3, RunPhase.LOBBY, null, false, false));
		r.onState(at(M3, RunPhase.CLEARING, 0, false, false));
		assertEquals(1, toasts.visible().size() + toasts.waitingCount());
		assertEquals(RunSplits.UNREADABLE, toasts.visible().getFirst().title());
	}

	@Test
	void aResetDuringARunDropsItsDeltasAndOneAfterItKeepsThem() {
		RunSplits r = withoutTable();
		feed(r, SplitStates.run(M3, 61, 150, 212, 400));
		List<DungeonState> next = SplitStates.run(M3, 60, 152, 229, 420);
		feed(r, next.subList(0, 4));
		assertEquals("-1", row(r.live(), "Blood opened").note());
		bests.clear(M3);
		r.onBestsReset();
		assertEquals(2, saves.get());
		assertNull(row(r.live(), "Blood opened").note());
		feed(r, next.subList(4, next.size()));
		assertEquals(420_000, bests.of(M3).get(Split.END), "the run still counts, against nothing");
		r.onBestsReset();
		assertNull(row(r.live(), "End").note(), "not compared with itself");
	}

	// The possible time: the sum of the best segments

	private RunSplits withPossible() {
		RunSplits r = splits();
		showPossible(true);
		return r;
	}

	private void showPossible(boolean on) {
		config.feature(RunSplits.SPEC.id()).orElseThrow().options().set(RunSplits.POSSIBLE_KEY, on);
	}

	private static Panel.Row last(Panel p) {
		return p.rowAt(p.rowCount() - 1);
	}

	@Test
	void possibleIsADimRowBelowEndAndOffByDefault() {
		RunSplits r = splits();
		feed(r, SplitStates.run(M3, 61, 150, 212, 400));
		feed(r, SplitStates.run(M3, 70, 140, 230, 410).subList(0, 4));
		assertEquals("End", last(r.live()).label());
		showPossible(true);
		Panel.Row row = last(r.live());
		assertEquals("Possible", row.label());
		assertEquals("6:40", row.shownValue());
		assertEquals(Theme.TEXT_SECONDARY, row.shownColour());
		assertNull(row.note());
		showPossible(false);
		assertEquals("End", last(r.live()).label());
	}

	@Test
	void possibleIsAMutedDashUntilEverySegmentHasABest() {
		RunSplits r = withPossible();
		r.onState(at(F7, RunPhase.CLEARING, 0, false, false));
		assertEquals(Theme.UNKNOWN, last(r.live()).shownValue());
		assertEquals(Theme.TEXT_MUTED, last(r.live()).shownColour());
		feed(r, SplitStates.run(F7, 61, 150, 212, 400)); // no phase was heard
		assertEquals("Possible", last(r.live()).label());
		assertEquals(Theme.UNKNOWN, last(r.live()).shownValue());
	}

	@Test
	void theRunThatJustEndedIsInThePossibleTimeOfItsTable() {
		RunSplits r = withPossible();
		feed(r, SplitStates.run(M3, 61, 150, 212, 400));
		assertEquals("6:40", last(r.live()).shownValue());
		feed(r, SplitStates.run(M3, 70, 140, 230, 410));
		assertTrue(isTable(r.live()));
		assertEquals("6:13", last(r.live()).shownValue());
		assertNull(last(r.live()).column());
		assertEquals("6:13", last(r.usual()).shownValue());
		assertEquals(r.usual().height(), r.live().height());
		r.onState(DungeonState.OUTSIDE);
		colourblind.set(true); // builds the rows again
		assertEquals("6:13", last(r.live()).shownValue(), "after leaving too");
	}

	@Test
	void possibleHasItsTenthInTheTableOnly() {
		RunSplits r = withPossible();
		timed(r, 61_250, 150_000, 212_900, 400_420);
		assertEquals("6:40.4", last(r.live()).shownValue());
		pastTheTable();
		assertEquals("6:40", last(r.live()).shownValue());
	}

	/** A slower run whose one segment was the fastest yet has no best time, but has to be saved. */
	@Test
	void aBestSegmentAloneIsSavedButIsNoPersonalBest() {
		RunSplits r = splits();
		feed(r, SplitStates.run(M3, 61, 150, 212, 400));
		toasts.clear();
		feed(r, SplitStates.run(M3, 80, 165, 240, 420));
		assertEquals(2, saves.get());
		assertEquals(85_000, bests.saved(M3).segments().get(Split.BLOOD_CLEARED));
		assertFalse(r.live().gold());
		assertEquals(0, toasts.visible().size() + toasts.waitingCount());
	}

	@Test
	void lostAndRejoinedRunsSetNoSegments() {
		RunSplits r = splits();
		play(r, new DungeonTracker(), "@", MORT, "@1m 01s", "The BLOOD DOOR has been opened!", "@1m 30s", TITLE_LINE,
				"Team Score: 87 (D)");
		assertTrue(bests.saved(M3).segments().isEmpty(), "lost");
		r.onState(DungeonState.OUTSIDE);
		r.onState(at(M3, RunPhase.CLEARING, 180, true, false));
		r.onState(at(M3, RunPhase.CLEARING, 190, true, true));
		r.onState(at(M3, RunPhase.BOSS, 250, true, true));
		r.onState(at(M3, RunPhase.END, 500, true, true));
		assertTrue(bests.saved(M3).segments().isEmpty(), "its start wasn't seen");
	}

	@Test
	void aResetEmptiesThePossibleTimeInThePanelAndTheTable() {
		RunSplits r = withPossible();
		feed(r, SplitStates.run(M3, 61, 150, 212, 400));
		assertEquals("6:40", last(r.live()).shownValue());
		assertEquals("6:40", last(r.usual()).shownValue());
		bests.clear(M3);
		r.onBestsReset();
		assertEquals(Theme.UNKNOWN, last(r.live()).shownValue());
		assertEquals(Theme.UNKNOWN, last(r.usual()).shownValue());
	}

	@Test
	void bothPreviewsShowThePossibleTimeWhileItIsOn() {
		RunSplits r = splits();
		int height = r.preview().height();
		assertEquals("End", last(r.preview()).label());
		showPossible(true);
		assertEquals("6:31", last(r.preview()).shownValue());
		assertEquals("6:31.8", last(r.altPreview().panel()).shownValue());
		assertEquals(height + Theme.LINE_HEIGHT + Theme.ROW_GAP, r.preview().height());
		assertEquals(r.preview().height(), r.altPreview().panel().height());
	}

	@Test
	void anUnchangedPossibleRowMeasuresNothing() {
		RunSplits r = withPossible();
		List<DungeonState> states = SplitStates.run(F7, 61, 150, 212, 400);
		feed(r, states);
		r.live();
		r.usual();
		r.preview();
		int before = measures.get();
		for (int i = 0; i < 100; i++) {
			r.onState(states.getLast());
			r.live();
			r.usual();
			r.preview();
		}
		assertEquals(before, measures.get());
	}

	// Projected finish

	private void showProjected(boolean on) {
		config.feature(RunSplits.SPEC.id()).orElseThrow().options().set(RunSplits.PROJECTED_KEY, on);
	}

	/** Best segments 61, 89, 62 and 188 s. */
	@Test
	void endShowsWhereTheRunIsHeadingUntilItIsThere() {
		RunSplits r = withoutTable();
		feed(r, SplitStates.run(M3, 61, 150, 212, 400));
		List<DungeonState> next = SplitStates.run(M3, 55, 150, 220, 390);
		r.onState(next.get(0));
		assertNull(r.live(), "lobby");
		feed(r, next.subList(1, 4));
		assertEquals("≈6:34", last(r.live()).shownValue());
		assertEquals(Theme.TEXT_SECONDARY, last(r.live()).shownColour());
		assertNull(last(r.live()).note(), "an estimate has no delta");
		feed(r, next.subList(4, 6));
		assertEquals("≈6:48", last(r.live()).shownValue());
		r.onState(next.getLast());
		assertEquals("6:30", last(r.live()).shownValue());
		assertEquals(Theme.TEXT_PRIMARY, last(r.live()).shownColour());
		assertEquals("-10", last(r.live()).note());
	}

	@Test
	void theProjectionMovesOnWithTheClockAndMeasuresOnlyThen() {
		RunSplits r = withoutTable();
		timed(r, 61_250, 150_100, 212_900, 400_420);
		timed(r, 61_250);
		assertEquals("≈6:40", last(r.live()).shownValue());
		clock.addAndGet(88_000);
		r.live();
		int before = measures.get();
		clock.addAndGet(500);
		assertEquals("≈6:40", last(r.live()).shownValue(), "in time");
		assertEquals(before, measures.get());
		clock.addAndGet(10_000);
		assertEquals("≈6:50", last(r.live()).shownValue(), "without a new state");
	}

	@Test
	void noProjectionInTheTableNorAfterALostRun() {
		RunSplits r = splits();
		play(r, new DungeonTracker(), "@", MORT, "@1m 01s", "The BLOOD DOOR has been opened!", "@5m 00s", TITLE_LINE, DEFEATED);
		feed(r, SplitStates.run(M3, 61, 150, 212, 400));
		r.onState(DungeonState.OUTSIDE);
		play(r, new DungeonTracker(), "@", MORT, "@1m 01s", "The BLOOD DOOR has been opened!");
		assertEquals("≈6:40", last(r.live()).shownValue());
		play(r, new DungeonTracker(), "@", MORT, "@1m 01s", "The BLOOD DOOR has been opened!", "@1m 30s", TITLE_LINE,
				"Team Score: 87 (D)");
		assertTrue(isTable(r.live()));
		assertEquals(Theme.UNKNOWN, last(r.live()).shownValue());
		assertEquals(Theme.UNKNOWN, last(r.usual()).shownValue());
		pastTheTable();
		assertEquals(Theme.UNKNOWN, last(r.live()).shownValue());
	}

	@Test
	void theProjectionCanBeTurnedOffAndGoesWithTheBests() {
		RunSplits r = withoutTableHere();
		feed(r, SplitStates.run(M3, 61, 150, 212, 400));
		feed(r, SplitStates.run(M3, 55, 150, 220, 390).subList(0, 4));
		showProjected(false);
		assertEquals(Theme.UNKNOWN, last(r.live()).shownValue());
		assertEquals(Theme.UNKNOWN, last(r.preview()).shownValue());
		showProjected(true);
		assertEquals("≈6:34", last(r.live()).shownValue());
		assertEquals("≈6:45", last(r.preview()).shownValue());
		bests.clear(M3);
		r.onBestsReset();
		assertEquals(Theme.UNKNOWN, last(r.live()).shownValue());
	}

	private RunSplits withoutTableHere() {
		RunSplits r = splits();
		config.feature(RunSplits.SPEC.id()).orElseThrow().options().set(RunSplits.TABLE_KEY, false);
		return r;
	}

	/** Past ten minutes and an hour-long crawl too: End has the delta's room. */
	@Test
	void theProjectionNeverMakesThePanelWider() {
		for (boolean cb : new boolean[] {false, true}) {
			colourblind.set(cb);
			RunSplits r = withoutTable();
			feed(r, SplitStates.run(M3, 61, 150, 212, 700));
			r.onState(at(M3, RunPhase.LOBBY, null, false, false));
			r.onState(at(M3, RunPhase.CLEARING, 1, false, false));
			assertEquals("≈11:40", last(r.live()).shownValue());
			int width = r.live().width();
			r.onState(at(M3, RunPhase.CLEARING, 3_000, false, false));
			assertEquals("≈1:00:39", last(r.live()).shownValue());
			assertEquals(width, r.live().width());
		}
	}
}
