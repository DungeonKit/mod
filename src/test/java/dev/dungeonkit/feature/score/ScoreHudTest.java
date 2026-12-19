package dev.dungeonkit.feature.score;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import dev.dungeonkit.core.config.Config;
import dev.dungeonkit.core.dungeon.DungeonState;
import dev.dungeonkit.core.dungeon.RunPhase;
import dev.dungeonkit.core.model.Floor;
import dev.dungeonkit.core.model.Puzzle;
import dev.dungeonkit.core.score.ScoreTables;
import dev.dungeonkit.core.splits.Split;
import dev.dungeonkit.core.splits.SplitBests;
import dev.dungeonkit.core.splits.SplitTimes;
import dev.dungeonkit.ui.Alerts;
import dev.dungeonkit.ui.HudEditorTest;
import dev.dungeonkit.ui.Panel;
import dev.dungeonkit.ui.Theme;
import dev.dungeonkit.ui.UiPrefs;
import java.util.List;
import java.util.Optional;
import java.util.OptionalDouble;
import java.util.OptionalInt;
import dev.dungeonkit.ui.Look;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicLong;
import java.util.concurrent.atomic.AtomicReference;
import java.util.function.ToIntFunction;
import org.junit.jupiter.api.Test;

public class ScoreHudTest {
	private static final ToIntFunction<String> WIDTH = s -> s.length() * 6;
	private static final UiPrefs PLAIN = UiPrefs.fixed(false, false);
	private static final UiPrefs CB = UiPrefs.fixed(false, true);
	private static final Floor F7 = new Floor(false, 7);
	private static final Puzzle SOLVED = new Puzzle("Quiz", Puzzle.State.SOLVED);

	/**
	 * F7 clearing with every puzzle solved, all secrets, no deaths, in time: total = skill(cleared) + explore(cleared)
	 * + 100 + crypts. cleared 100 + 5 crypts = 305.
	 */
	private static DungeonState run(Floor floor, RunPhase phase, int cleared, int crypts, int found, double pct) {
		return new DungeonState(true, true, Optional.of(floor), phase, OptionalInt.of(cleared), OptionalInt.of(300),
				List.of(), Optional.empty(), OptionalInt.of(found), OptionalDouble.of(pct), OptionalInt.of(crypts),
				OptionalInt.of(0), OptionalInt.of(1), List.of(SOLVED), 0, false, false, false, Optional.empty(),
				Optional.empty(),
				OptionalInt.empty(), Optional.empty());
	}

	private static DungeonState clearing(int cleared, int crypts) {
		return run(F7, RunPhase.CLEARING, cleared, crypts, 40, 100.0);
	}

	private static DungeonState noTab() {
		return new DungeonState(true, true, Optional.of(F7), RunPhase.CLEARING, OptionalInt.of(10), OptionalInt.of(30),
				List.of(), Optional.empty(), OptionalInt.empty(), OptionalDouble.empty(), OptionalInt.empty(),
				OptionalInt.empty(), OptionalInt.empty(), List.of(), 0, false, false, false, Optional.empty(),
				Optional.empty(),
				OptionalInt.empty(), Optional.empty());
	}

	private static ScoreHud hud(Config config, AtomicReference<DungeonState> s, Alerts alerts, UiPrefs prefs) {
		return new ScoreHud(config, s::get, alerts, () -> 1_000L, WIDTH, prefs);
	}

	private static Panel live(DungeonState s, boolean colourblind) {
		return new ScoreHud(new Config(), () -> s, null, () -> 0L, WIDTH, colourblind ? CB : PLAIN).live();
	}

	@Test
	void hiddenOutsideADungeon() {
		assertNull(live(DungeonState.OUTSIDE, false));
	}

	@Test
	void perfectRunShowsSPlusReached() {
		Panel p = live(clearing(100, 5), false);
		assertEquals("305", p.hero().shownValue());
		assertEquals("S+", p.status());
		assertEquals(Theme.TIER_S_PLUS, p.statusColour());
		assertEquals("100", p.rowAt(ScoreHud.ROW_SKILL).shownValue());
		assertEquals(Theme.TEXT_PRIMARY, p.rowAt(ScoreHud.ROW_SKILL).shownColour());
		assertNull(p.hero().label(), "nothing left to reach");
	}

	@Test
	void colourblindAddsGlyphsToReachedValues() {
		Panel p = live(clearing(100, 5), true);
		assertEquals(Theme.GLYPH_GOOD + " 40/35", p.rowAt(ScoreHud.ROW_SECRETS).shownValue());
	}

	@Test
	void thePanelIsGoldFromSPlusOnAndOnlyThen() {
		Panel p = live(clearing(100, 5), false);
		assertTrue(p.gold());
		assertEquals(Theme.GOLD, p.hero().shownColour());
		assertFalse(live(clearing(90, 2), false).gold(), "288");
		assertFalse(live(noTab(), false).gold(), "unknown");
	}

	@Test
	void thePanelLosesItsGoldWhenTheScoreFallsAgain() {
		AtomicReference<DungeonState> s = new AtomicReference<>(clearing(100, 5));
		ScoreHud h = new ScoreHud(new Config(), s::get, null, () -> 0L, WIDTH, PLAIN);
		assertTrue(h.live().gold());
		s.set(clearing(90, 2));
		assertFalse(h.live().gold());
	}

	@Test
	void shortPartsAreWarningAndTargetCountsDown() {
		// cleared 90: skill 20+72=92, explore 54+40=94, speed 100, bonus 2 → 288 S, 12 to S+.
		Panel p = live(clearing(90, 2), false);
		assertEquals("288", p.hero().shownValue());
		assertEquals("S", p.status());
		assertEquals(Theme.TIER_S, p.statusColour());
		assertEquals(Theme.WARNING, p.rowAt(ScoreHud.ROW_SKILL).shownColour());
		assertEquals(Theme.WARNING, p.rowAt(ScoreHud.ROW_BONUS).shownColour());
		assertEquals(Theme.TEXT_PRIMARY, p.rowAt(ScoreHud.ROW_SPEED).shownColour());
		assertEquals("12 to S+", p.hero().label());
	}

	@Test
	void belowSCountsToS() {
		// cleared 50: skill 60, explore 30+40=70, speed 100, bonus 0 → 230 A, 40 to S.
		Panel p = live(clearing(50, 0), false);
		assertEquals("230", p.hero().shownValue());
		assertEquals("A", p.status());
		assertEquals(Theme.TIER_A, p.statusColour());
		assertEquals("40 to S", p.hero().label());
	}

	/** A part that is full on the Entrance is full, though it is 70, and there is no S to count to. */
	@Test
	void aPerfectEntranceHasNoWarningsAndNoTarget() {
		Panel p = live(run(Floor.ENTRANCE, RunPhase.CLEARING, 100, 5, 40, 100.0), false);
		assertEquals("214", p.hero().shownValue());
		assertEquals("B", p.status());
		assertNull(p.hero().label());
		for (int row : new int[] {ScoreHud.ROW_SKILL, ScoreHud.ROW_EXPLORE, ScoreHud.ROW_SPEED, ScoreHud.ROW_BONUS}) {
			assertEquals(Theme.TEXT_PRIMARY, p.rowAt(row).shownColour(), "row " + row);
		}
		assertEquals(Theme.WARNING, live(run(Floor.ENTRANCE, RunPhase.CLEARING, 90, 5, 40, 100.0), false)
				.rowAt(ScoreHud.ROW_SKILL).shownColour());
	}

	/** Nobody expects a part to be full at 70, so there the number alone doesn't say that something is missing. */
	@Test
	void aPartShortOfFullNamesItsMaximumOnTheEntranceOnly() {
		Panel p = live(run(Floor.ENTRANCE, RunPhase.CLEARING, 50, 3, 40, 100.0), false);
		assertTrue(p.rowAt(ScoreHud.ROW_SKILL).shownValue().endsWith("/70"), p.rowAt(ScoreHud.ROW_SKILL).shownValue());
		assertTrue(p.rowAt(ScoreHud.ROW_BONUS).shownValue().endsWith("/4"), p.rowAt(ScoreHud.ROW_BONUS).shownValue());
		assertEquals("70", p.rowAt(ScoreHud.ROW_SPEED).shownValue(), "full");
		Panel f7 = live(run(F7, RunPhase.CLEARING, 50, 3, 40, 100.0), false);
		assertEquals(Theme.WARNING, f7.rowAt(ScoreHud.ROW_SKILL).shownColour());
		assertFalse(f7.rowAt(ScoreHud.ROW_SKILL).shownValue().contains("/"), "100 is what everyone expects");
	}

	@Test
	void unknownInputsShowMutedDashNotZero() {
		Panel p = live(noTab(), false);
		assertEquals(Theme.UNKNOWN, p.hero().shownValue());
		assertEquals(Theme.TEXT_MUTED, p.hero().shownColour());
		assertNull(p.status(), "no rank without a score");
		for (int row : new int[] {ScoreHud.ROW_SKILL, ScoreHud.ROW_EXPLORE, ScoreHud.ROW_BONUS, ScoreHud.ROW_SECRETS}) {
			assertEquals(Theme.UNKNOWN, p.rowAt(row).shownValue(), "row " + row);
			assertEquals(Theme.TEXT_MUTED, p.rowAt(row).shownColour(), "row " + row);
		}
		assertEquals("100", p.rowAt(ScoreHud.ROW_SPEED).shownValue(), "speed only needs floor and time");
	}

	@Test
	void secretsWithoutAKnownTotalShowFoundOverDash() {
		Panel p = live(run(F7, RunPhase.CLEARING, 10, 0, 0, 0.0), false);
		assertEquals("0/" + Theme.UNKNOWN, p.rowAt(ScoreHud.ROW_SECRETS).shownValue());
	}

	@Test
	void hypixelsOwnScoreReplacesTheEstimateInTheHeader() {
		DungeonState end = new DungeonState(true, true, Optional.of(F7), RunPhase.END, OptionalInt.of(100),
				OptionalInt.of(400), List.of(), Optional.empty(), OptionalInt.of(40), OptionalDouble.of(100),
				OptionalInt.of(5), OptionalInt.of(0), OptionalInt.of(1), List.of(SOLVED), 0, false, false, false,
				Optional.empty(), Optional.empty(), OptionalInt.of(296), Optional.of("S"));
		Panel p = live(end, false);
		assertEquals("296", p.hero().shownValue());
		assertEquals("S", p.status());
		assertEquals(Theme.TIER_S, p.statusColour());
		// Regression: the estimate here is 305, but what is missing follows the big number, not the estimate.
		assertEquals("4 to S+", p.hero().label());
	}

	@Test
	void previewIsAnSRunShortOfSPlus() {
		Panel p = new ScoreHud(new Config(), () -> DungeonState.OUTSIDE, null, () -> 0L, WIDTH, PLAIN).preview();
		assertEquals("289", p.hero().shownValue());
		assertEquals("S", p.status());
		assertEquals("11 to S+", p.hero().label());
		assertEquals("31/43", p.rowAt(ScoreHud.ROW_SECRETS).shownValue());
	}

	/** A called Mimic's 2 points are in Bonus, which stays a warning while the crypts are short of five. */
	@Test
	void aCalledMimicIsInTheBonus() {
		DungeonState full = quiz(Puzzle.State.SOLVED, 100);
		assertEquals("5", hud(new Config(), new AtomicReference<>(full), null, PLAIN).live().rowAt(ScoreHud.ROW_BONUS).shownValue());
		Panel.Row seven = hud(new Config(), new AtomicReference<>(full.withMimicKilled()), null, PLAIN).live().rowAt(ScoreHud.ROW_BONUS);
		assertEquals("7", seven.shownValue());
		assertEquals(Theme.TEXT_PRIMARY, seven.shownColour());
		DungeonState three = new DungeonState(true, true, Optional.of(F7), RunPhase.CLEARING, OptionalInt.of(100),
				OptionalInt.of(300), List.of(), Optional.empty(), OptionalInt.of(40), OptionalDouble.of(100), OptionalInt.of(3),
				OptionalInt.of(0), OptionalInt.of(0), List.of(), 0, false, false, false, Optional.empty(), Optional.empty(),
				OptionalInt.empty(), Optional.empty()).withMimicKilled();
		Panel.Row five = hud(new Config(), new AtomicReference<>(three), null, PLAIN).live().rowAt(ScoreHud.ROW_BONUS);
		assertEquals("5", five.shownValue());
		assertEquals(Theme.WARNING, five.shownColour(), "two crypts short");
	}

	private static DungeonState quiz(Puzzle.State state, int cleared) {
		return new DungeonState(true, true, Optional.of(F7), RunPhase.CLEARING, OptionalInt.of(cleared), OptionalInt.of(300),
				List.of(), Optional.empty(), OptionalInt.of(40), OptionalDouble.of(100), OptionalInt.of(5), OptionalInt.of(0),
				OptionalInt.of(1), List.of(new Puzzle("Quiz", state)), 0, false, false, false, Optional.empty(),
				Optional.empty(), OptionalInt.empty(), Optional.empty());
	}

	@Test
	void sPlusOutOfReachIsSaidOnceSIsReachedAndTakenBackWithThePuzzle() {
		AtomicReference<DungeonState> s = new AtomicReference<>(quiz(Puzzle.State.FAILED, 50));
		ScoreHud h = hud(new Config(), s, null, PLAIN);
		assertEquals("225", h.live().hero().shownValue());
		assertEquals("45 to S", h.live().hero().label(), "S is what is left to count to");
		s.set(quiz(Puzzle.State.FAILED, 100));
		assertEquals("S+ gone", h.live().hero().label(), "295");
		assertEquals("40/15", h.live().rowAt(ScoreHud.ROW_SECRETS).shownValue(), "what S takes");
		s.set(quiz(Puzzle.State.PENDING, 100));
		assertEquals("5 to S+", h.live().hero().label());
		assertEquals("40/35", h.live().rowAt(ScoreHud.ROW_SECRETS).shownValue());
	}

	@Test
	void sOutOfReachIsSaidToo() {
		Puzzle failed = new Puzzle("Quiz", Puzzle.State.FAILED);
		DungeonState s = new DungeonState(true, true, Optional.of(F7), RunPhase.CLEARING, OptionalInt.of(100),
				OptionalInt.of(300), List.of(), Optional.empty(), OptionalInt.of(40), OptionalDouble.of(100), OptionalInt.of(5),
				OptionalInt.of(0), OptionalInt.of(4), List.of(failed, failed, failed, failed), 0, false, false, false,
				Optional.empty(), Optional.empty(), OptionalInt.empty(), Optional.empty());
		assertEquals("265", live(s, false).hero().shownValue());
		assertEquals("S gone", live(s, false).hero().label());
		assertEquals("40/40", live(s, false).rowAt(ScoreHud.ROW_SECRETS).shownValue());
	}

	/** Two px more could move another panel onto the chat at GUI scale 4. */
	@Test
	void goneIsNoWiderThanWhatItReplaces() {
		assertTrue(HudEditorTest.vanillaWidth("S+ gone") <= HudEditorTest.vanillaWidth("12 to S+"));
		assertTrue(HudEditorTest.vanillaWidth("S gone") <= HudEditorTest.vanillaWidth("12 to S"));
	}

	@Test
	void noRemeasureWhileNothingChanges() {
		AtomicInteger measures = new AtomicInteger();
		ToIntFunction<String> counting = s -> {
			measures.incrementAndGet();
			return s.length() * 6;
		};
		DungeonState s = clearing(90, 2);
		ScoreHud h = new ScoreHud(new Config(), () -> s, null, () -> 0L, counting, CB);
		h.live();
		h.preview();
		int after = measures.get();
		for (int i = 0; i < 100; i++) {
			h.live();
			h.preview();
		}
		assertEquals(after, measures.get());
	}

	/** "120", "C" and "150 to S" before anybody has moved say nothing; neither does a header alone, so no panel. */
	@Test
	void theLobbyHasNoPanelAndTheRunBringsItWhole() {
		for (Look look : List.of(Look.CRYPTLIGHT, Look.VIGIL, Look.COMPETITIVE)) {
			Look.use(look);
			for (Floor floor : List.of(F7, new Floor(true, 3), new Floor(false, 0))) {
				AtomicReference<DungeonState> s = new AtomicReference<>(run(floor, RunPhase.LOBBY, 0, 0, 0, 0.0));
				ScoreHud h = new ScoreHud(new Config(), s::get, null, () -> 1_000L, HudEditorTest::vanillaWidth, UiPrefs.fixed(true, false));
				assertNull(h.live(), floor + " " + look);
				s.set(run(floor, RunPhase.CLEARING, 0, 0, 0, 0.0));
				Panel p = h.live();
				assertEquals(ScoreHud.ROWS, p.rowCount());
				assertEquals(p.roomHeight(), p.height(), "up at once with all its rows, " + floor + " " + look);
			}
		}
		Look.use(Look.CRYPTLIGHT);
	}

	@Test
	void goldOfTheLastRunIsGoneInTheLobby() {
		AtomicReference<DungeonState> s = new AtomicReference<>(clearing(100, 5));
		ScoreHud h = hud(new Config(), s, null, PLAIN);
		assertTrue(h.live().gold());
		s.set(run(F7, RunPhase.LOBBY, 0, 0, 0, 0.0));
		assertNull(h.live());
		s.set(run(F7, RunPhase.CLEARING, 0, 0, 0, 0.0));
		assertFalse(h.live().gold());
	}

	@Test
	void widthResetsOnRequeueButHoldsWithinARun() {
		AtomicReference<DungeonState> s = new AtomicReference<>(clearing(90, 2));
		ScoreHud h = hud(new Config(), s, null, PLAIN);
		int wide = h.live().width();
		s.set(noTab());
		assertEquals(wide, h.live().width(), "no shrink mid-run");
		s.set(run(F7, RunPhase.LOBBY, 0, 0, 0, 0.0));
		assertNull(h.live());
		s.set(run(F7, RunPhase.CLEARING, 0, 0, 0, 0.0));
		assertTrue(h.live().width() <= wide);
	}

	@Test
	void alertPlaysTheSoftSoundUnlessSoundIsOff() {
		AtomicReference<DungeonState> s = new AtomicReference<>();
		Config config = new Config();
		java.util.List<Float> played = new java.util.ArrayList<>();
		ScoreHud h = new ScoreHud(config, s::get, new SplitBests(), new Alerts(PLAIN), (sev, vol) -> {
			assertEquals(dev.dungeonkit.core.alerts.Severity.INFO, sev);
			played.add(vol);
		}, () -> 1_000L, WIDTH, PLAIN);
		h.onState(run(F7, RunPhase.LOBBY, 0, 0, 0, 0.0));
		h.onState(clearing(50, 0));
		h.onState(clearing(90, 2)); // S
		assertEquals(java.util.List.of(0.7f), played);
		config.feature(ScoreHud.SPEC.id()).orElseThrow().options().set("sound", false);
		h.onState(clearing(100, 5)); // S+, silent
		assertEquals(1, played.size());
	}

	@Test
	void alertsOncePerThresholdPerRun() {
		AtomicReference<DungeonState> s = new AtomicReference<>();
		Alerts alerts = new Alerts(PLAIN);
		ScoreHud h = hud(new Config(), s, alerts, PLAIN);
		h.onState(run(F7, RunPhase.LOBBY, 0, 0, 0, 0.0));
		h.onState(clearing(50, 0)); // 230: first known, nothing reached
		assertFalse(alerts.visible(1_000));
		h.onState(clearing(90, 2)); // 288: S
		assertTrue(alerts.visible(1_000));
		assertEquals("S reached", alerts.title());
		assertEquals(ScoreHud.alertSubtitle(ScoreTables.S), alerts.subtitle());
		assertEquals(Theme.TIER_S, alerts.colour());
		assertEquals(dev.dungeonkit.ui.Sigil.SEAL, alerts.sigil());
		alerts.clear();
		h.onState(clearing(91, 2));
		assertFalse(alerts.visible(1_000), "S is not repeated");
		h.onState(clearing(100, 5)); // 305: S+
		assertEquals("S+ reached", alerts.title());
		assertEquals(Theme.TIER_S_PLUS, alerts.colour());
	}

	@Test
	void requeueStartsFreshAlerts() {
		Alerts alerts = new Alerts(PLAIN);
		ScoreHud h = hud(new Config(), new AtomicReference<>(), alerts, PLAIN);
		h.onState(clearing(50, 0));
		h.onState(clearing(100, 5));
		alerts.clear();
		h.onState(run(F7, RunPhase.LOBBY, 0, 0, 0, 0.0));
		h.onState(clearing(50, 0));
		h.onState(clearing(90, 2));
		assertEquals("S reached", alerts.title());
	}

	@Test
	void leavingAndRejoiningLateDoesNotAlert() {
		Alerts alerts = new Alerts(PLAIN);
		ScoreHud h = hud(new Config(), new AtomicReference<>(), alerts, PLAIN);
		h.onState(clearing(50, 0));
		h.onState(DungeonState.OUTSIDE);
		h.onState(clearing(100, 5)); // reconnect into an S+ run
		assertFalse(alerts.visible(1_000));
	}

	@Test
	void alertOptionOffOrFeatureOffMeansNoAlert() {
		Config config = new Config();
		Alerts alerts = new Alerts(PLAIN);
		ScoreHud h = hud(config, new AtomicReference<>(), alerts, PLAIN);
		config.feature(ScoreHud.SPEC.id()).orElseThrow().options().set(ScoreHud.ALERTS_KEY, false);
		h.onState(clearing(50, 0));
		h.onState(clearing(90, 2));
		assertFalse(alerts.visible(1_000));

		Config config2 = new Config();
		Alerts alerts2 = new Alerts(PLAIN);
		ScoreHud h2 = hud(config2, new AtomicReference<>(), alerts2, PLAIN);
		config2.feature(ScoreHud.SPEC.id()).orElseThrow().setEnabled(false);
		h2.onState(clearing(50, 0));
		h2.onState(clearing(90, 2));
		assertFalse(alerts2.visible(1_000));
	}

	@Test
	void noAlertAfterTheRunEnds() {
		Alerts alerts = new Alerts(PLAIN);
		ScoreHud h = hud(new Config(), new AtomicReference<>(), alerts, PLAIN);
		h.onState(clearing(50, 0));
		h.onState(run(F7, RunPhase.END, 100, 5, 40, 100.0));
		assertFalse(alerts.visible(1_000));
	}

	@Test
	void alertSampleIsTheSPlusAlert() {
		var sample = new ScoreHud(new Config(), () -> DungeonState.OUTSIDE, null, () -> 0L, WIDTH, PLAIN).alertSample(null);
		assertEquals("S+ reached", sample.title());
		assertEquals("Estimate is 300 or more", sample.subtitle().text());
		assertEquals(dev.dungeonkit.ui.Sigil.SEAL, sample.sigil());
		assertEquals(Theme.TIER_S_PLUS, sample.colour());
		assertEquals(dev.dungeonkit.core.alerts.Severity.INFO, sample.severity());
	}

	@Test
	void theAlertPreviewFollowsItsOption() {
		Config c = new Config();
		ScoreHud h = new ScoreHud(c, () -> DungeonState.OUTSIDE, null, () -> 0L, WIDTH, PLAIN);
		var options = c.feature(ScoreHud.SPEC.id()).orElseThrow().options();
		assertEquals(ScoreHud.SPEED_TITLE, h.alertSample(ScoreHud.SPEED_KEY).title());
		assertEquals("S+ reached", h.alertSample(ScoreHud.ALERTS_KEY).title());
		assertNull(h.alertSample("volume"));
		options.set(ScoreHud.SPEED_KEY, false);
		assertEquals("S+ reached", h.alertSample(null).title());
		options.set(ScoreHud.ALERTS_KEY, false);
		assertNull(h.alertSample(null));
		options.set(ScoreHud.SPEED_KEY, true);
		assertEquals(ScoreHud.SPEED_TITLE, h.alertSample(null).title(), "the one that is on");
		assertEquals("Full points until 14:00", h.alertSample(null).subtitle().text());
	}

	/** 230 points on {@code floor}, so the S and S+ alerts stay out of it. */
	private static DungeonState timed(Floor floor, RunPhase phase, int elapsed) {
		return new DungeonState(true, true, Optional.of(floor), phase, OptionalInt.of(50), OptionalInt.of(elapsed),
				List.of(), Optional.empty(), OptionalInt.of(40), OptionalDouble.of(100), OptionalInt.of(0),
				OptionalInt.of(0), OptionalInt.of(1), List.of(SOLVED), 0, false, false, false, Optional.empty(),
				Optional.empty(), OptionalInt.empty(), Optional.empty());
	}

	@Test
	void speedWarningComesOncePerRunWithItsSound() {
		List<Float> played = new java.util.ArrayList<>();
		Alerts alerts = new Alerts(PLAIN);
		ScoreHud h = new ScoreHud(new Config(), () -> null, new SplitBests(), alerts, (sev, vol) -> {
			assertEquals(dev.dungeonkit.core.alerts.Severity.WARNING, sev);
			played.add(vol);
		}, () -> 1_000L, WIDTH, PLAIN);
		h.onState(timed(F7, RunPhase.CLEARING, 779));
		assertFalse(alerts.visible(1_000));
		h.onState(timed(F7, RunPhase.CLEARING, 780));
		assertTrue(alerts.visible(1_000));
		assertEquals(ScoreHud.SPEED_TITLE, alerts.title());
		assertEquals("Full points until 14:00", alerts.subtitle());
		assertEquals(Theme.WARNING, alerts.colour());
		assertEquals(dev.dungeonkit.ui.Sigil.SPEED, alerts.sigil());
		alerts.clear();
		h.onState(timed(F7, RunPhase.CLEARING, 781));
		assertFalse(alerts.visible(1_000));
		assertEquals(1, played.size());

		Floor m4 = new Floor(true, 4);
		h.onState(timed(m4, RunPhase.LOBBY, 0)); // requeued straight into the next run
		h.onState(timed(m4, RunPhase.CLEARING, 1));
		h.onState(timed(m4, RunPhase.CLEARING, 420));
		assertEquals("Full points until 8:00", alerts.subtitle());
		alerts.clear();
		h.onState(DungeonState.OUTSIDE);
		h.onState(timed(m4, RunPhase.CLEARING, 430)); // back in the same run
		assertFalse(alerts.visible(1_000));
		assertEquals(2, played.size());
	}

	/** Boss room at 6:40, then a fight of five minutes. */
	public static SplitTimes wonF7() {
		return SplitTimes.NONE.with(Split.BLOOD_OPEN, 60_000).with(Split.BLOOD_CLEARED, 150_000).with(Split.BOSS, 400_000)
				.with(Split.STORM, 460_000).with(Split.GOLDOR, 520_000).with(Split.NECRON, 600_000).with(Split.END, 700_000);
	}

	@Test
	void withABestFightTheWarningIsAboutTheBossRoom() {
		SplitBests bests = new SplitBests();
		Alerts alerts = new Alerts(PLAIN);
		ScoreHud h = new ScoreHud(new Config(), () -> null, bests, alerts, null, () -> 1_000L, WIDTH, PLAIN);
		assertEquals("Full points until 14:00", h.alertSample(ScoreHud.SPEED_KEY).subtitle().text());
		bests.record(F7, wonF7());
		h.onState(timed(F7, RunPhase.CLEARING, 479));
		assertFalse(alerts.visible(1_000));
		h.onState(timed(F7, RunPhase.CLEARING, 480));
		assertEquals("Enter boss by 9:00", alerts.title());
		assertEquals("Your best fight then keeps full speed", alerts.subtitle());
		assertEquals(Theme.WARNING, alerts.colour());
		assertEquals(dev.dungeonkit.ui.Sigil.SPEED, alerts.sigil());
		assertEquals(alerts.title(), h.alertSample(ScoreHud.SPEED_KEY).title(), "the card shows what would come");
		assertEquals(alerts.subtitle(), h.alertSample(ScoreHud.SPEED_KEY).subtitle().text());
		alerts.clear();
		h.onState(timed(F7, RunPhase.CLEARING, 780));
		assertFalse(alerts.visible(1_000));
	}

	@Test
	void speedWarningHasItsOwnOptionAndIsNotReplayed() {
		Config config = new Config();
		Alerts alerts = new Alerts(PLAIN);
		ScoreHud h = hud(config, new AtomicReference<>(), alerts, PLAIN);
		var feature = config.feature(ScoreHud.SPEC.id()).orElseThrow();
		h.onState(timed(F7, RunPhase.CLEARING, 700));
		feature.options().set(ScoreHud.SPEED_KEY, false);
		h.onState(timed(F7, RunPhase.CLEARING, 780));
		assertFalse(alerts.visible(1_000));
		feature.options().set(ScoreHud.SPEED_KEY, true);
		h.onState(timed(F7, RunPhase.CLEARING, 790));
		assertFalse(alerts.visible(1_000), "switched on after the moment");

		h.onState(DungeonState.OUTSIDE);
		feature.options().set(ScoreHud.ALERTS_KEY, false);
		h.onState(timed(F7, RunPhase.CLEARING, 700));
		h.onState(timed(F7, RunPhase.CLEARING, 780));
		assertTrue(alerts.visible(1_000), "doesn't hang on the S and S+ alerts");
		alerts.clear();

		h.onState(DungeonState.OUTSIDE);
		feature.setEnabled(false);
		h.onState(timed(F7, RunPhase.CLEARING, 700));
		h.onState(timed(F7, RunPhase.CLEARING, 780));
		assertFalse(alerts.visible(1_000), "feature off");
	}

	@Test
	void partsAndTheTotalCountToTheirNewValue() {
		AtomicLong clock = new AtomicLong(0);
		AtomicReference<DungeonState> s = new AtomicReference<>(clearing(40, 0));
		ScoreHud h = new ScoreHud(new Config(), s::get, null, clock::get, WIDTH, PLAIN);
		Panel before = h.live();
		String totalBefore = before.hero().shownValue();
		String skillBefore = before.rowAt(ScoreHud.ROW_SKILL).shownValue();
		s.set(clearing(100, 5));
		Panel p = h.live();
		assertEquals(skillBefore, p.rowAt(ScoreHud.ROW_SKILL).shownValue(), "counts from the old value");
		assertEquals(totalBefore, p.hero().shownValue(), "also when what is missing beside it changes");
		clock.set(Theme.MOTION_MOVE_MS);
		assertEquals("100", h.live().rowAt(ScoreHud.ROW_SKILL).shownValue());
		assertEquals("305", h.live().hero().shownValue());
	}
}
