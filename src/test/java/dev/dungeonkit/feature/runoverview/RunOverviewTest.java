package dev.dungeonkit.feature.runoverview;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import dev.dungeonkit.core.config.Config;
import dev.dungeonkit.core.dungeon.DungeonState;
import dev.dungeonkit.core.dungeon.RunPhase;
import dev.dungeonkit.core.model.Floor;
import dev.dungeonkit.feature.score.ScoreHud;
import dev.dungeonkit.ui.HudEditorTest;
import dev.dungeonkit.ui.Look;
import dev.dungeonkit.ui.Panel;
import dev.dungeonkit.ui.Theme;
import dev.dungeonkit.ui.UiPrefs;
import java.util.List;
import java.util.Optional;
import java.util.OptionalDouble;
import java.util.OptionalInt;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicLong;
import java.util.concurrent.atomic.AtomicReference;
import java.util.function.ToIntFunction;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

class RunOverviewTest {
	@AfterEach
	void cryptlightAgain() {
		Look.use(Look.CRYPTLIGHT);
	}

	private static final ToIntFunction<String> WIDTH = s -> s.length() * 6;
	private static final int CLEARED = 0, SECRETS = 1, CRYPTS = 2, DEATHS = 3;

	private static DungeonState state(Floor floor, RunPhase phase, OptionalInt crypts, OptionalInt deaths, int secs) {
		return state(floor, phase, crypts, deaths, secs, 10);
	}

	private static DungeonState state(Floor floor, RunPhase phase, OptionalInt crypts, OptionalInt deaths, int secs,
			int secrets) {
		return new DungeonState(true, true, Optional.ofNullable(floor), phase, OptionalInt.of(40), secs < 0 ? OptionalInt.empty() : OptionalInt.of(secs),
				List.of(), Optional.empty(), OptionalInt.of(secrets), OptionalDouble.of(25), crypts, deaths,
				OptionalInt.empty(), List.of(), 0, false, false, false, Optional.empty(),
				Optional.empty(), OptionalInt.empty(),
				Optional.empty());
	}

	private static DungeonState counts(int crypts, int deaths) {
		return state(new Floor(false, 5), RunPhase.CLEARING, OptionalInt.of(crypts), OptionalInt.of(deaths), 90);
	}

	private static Panel live(DungeonState s, boolean colourblind) {
		return new RunOverview(new Config(), () -> s, WIDTH, UiPrefs.fixed(false, colourblind)).live();
	}

	@Test
	void cryptsUnderTargetAreWarning() {
		for (int n : new int[] {0, 1, 4}) {
			Panel.Row r = live(counts(n, 0), false).rowAt(CRYPTS);
			assertEquals(Integer.toString(n), r.shownValue());
			assertEquals(Theme.WARNING, r.shownColour());
		}
	}

	@Test
	void cryptsAtOrAboveTargetAreSuccess() {
		for (int n : new int[] {5, 6, 12}) {
			Panel.Row r = live(counts(n, 0), false).rowAt(CRYPTS);
			assertEquals(Integer.toString(n), r.shownValue(), "no glyph outside colourblind mode");
			assertEquals(Theme.SUCCESS, r.shownColour());
		}
	}

	@Test
	void cryptsColourblindUseBlueAndUpGlyph() {
		Panel.Row met = live(counts(5, 0), true).rowAt(CRYPTS);
		assertEquals(Theme.GLYPH_GOOD + " 5", met.shownValue());
		assertEquals(Theme.SUCCESS_CB, met.shownColour());
		Panel.Row low = live(counts(2, 0), true).rowAt(CRYPTS);
		assertEquals("2", low.shownValue());
		assertEquals(Theme.WARNING, low.shownColour());
	}

	@Test
	void zeroDeathsArePlain() {
		Panel.Row r = live(counts(5, 0), true).rowAt(DEATHS);
		assertEquals("0", r.shownValue());
		assertEquals(Theme.TEXT_PRIMARY, r.shownColour());
	}

	@Test
	void deathsAboveZeroAreDanger() {
		Panel.Row r = live(counts(5, 2), false).rowAt(DEATHS);
		assertEquals("2", r.shownValue());
		assertEquals(Theme.DANGER, r.shownColour());
	}

	@Test
	void deathsColourblindUseOrangeAndDownGlyph() {
		Panel.Row r = live(counts(5, 1), true).rowAt(DEATHS);
		assertEquals(Theme.GLYPH_BAD + " 1", r.shownValue());
		assertEquals(Theme.DANGER_CB, r.shownColour());
	}

	@Test
	void unknownCountsStayMutedDash() {
		Panel p = live(state(new Floor(false, 1), RunPhase.CLEARING, OptionalInt.empty(), OptionalInt.empty(), 5), true);
		assertEquals(Theme.UNKNOWN, p.rowAt(CRYPTS).shownValue());
		assertEquals(Theme.TEXT_MUTED, p.rowAt(CRYPTS).shownColour());
		assertEquals(Theme.UNKNOWN, p.rowAt(DEATHS).shownValue());
		assertEquals(Theme.TEXT_MUTED, p.rowAt(DEATHS).shownColour());
	}

	@Test
	void rowReuseDoesNotLeakColourIntoTheNextState() {
		AtomicReference<DungeonState> s = new AtomicReference<>(counts(5, 3));
		RunOverview ro = new RunOverview(new Config(), s::get, WIDTH, UiPrefs.fixed(false, false));
		ro.live();
		s.set(state(new Floor(false, 5), RunPhase.CLEARING, OptionalInt.empty(), OptionalInt.of(0), 95));
		Panel p = ro.live();
		assertEquals(Theme.TEXT_MUTED, p.rowAt(CRYPTS).shownColour());
		assertEquals(Theme.TEXT_PRIMARY, p.rowAt(DEATHS).shownColour());
	}

	@Test
	void colourblindToggleRebuildsLiveRowsWithoutANewState() {
		AtomicBoolean cb = new AtomicBoolean(false);
		UiPrefs prefs = prefs(cb);
		DungeonState s = counts(5, 1);
		RunOverview ro = new RunOverview(new Config(), () -> s, WIDTH, prefs);
		assertEquals("1", ro.live().rowAt(DEATHS).shownValue());
		cb.set(true);
		assertEquals(Theme.GLYPH_BAD + " 1", ro.live().rowAt(DEATHS).shownValue());
		assertEquals(Theme.DANGER_CB, ro.live().rowAt(DEATHS).shownColour());
		cb.set(false);
		assertEquals(Theme.DANGER, ro.live().rowAt(DEATHS).shownColour());
	}

	@Test
	void colourblindReadFromConfigByDefault() {
		Config config = new Config();
		DungeonState s = counts(5, 1);
		RunOverview ro = new RunOverview(config, () -> s, WIDTH);
		assertEquals(Theme.DANGER, ro.live().rowAt(DEATHS).shownColour());
		config.global().set(Config.COLOURBLIND, true);
		assertEquals(Theme.DANGER_CB, ro.live().rowAt(DEATHS).shownColour());
	}

	@Test
	void stillNoRemeasureWhileNothingChanges() {
		AtomicInteger measures = new AtomicInteger();
		ToIntFunction<String> counting = s -> {
			measures.incrementAndGet();
			return s.length() * 6;
		};
		DungeonState s = counts(5, 1);
		RunOverview ro = new RunOverview(new Config(), () -> s, counting, UiPrefs.fixed(false, true));
		ro.live();
		ro.preview();
		int after = measures.get();
		for (int i = 0; i < 100; i++) {
			ro.live();
			ro.preview();
		}
		assertEquals(after, measures.get());
	}

	@Test
	void previewShowsColourMeaningAndFollowsColourblind() {
		AtomicBoolean cb = new AtomicBoolean(false);
		RunOverview ro = new RunOverview(new Config(), () -> DungeonState.OUTSIDE, WIDTH, prefs(cb));
		Panel p = ro.preview();
		assertEquals(Theme.SUCCESS, p.rowAt(CRYPTS).shownColour());
		assertEquals(Theme.DANGER, p.rowAt(DEATHS).shownColour());
		int narrow = p.width();
		cb.set(true);
		p = ro.preview();
		assertEquals(Theme.GLYPH_GOOD + " 5", p.rowAt(CRYPTS).shownValue());
		assertEquals(Theme.DANGER_CB, p.rowAt(DEATHS).shownColour());
		cb.set(false);
		assertEquals(narrow, ro.preview().width(), "preview fits again once the glyphs are gone");
	}

	@Test
	void widthResetsOnADirectRequeue() {
		AtomicReference<DungeonState> s = new AtomicReference<>(
				state(new Floor(false, 7), RunPhase.END, OptionalInt.of(5), OptionalInt.of(12), 600, 12345));
		RunOverview ro = new RunOverview(new Config(), s::get, WIDTH, UiPrefs.fixed(false, false));
		int wide = ro.live().width();
		// Straight into the next run's lobby, never leaving the dungeon state.
		s.set(state(new Floor(false, 7), RunPhase.LOBBY, OptionalInt.of(0), OptionalInt.of(0), 1));
		assertTrue(ro.live().width() < wide, "new run starts narrow");
	}

	@Test
	void widthHeldWithinARun() {
		AtomicReference<DungeonState> s = new AtomicReference<>(
				state(new Floor(false, 7), RunPhase.CLEARING, OptionalInt.of(5), OptionalInt.of(12), 600, 12345));
		RunOverview ro = new RunOverview(new Config(), s::get, WIDTH, UiPrefs.fixed(false, false));
		int wide = ro.live().width();
		s.set(state(new Floor(false, 7), RunPhase.BOSS, OptionalInt.of(5), OptionalInt.of(0), 5));
		assertEquals(wide, ro.live().width(), "no shrink mid-run (no jitter)");
	}

	@Test
	void entranceAndMasterFloorCodes() {
		assertEquals("E", live(state(new Floor(false, 0), RunPhase.CLEARING, OptionalInt.empty(), OptionalInt.empty(), 1),
				false).status());
		Panel m = live(state(new Floor(true, 3), RunPhase.END, OptionalInt.of(5), OptionalInt.of(0), 1), false);
		assertNotNull(m);
		assertEquals("M3", m.status());
		assertEquals("Done", m.hero().label(), "END phase stays visible as Done");
	}

	@Test
	void theRunTimeIsTheBigNumberWithThePhaseBesideIt() {
		assertEquals("Clear", live(counts(5, 0), false).hero().label());
		assertEquals("1:30", live(counts(5, 0), false).hero().shownValue());
		assertEquals(Theme.UNKNOWN, live(state(null, RunPhase.LOBBY, OptionalInt.empty(), OptionalInt.empty(), -1), false)
				.hero().shownValue());
	}

	@Test
	void theFloorIsInTheHeaderAndAMutedDashUntilKnown() {
		Panel p = live(counts(5, 0), false);
		assertEquals("F5", p.status());
		assertEquals(Theme.TEXT_SECONDARY, p.statusColour());
		p = live(state(null, RunPhase.LOBBY, OptionalInt.empty(), OptionalInt.empty(), 0), false);
		assertEquals(Theme.UNKNOWN, p.status());
		assertEquals(Theme.TEXT_MUTED, p.statusColour());
	}

	private static UiPrefs prefs(AtomicBoolean colourblind) {
		return new UiPrefs() {
			@Override
			public boolean reduceMotion() {
				return false;
			}

			@Override
			public boolean colourblind() {
				return colourblind.get();
			}
		};
	}

	@Test
	void deathsAndCryptsCountToTheirNewValueWithAClock() {
		AtomicLong clock = new AtomicLong(0);
		AtomicReference<DungeonState> s = new AtomicReference<>(counts(0, 0));
		RunOverview ro = new RunOverview(new Config(), s::get, WIDTH, UiPrefs.fixed(false, false), clock::get);
		assertEquals("0", ro.live().rowAt(CRYPTS).shownValue(), "first value shows at once");
		s.set(counts(10, 0));
		Panel p = ro.live();
		assertEquals("0", p.rowAt(CRYPTS).shownValue(), "starts from the old value");
		assertEquals(Theme.SUCCESS, p.rowAt(CRYPTS).shownColour(), "colour is the final value's");
		clock.set(Theme.MOTION_MOVE_MS / 2);
		int mid = Integer.parseInt(ro.live().rowAt(CRYPTS).shownValue());
		assertTrue(mid > 0 && mid < 10, "in between: " + mid);
		clock.set(Theme.MOTION_MOVE_MS);
		assertEquals("10", ro.live().rowAt(CRYPTS).shownValue());
	}

	@Test
	void reduceMotionAndANewRunJump() {
		AtomicLong clock = new AtomicLong(0);
		AtomicReference<DungeonState> s = new AtomicReference<>(counts(0, 0));
		RunOverview reduced = new RunOverview(new Config(), s::get, WIDTH, UiPrefs.fixed(true, false), clock::get);
		reduced.live();
		s.set(counts(3, 0));
		assertEquals("3", reduced.live().rowAt(CRYPTS).shownValue());

		s.set(state(new Floor(false, 7), RunPhase.END, OptionalInt.of(9), OptionalInt.of(4), 600));
		RunOverview ro = new RunOverview(new Config(), s::get, WIDTH, UiPrefs.fixed(false, false), clock::get);
		ro.live();
		s.set(state(new Floor(false, 7), RunPhase.LOBBY, OptionalInt.of(0), OptionalInt.of(0), 1)); // requeue
		Panel p = ro.live();
		assertEquals("0", p.rowAt(CRYPTS).shownValue(), "the old run's number doesn't count down into the new one");
		assertEquals("0", p.rowAt(DEATHS).shownValue());
	}

	/** Vanilla letter widths, for what the Secrets row can hold (HudEditorTest.vanillaWidth has the whole list). */
	private static int vanilla(String s) {
		int w = 0;
		for (char c : s.toCharArray()) w += ".:il".indexOf(c) >= 0 ? (c == 'l' ? 3 : 2) : " ()t".indexOf(c) >= 0 ? 4 : c == '—' ? 9 : 6;
		return w;
	}

	private static DungeonState secrets(Floor floor, OptionalInt found, OptionalDouble pct) {
		return new DungeonState(true, true, Optional.ofNullable(floor), RunPhase.CLEARING, OptionalInt.of(40),
				OptionalInt.of(9), List.of(), Optional.empty(), found, pct, OptionalInt.of(0), OptionalInt.of(0),
				OptionalInt.empty(), List.of(), 0, false, false, false, Optional.empty(), Optional.empty(),
				OptionalInt.empty(), Optional.empty());
	}

	private static DungeonState secrets(int floor, int found, double pct) {
		return secrets(new Floor(false, floor), OptionalInt.of(found), OptionalDouble.of(pct));
	}

	/** F5 asks for 70% of the secrets: 10 are 25% of 40, so 28 are needed. */
	@Test
	void secretsShowHowManyTheFloorNeeds() {
		Panel.Row r = live(secrets(5, 10, 25), true).rowAt(SECRETS);
		assertEquals("10/28", r.shownValue());
		assertEquals(Theme.TEXT_PRIMARY, r.shownColour(), "no warning: every run starts short of it");
	}

	@Test
	void enoughSecretsAreSuccessWithAGlyphInColourblindMode() {
		for (int found : new int[] {28, 31}) {
			DungeonState s = secrets(5, found, found * 2.5);
			Panel.Row r = live(s, false).rowAt(SECRETS);
			assertEquals(found + "/28", r.shownValue());
			assertEquals(Theme.SUCCESS, r.shownColour());
			Panel.Row cb = live(s, true).rowAt(SECRETS);
			assertEquals(Theme.GLYPH_GOOD + " " + found + "/28", cb.shownValue());
			assertEquals(Theme.SUCCESS_CB, cb.shownColour());
		}
		assertEquals(Theme.TEXT_PRIMARY, live(secrets(5, 27, 67.5), false).rowAt(SECRETS).shownColour());
	}

	@Test
	void secretsWithoutAKnownTargetShowOnlyWhatIsKnown() {
		assertEquals("0 (0.0%)", live(secrets(7, 0, 0), false).rowAt(SECRETS).shownValue());
		assertEquals("10 (25%)", live(secrets(null, OptionalInt.of(10), OptionalDouble.of(25)), false)
				.rowAt(SECRETS).shownValue(), "what is needed depends on the floor");
		Floor f7 = new Floor(false, 7);
		assertEquals("10", live(secrets(f7, OptionalInt.of(10), OptionalDouble.empty()), false).rowAt(SECRETS).shownValue());
		assertEquals(Theme.UNKNOWN + " (34%)", live(secrets(f7, OptionalInt.empty(), OptionalDouble.of(34)), false)
				.rowAt(SECRETS).shownValue());
		Panel.Row none = live(secrets(f7, OptionalInt.empty(), OptionalDouble.empty()), false).rowAt(SECRETS);
		assertEquals(Theme.UNKNOWN, none.shownValue());
		assertEquals(Theme.TEXT_MUTED, none.shownColour());
	}

	/** Nothing read yet, none found, the target known, and met: the panel is as wide from the start, in both palettes. */
	@Test
	void theWidthStaysWhenTheTargetBecomesKnownAndIsMet() {
		for (boolean cb : new boolean[] {false, true}) {
			AtomicReference<DungeonState> s = new AtomicReference<>(
					secrets(new Floor(false, 7), OptionalInt.empty(), OptionalDouble.empty()));
			RunOverview ro = new RunOverview(new Config(), s::get, RunOverviewTest::vanilla, UiPrefs.fixed(false, cb));
			int width = ro.live().width();
			for (DungeonState next : List.of(secrets(7, 0, 0), secrets(7, 1, 1.9), secrets(7, 52, 100))) {
				s.set(next);
				assertEquals(width, ro.live().width(), ro.live().rowAt(SECRETS).shownValue() + ", colourblind " + cb);
			}
		}
	}

	@Test
	void secretsCountWithTheTargetAfterThem() {
		AtomicLong clock = new AtomicLong(0);
		AtomicReference<DungeonState> s = new AtomicReference<>(secrets(5, 10, 25));
		RunOverview ro = new RunOverview(new Config(), s::get, WIDTH, UiPrefs.fixed(false, false), clock::get);
		assertEquals("10/28", ro.live().rowAt(SECRETS).shownValue());
		s.set(secrets(5, 14, 35));
		assertEquals("10/28", ro.live().rowAt(SECRETS).shownValue());
		clock.set(Theme.MOTION_MOVE_MS);
		assertEquals("14/28", ro.live().rowAt(SECRETS).shownValue());
	}

	/** Both panels are on by default, so one number must not be two. */
	@Test
	void theScorePanelSaysTheSame() {
		for (boolean cb : new boolean[] {false, true}) {
			UiPrefs prefs = UiPrefs.fixed(false, cb);
			for (DungeonState s : List.of(secrets(5, 10, 25), secrets(5, 28, 70), secrets(7, 31, 68.9))) {
				Panel.Row run = new RunOverview(new Config(), () -> s, WIDTH, prefs).live().rowAt(SECRETS);
				Panel score = new ScoreHud(new Config(), () -> s, null, () -> 0L, WIDTH, prefs).live();
				Panel.Row other = score.rowAt(score.rowCount() - 1);
				assertEquals("Secrets", other.label());
				assertEquals(other.shownValue(), run.shownValue());
				assertEquals(other.shownColour(), run.shownColour());
			}
			Panel run = new RunOverview(new Config(), () -> DungeonState.OUTSIDE, WIDTH, prefs).preview();
			Panel score = new ScoreHud(new Config(), () -> DungeonState.OUTSIDE, null, () -> 0L, WIDTH, prefs).preview();
			assertEquals(score.rowAt(score.rowCount() - 1).shownValue(), run.rowAt(SECRETS).shownValue(), "previews");
		}
	}

	private static DungeonState at(RunPhase phase, int secs, int cleared, int found, double pct) {
		return new DungeonState(true, true, Optional.of(new Floor(false, 7)), phase, OptionalInt.of(cleared),
				secs < 0 ? OptionalInt.empty() : OptionalInt.of(secs), List.of(), Optional.empty(), OptionalInt.of(found),
				OptionalDouble.of(pct), OptionalInt.of(5), OptionalInt.of(3), OptionalInt.empty(), List.of(), 0, false, false,
				false, Optional.empty(), Optional.empty(), OptionalInt.empty(), Optional.empty());
	}

	/**
	 * At ten minutes the time gets a digit, and the phase has a longer word at some times than at others. At GUI scale 4 each px
	 * moves the panels beside it, at worst onto the chat. The preview is as wide, so the layout tests hold for the whole run.
	 */
	@Test
	void theWidthIsTheSameThroughAWholeRunInEveryTheme() {
		for (Look look : List.of(Look.CRYPTLIGHT, Look.VIGIL, Look.COMPETITIVE)) {
			Look.use(look);
			for (boolean cb : new boolean[] {false, true}) {
				AtomicReference<DungeonState> s = new AtomicReference<>(at(RunPhase.LOBBY, -1, 0, 0, 0));
				RunOverview ro = new RunOverview(new Config(), s::get, HudEditorTest::vanillaWidth, UiPrefs.fixed(false, cb));
				int width = ro.live().width();
				assertEquals(width, ro.preview().width(), "preview, " + look + ", colourblind " + cb);
				for (DungeonState next : List.of(at(RunPhase.LOBBY, 0, 0, 0, 0), at(RunPhase.CLEARING, 151, 45, 24, 53.3),
						at(RunPhase.CLEARING, 599, 98, 30, 66.7), at(RunPhase.CLEARING, 600, 98, 30, 66.7),
						at(RunPhase.BOSS, 900, 100, 45, 100), at(RunPhase.BOSS, 901, 100, 45, 100).withMimicKilled(),
						at(RunPhase.END, 3599, 100, 45, 100).withMimicKilled())) {
					s.set(next);
					Panel p = ro.live();
					assertEquals(width, p.width(), p.hero().shownValue() + " " + p.hero().label() + ", " + look + ", colourblind " + cb);
				}
			}
		}
	}

	/** Not a warning below it, not even in the boss: whether the sidebar has the boss room in it by then is open. */
	@Test
	void clearedIsSuccessOnceEverythingIs() {
		Panel.Row done = live(at(RunPhase.BOSS, 300, 100, 10, 25), false).rowAt(CLEARED);
		assertEquals("100%", done.shownValue());
		assertEquals(Theme.SUCCESS, done.shownColour());
		Panel.Row cb = live(at(RunPhase.BOSS, 300, 100, 10, 25), true).rowAt(CLEARED);
		assertEquals(Theme.GLYPH_GOOD + " 100%", cb.shownValue());
		assertEquals(Theme.SUCCESS_CB, cb.shownColour());
		Panel.Row short1 = live(at(RunPhase.BOSS, 300, 99, 10, 25), true).rowAt(CLEARED);
		assertEquals("99%", short1.shownValue());
		assertEquals(Theme.TEXT_PRIMARY, short1.shownColour());
	}

	/** Nobody asks a panel that is off for its content, so it doesn't see the run end. */
	@Test
	void switchedOnAgainInAnotherRunItDoesNotCountFromTheOldNumbers() {
		AtomicLong clock = new AtomicLong(0);
		AtomicReference<DungeonState> s = new AtomicReference<>(counts(12, 9));
		RunOverview ro = new RunOverview(new Config(), s::get, WIDTH, UiPrefs.fixed(false, false), clock::get);
		ro.live();
		clock.set(600_000);
		s.set(counts(1, 0));
		Panel p = ro.live();
		assertEquals("1", p.rowAt(CRYPTS).shownValue());
		assertEquals("0", p.rowAt(DEATHS).shownValue());
	}

	/**
	 * The Mimic has no row: at GUI scale 4 one more row would push Splits into a second column and an M7 panel onto the chat.
	 * Its 2 points are in Score's Bonus.
	 */
	@Test
	void theMimicHasNoRowOfItsOwn() {
		assertEquals(4, live(at(RunPhase.CLEARING, 200, 40, 10, 25).withMimicKilled(), false).rowCount());
	}
}
