package dev.dungeonkit.feature.weirdos;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

import dev.dungeonkit.core.alerts.Severity;
import dev.dungeonkit.core.config.Category;
import dev.dungeonkit.core.config.Config;
import dev.dungeonkit.core.config.FeatureSettings;
import dev.dungeonkit.core.dungeon.DungeonState;
import dev.dungeonkit.core.dungeon.RunPhase;
import dev.dungeonkit.core.model.Floor;
import dev.dungeonkit.core.model.Puzzle;
import dev.dungeonkit.core.Samples;
import dev.dungeonkit.core.puzzle.weirdos.WeirdoChests;
import dev.dungeonkit.core.puzzle.weirdos.WeirdoChests.NamedEntity;
import dev.dungeonkit.core.puzzle.weirdos.WeirdoChests.Spot;
import dev.dungeonkit.ui.WorldHighlight;
import dev.dungeonkit.core.hud.HudStack;
import dev.dungeonkit.ui.Alerts;
import dev.dungeonkit.ui.Panel;
import dev.dungeonkit.ui.Theme;
import dev.dungeonkit.ui.UiPrefs;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.OptionalDouble;
import java.util.OptionalInt;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicLong;
import java.util.concurrent.atomic.AtomicReference;
import org.junit.jupiter.api.Test;

class ThreeWeirdosFeatureTest {
	private static final Floor F3 = new Floor(false, 3);
	private static final String BAXTER = "§e[NPC] §cBaxter§f: One of us is telling the truth!";
	private static final String HOPE = "§e[NPC] §cHope§f: The reward is not in my chest!";

	private record Played(Severity severity, float volume) {}

	private final Config config = new Config();
	private final Alerts alerts = new Alerts(UiPrefs.fixed(false, false));
	private final List<Played> played = new ArrayList<>();
	private final AtomicReference<DungeonState> state = new AtomicReference<>(DungeonState.OUTSIDE);
	private final AtomicBoolean colourblind = new AtomicBoolean();
	private final AtomicInteger measures = new AtomicInteger();
	private final AtomicLong clock = new AtomicLong(1_000);
	private final ThreeWeirdosFeature feature = new ThreeWeirdosFeature(config, state::get, alerts,
			(s, v) -> played.add(new Played(s, v)), clock::get, s -> {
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

	private static DungeonState at(Floor floor, RunPhase phase, List<Puzzle> puzzles) {
		return new DungeonState(true, true, Optional.of(floor), phase, OptionalInt.of(30), OptionalInt.of(200),
				List.of(), Optional.empty(), OptionalInt.empty(), OptionalDouble.empty(), OptionalInt.empty(),
				OptionalInt.empty(), OptionalInt.of(3), puzzles, 0, false, false, false, Optional.empty(),
				Optional.empty(),
				OptionalInt.empty(), Optional.empty());
	}

	private static DungeonState clearing() {
		return at(F3, RunPhase.CLEARING, List.of(new Puzzle("Three Weirdos", Puzzle.State.PENDING)));
	}

	private void feed(DungeonState s) {
		state.set(s);
		feature.onState(s);
	}

	private FeatureSettings settings() {
		return config.feature(ThreeWeirdosFeature.SPEC.id()).orElseThrow();
	}

	@Test
	void specIsAPuzzleFeatureWithAlertAndSoundOptions() {
		assertEquals(Category.PUZZLES, ThreeWeirdosFeature.SPEC.category());
		assertTrue(ThreeWeirdosFeature.SPEC.enabledByDefault());
		List<String> keys = ThreeWeirdosFeature.SPEC.options().stream().map(o -> o.key()).toList();
		assertEquals(List.of("chest_highlight", "mark_wrong", "alert", "sound", "volume"), keys);
		assertEquals(HudStack.COLUMN, feature.defaultPosition());
	}

	@Test
	void thePanelGrowsWithTheClock() {
		feed(clearing());
		feature.onChatLine(Samples.lines("chat_weirdos.txt").get(0));
		int one = feature.live().height();
		feature.onChatLine(Samples.lines("chat_weirdos.txt").get(1));
		assertEquals(one, feature.live().height());
		clock.addAndGet(Theme.MOTION_MOVE_MS);
		assertEquals(one + Theme.LINE_HEIGHT + Theme.ROW_GAP, feature.live().height());
	}

	@Test
	void hiddenUntilAnNpcSpeaks() {
		assertNull(feature.live(), "outside");
		feed(clearing());
		assertNull(feature.live(), "in the run, nobody heard yet");
	}

	@Test
	void sampleRoomShowsAnswerAlertAndSound() {
		feed(clearing());
		List<String> lines = Samples.lines("chat_weirdos.txt");
		feature.onChatLine(lines.get(0));
		Panel p = feature.live();
		assertNotNull(p);
		assertEquals(Theme.UNKNOWN, p.status());
		assertEquals(Theme.TEXT_MUTED, p.statusColour());
		assertEquals("Wrong", p.rowAt(0).shownValue());
		assertFalse(alerts.visible(1_000));

		feature.onChatLine(lines.get(1));
		feature.onChatLine(lines.get(2));
		p = feature.live();
		assertEquals("Hope", p.status());
		assertEquals(Theme.SUCCESS, p.statusColour());
		assertEquals(3, p.rowCount());
		assertEquals("Hope", p.rowAt(1).label());
		assertEquals("Correct", p.rowAt(1).shownValue());
		assertEquals(Theme.SUCCESS, p.rowAt(1).shownColour());
		assertEquals(Theme.TEXT_MUTED, p.rowAt(2).labelColour(), "wrong NPC's name dims");
		assertEquals(Theme.DANGER, p.rowAt(2).shownColour());

		assertTrue(alerts.visible(1_000));
		assertEquals("Open Hope's chest", alerts.title());
		assertEquals(dev.dungeonkit.ui.Sigil.WEIRDOS, alerts.sigil());
		assertEquals("The reward is inside", alerts.subtitle());
		assertEquals(List.of(new Played(Severity.INFO, 0.7f)), played);

		feature.onChatLine(lines.get(3)); // PUZZLE SOLVED
		assertNull(feature.live(), "hidden once solved");
	}

	@Test
	void tabListSolvedRowEndsThePuzzle() {
		feed(clearing());
		feature.onChatLine(HOPE);
		assertNotNull(feature.live());
		feed(at(F3, RunPhase.CLEARING, List.of(new Puzzle("Three Weirdos", Puzzle.State.SOLVED))));
		assertNull(feature.live());
	}

	@Test
	void linesOutsideAnActiveRunAreIgnored() {
		feature.onChatLine(HOPE);
		feed(at(F3, RunPhase.LOBBY, List.of()));
		feature.onChatLine(HOPE);
		feed(clearing());
		assertNull(feature.live());
		assertTrue(played.isEmpty());
	}

	@Test
	void featureOffSolvesNothing() {
		settings().setEnabled(false);
		feed(clearing());
		feature.onChatLine(HOPE);
		settings().setEnabled(true);
		assertNull(feature.live());
		assertFalse(alerts.visible(1_000));
	}

	@Test
	void alertOffStillShowsThePanelSilently() {
		settings().options().set("alert", false);
		feed(clearing());
		feature.onChatLine(HOPE);
		assertFalse(alerts.visible(1_000));
		assertTrue(played.isEmpty());
		assertEquals("Hope", feature.live().status());
	}

	@Test
	void soundOffShowsTitleOnly() {
		settings().options().set("sound", false);
		feed(clearing());
		feature.onChatLine(HOPE);
		assertTrue(alerts.visible(1_000));
		assertTrue(played.isEmpty());
	}

	@Test
	void resetsOnLeavingAndOnRequeue() {
		feed(clearing());
		feature.onChatLine(HOPE);
		feed(DungeonState.OUTSIDE);
		feed(clearing());
		assertNull(feature.live(), "left and came back");

		feature.onChatLine(HOPE);
		feed(at(F3, RunPhase.LOBBY, List.of()));
		feed(clearing());
		assertNull(feature.live(), "requeue");
	}

	/** The party left it unsolved: the tab list keeps it open, but there is no way back. */
	@Test
	void theBossEndsAPuzzleLeftOpen() {
		for (RunPhase phase : List.of(RunPhase.BOSS, RunPhase.END)) {
			feed(clearing());
			feature.onChatLine(HOPE);
			assertNotNull(feature.live());
			feed(at(F3, phase, clearing().puzzles()));
			assertNull(feature.live(), phase + "");
			assertTrue(feature.highlights().isEmpty());
		}
	}

	@Test
	void colourblindUsesGlyphsAndSafeColours() {
		colourblind.set(true);
		feed(clearing());
		feature.onChatLine(BAXTER);
		feature.onChatLine(HOPE);
		Panel p = feature.live();
		assertEquals(Theme.SUCCESS_CB, p.statusColour());
		assertEquals(Theme.verdictPrefix(false, true) + "Wrong", p.rowAt(0).shownValue());
		assertEquals(Theme.DANGER_CB, p.rowAt(0).shownColour());
		assertEquals(Theme.verdictPrefix(true, true) + "Correct", p.rowAt(1).shownValue());
		assertEquals(Theme.SUCCESS_CB, alerts.colour());
	}

	@Test
	void unchangedFramesMeasureNothing() {
		feed(clearing());
		feature.onChatLine(BAXTER);
		feature.onChatLine(HOPE);
		feature.live();
		int before = measures.get();
		for (int i = 0; i < 100; i++) feature.live();
		assertEquals(before, measures.get());
	}

	@Test
	void previewShowsASolvedRoomAndFollowsColourblind() {
		Panel p = feature.preview();
		assertEquals("Hope", p.status());
		assertEquals(3, p.rowCount());
		assertEquals("Correct", p.rowAt(1).shownValue());
		colourblind.set(true);
		p = feature.preview();
		assertEquals(Theme.verdictPrefix(true, true) + "Correct", p.rowAt(1).shownValue());
	}

	@Test
	void alertSampleNamesThePreviewAnswerInTheCurrentPalette() {
		var sample = feature.alertSample();
		assertEquals("Open Hope's chest", sample.title());
		assertEquals(dev.dungeonkit.ui.Sigil.WEIRDOS, sample.sigil());
		assertEquals("The reward is inside", sample.subtitle().text());
		assertEquals(Theme.SUCCESS, sample.colour());
		assertEquals(Severity.INFO, sample.severity());
		colourblind.set(true);
		assertEquals(Theme.SUCCESS_CB, feature.alertSample().colour());
	}

	@Test
	void theAlertPreviewFollowsItsOption() {
		settings().options().set(ThreeWeirdosFeature.ALERT_KEY, false);
		assertNull(feature.alertSample());
	}

	// # synthetic room: NPC name tags two blocks over the villager, each chest one block in front (+z).
	private static final List<NamedEntity> ROOM = List.of(new NamedEntity("§cBaxter", 10, 66, 20),
			new NamedEntity("§cHope", 12, 66, 20), new NamedEntity("§cArdis", 14, 66, 20));
	private static final Set<Spot> CHESTS = Set.of(new Spot(10, 64, 21), new Spot(12, 64, 21), new Spot(14, 64, 21));
	private static final WeirdoChests.ChestTest WORLD = (x, y, z) -> CHESTS.contains(new Spot(x, y, z));

	private void solveSampleRoom() {
		feed(clearing());
		List<String> lines = Samples.lines("chat_weirdos.txt");
		for (int i = 0; i < 3; i++) feature.onChatLine(lines.get(i));
	}

	@Test
	void noScanOrHighlightUntilTheAnswerIsKnown() {
		assertFalse(feature.scanDue(0), "outside");
		feed(clearing());
		feature.onChatLine(BAXTER);
		assertFalse(feature.scanDue(0), "an NPC spoke, no answer yet");
		assertTrue(feature.highlights().isEmpty());
	}

	@Test
	void answerKnownScansOnceFoundAndHighlightsTheRightChest() {
		solveSampleRoom();
		assertTrue(feature.scanDue(0));
		assertTrue(feature.highlights().isEmpty(), "known, not found yet");
		feature.scan(0, ROOM, WORLD);
		assertFalse(feature.scanDue(100), "found: scanning stops");

		List<WorldHighlight> h = feature.highlights();
		assertEquals(1, h.size(), "only the right chest by default");
		WorldHighlight right = h.get(0);
		assertEquals(WorldHighlight.chest(12, 64, 21, Theme.SUCCESS, true), right);
		assertEquals(Theme.argb(Theme.HIGHLIGHT_FILL_ALPHA, Theme.SUCCESS), right.fill());
		assertSame(h, feature.highlights(), "unchanged frame: same list, nothing rebuilt");

		feature.onChatLine(Samples.lines("chat_weirdos.txt").get(3)); // PUZZLE SOLVED
		assertTrue(feature.highlights().isEmpty(), "gone once solved");
		assertFalse(feature.scanDue(200));
	}

	@Test
	void npcNotLoadedYetIsRetriedEverySecond() {
		solveSampleRoom();
		feature.scan(0, List.of(), WORLD);
		assertFalse(feature.scanDue(WeirdoChests.RESCAN_TICKS - 1));
		assertTrue(feature.scanDue(WeirdoChests.RESCAN_TICKS));
		feature.scan(WeirdoChests.RESCAN_TICKS, ROOM, WORLD);
		assertEquals(1, feature.highlights().size());
	}

	@Test
	void markWrongChestsAddsOutlineOnlyDangerBoxes() {
		settings().options().set("mark_wrong", true);
		solveSampleRoom();
		feature.scan(0, ROOM, WORLD);
		List<WorldHighlight> h = feature.highlights();
		assertEquals(3, h.size());
		assertEquals(WorldHighlight.chest(10, 64, 21, Theme.DANGER, false), h.get(0), "Baxter");
		assertTrue(h.get(1).filled(), "Hope, the right one");
		assertFalse(h.get(2).filled(), "Ardis: shape differs, not only colour");
	}

	@Test
	void colourblindSwapsTheHighlightColour() {
		solveSampleRoom();
		feature.scan(0, ROOM, WORLD);
		colourblind.set(true);
		assertEquals(Theme.SUCCESS_CB, feature.highlights().get(0).outline());
	}

	@Test
	void highlightOffOrFeatureOffDrawsAndScansNothing() {
		solveSampleRoom();
		feature.scan(0, ROOM, WORLD);
		settings().options().set("chest_highlight", false);
		assertTrue(feature.highlights().isEmpty());
		assertFalse(feature.scanDue(500));
		settings().options().set("chest_highlight", true);
		assertEquals(1, feature.highlights().size(), "back on: the chest is still known");
		settings().setEnabled(false);
		assertTrue(feature.highlights().isEmpty());
	}

	@Test
	void leavingForgetsTheChest() {
		solveSampleRoom();
		feature.scan(0, ROOM, WORLD);
		feed(DungeonState.OUTSIDE);
		assertTrue(feature.highlights().isEmpty());
		feed(clearing());
		feature.onChatLine(HOPE);
		assertTrue(feature.highlights().isEmpty(), "new room: the old chest is not reused");
		assertTrue(feature.scanDue(1), "and the new one is looked for at once");
	}
}
