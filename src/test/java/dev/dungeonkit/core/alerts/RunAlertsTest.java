package dev.dungeonkit.core.alerts;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import dev.dungeonkit.core.Samples;
import dev.dungeonkit.core.dungeon.DungeonState;
import dev.dungeonkit.core.dungeon.DungeonTracker;
import dev.dungeonkit.core.dungeon.RunPhase;
import dev.dungeonkit.core.model.Floor;
import dev.dungeonkit.core.parse.ChatEvent;
import dev.dungeonkit.core.parse.ScoreboardParser;
import dev.dungeonkit.core.splits.SplitStates;
import java.util.ArrayList;
import java.util.EnumSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import org.junit.jupiter.api.Test;

class RunAlertsTest {
	private static final DungeonState CLEARING = SplitStates.at(SplitStates.F7, RunPhase.CLEARING, 60, false, false);
	private static final DungeonState BOSS = SplitStates.at(SplitStates.F7, RunPhase.BOSS, 400, true, true);
	private static final ChatEvent WITHER_BY = new ChatEvent.KeyPickedUp(ChatEvent.KeyType.WITHER, Optional.of("Steve"));
	private static final ChatEvent WITHER_ANON = new ChatEvent.KeyPickedUp(ChatEvent.KeyType.WITHER, Optional.empty());
	private static final ChatEvent BLOOD_KEY = new ChatEvent.KeyPickedUp(ChatEvent.KeyType.BLOOD, Optional.of("Alex"));

	private static RunAlerts all() {
		RunAlerts a = new RunAlerts(k -> true, () -> "Me");
		a.onState(CLEARING);
		return a;
	}

	@Test
	void eachMomentHasItsAlert() {
		RunAlerts a = all();
		AlertSpec w = a.onChat(WITHER_BY, CLEARING, 0).orElseThrow();
		assertEquals(new AlertSpec(RunAlert.KEY, "Wither key", Subtitle.detail("Picked up by Steve"), AlertSpec.Tone.NEUTRAL), w);
		AlertSpec b = a.onChat(BLOOD_KEY, CLEARING, 10_000).orElseThrow();
		assertEquals("Blood key", b.title());
		assertEquals(AlertSpec.Tone.BLOOD, b.tone());
		assertEquals(RunAlert.BLOOD_OPENED, a.onChat(new ChatEvent.BloodOpened(), CLEARING, 0).orElseThrow().kind());
		AlertSpec last = a.onChat(new ChatEvent.BloodLastMobs(), CLEARING, 0).orElseThrow();
		assertEquals(new AlertSpec(RunAlert.LAST_BLOOD_MOBS, "Last blood mobs", Subtitle.explaining("No more will come"),
				AlertSpec.Tone.NEUTRAL), last);
		assertEquals(Severity.INFO, last.severity());
		AlertSpec watcher = a.onChat(new ChatEvent.BloodCleared(), CLEARING, 0).orElseThrow();
		assertEquals("Blood cleared", watcher.title());
		assertEquals(Severity.WARNING, watcher.severity());
		AlertSpec mimic = a.onChat(new ChatEvent.MimicKilled("Alex"), CLEARING, 0).orElseThrow();
		assertEquals("Mimic dead", mimic.title());
		assertEquals(Subtitle.detail("Called by Alex"), mimic.subtitle());
	}

	@Test
	void anonymousKeyHasNoSubtitle() {
		assertNull(all().onChat(WITHER_ANON, CLEARING, 0).orElseThrow().subtitle());
	}

	@Test
	void onceOnlyMomentsFireOncePerRun() {
		RunAlerts a = all();
		assertTrue(a.onChat(new ChatEvent.BloodOpened(), CLEARING, 0).isPresent());
		assertTrue(a.onChat(new ChatEvent.BloodOpened(), CLEARING, 1).isEmpty());
		assertTrue(a.onChat(new ChatEvent.BloodLastMobs(), CLEARING, 0).isPresent());
		assertTrue(a.onChat(new ChatEvent.BloodLastMobs(), CLEARING, 1).isEmpty());
		assertTrue(a.onChat(new ChatEvent.MimicKilled("A"), CLEARING, 0).isPresent());
		assertTrue(a.onChat(new ChatEvent.MimicKilled("B"), CLEARING, 0).isEmpty(), "two teammates' mods both call it");
		assertTrue(a.onChat(new ChatEvent.BloodCleared(), BOSS, 0).isPresent());
		assertTrue(a.onChat(new ChatEvent.BloodCleared(), BOSS, 0).isEmpty());
	}

	@Test
	void keyLinesForTheSamePickupCountOnce() {
		RunAlerts a = all();
		assertTrue(a.onChat(WITHER_BY, CLEARING, 1_000).isPresent());
		assertTrue(a.onChat(WITHER_ANON, CLEARING, 1_050).isEmpty());
		assertTrue(a.onChat(WITHER_ANON, CLEARING, 3_900).isEmpty(), "repeats don't extend the window");
		assertTrue(a.onChat(WITHER_BY, CLEARING, 1_000 + RunAlerts.KEY_REPEAT_MS).isPresent(), "a later key is new");
		assertTrue(a.onChat(WITHER_BY, CLEARING, 10).isPresent(), "a clock going backwards doesn't mute keys");
	}

	@Test
	void differentKeyTypesAreNotRepeats() {
		RunAlerts a = all();
		assertTrue(a.onChat(WITHER_BY, CLEARING, 0).isPresent());
		assertTrue(a.onChat(BLOOD_KEY, CLEARING, 10).isPresent());
	}

	@Test
	void silentOutsideAnActiveRun() {
		RunAlerts a = all();
		DungeonState lobby = SplitStates.at(SplitStates.F7, RunPhase.LOBBY, null, false, false);
		DungeonState end = SplitStates.at(SplitStates.F7, RunPhase.END, 500, true, true);
		assertTrue(a.onChat(new ChatEvent.BloodOpened(), lobby, 0).isEmpty());
		assertTrue(a.onChat(new ChatEvent.BloodOpened(), end, 0).isEmpty());
		assertTrue(a.onChat(new ChatEvent.BloodOpened(), DungeonState.OUTSIDE, 0).isEmpty());
		assertTrue(a.onChat(WITHER_BY, null, 0).isEmpty());
		assertTrue(a.onChat(new ChatEvent.BloodOpened(), CLEARING, 0).isPresent(), "not marked fired while silent");
	}

	@Test
	void ignoresUnrelatedEvents() {
		RunAlerts a = all();
		assertTrue(a.onChat(new ChatEvent.RunStarted(), CLEARING, 0).isEmpty());
		assertTrue(a.onChat(new ChatEvent.PlayerDied("Steve", "Zombie"), CLEARING, 0).isEmpty());
		assertTrue(a.onChat(new ChatEvent.BossDialogue("Maxor"), BOSS, 0).isEmpty());
	}

	@Test
	void togglesAreReadLiveAndDisabledMomentsStillCount() {
		Set<RunAlert> on = EnumSet.allOf(RunAlert.class);
		RunAlerts a = new RunAlerts(on::contains, () -> "Me");
		a.onState(CLEARING);
		on.remove(RunAlert.BLOOD_OPENED);
		assertTrue(a.onChat(new ChatEvent.BloodOpened(), CLEARING, 0).isEmpty());
		on.add(RunAlert.BLOOD_OPENED);
		assertTrue(a.onChat(new ChatEvent.BloodOpened(), CLEARING, 1).isEmpty(), "no replay after switching on");
		on.remove(RunAlert.KEY);
		assertTrue(a.onChat(WITHER_BY, CLEARING, 0).isEmpty());
	}

	@Test
	void requeueAndLeavingStartFresh() {
		RunAlerts a = all();
		a.onChat(new ChatEvent.BloodOpened(), CLEARING, 0);
		a.onChat(WITHER_BY, CLEARING, 0);
		a.onState(SplitStates.at(SplitStates.F7, RunPhase.LOBBY, null, false, false));
		a.onState(CLEARING);
		assertTrue(a.onChat(new ChatEvent.BloodOpened(), CLEARING, 0).isPresent());
		assertTrue(a.onChat(WITHER_BY, CLEARING, 100).isPresent(), "key window resets too");

		a.onState(DungeonState.OUTSIDE);
		a.onState(CLEARING);
		assertTrue(a.onChat(new ChatEvent.BloodOpened(), CLEARING, 0).isPresent());
	}

	@Test
	void floorChangeStartsFresh() {
		RunAlerts a = all();
		a.onChat(new ChatEvent.BloodOpened(), CLEARING, 0);
		DungeonState m3 = SplitStates.at(SplitStates.M3, RunPhase.CLEARING, 5, false, false);
		a.onState(m3);
		assertTrue(a.onChat(new ChatEvent.BloodOpened(), m3, 0).isPresent());
	}

	@Test
	void sampleRunThroughTheTrackerGivesEachAlertOnce() {
		DungeonTracker tracker = new DungeonTracker();
		List<String> board = Samples.lines("scoreboard_f7_clearing.txt");
		tracker.onScoreboard(ScoreboardParser.parse(board.get(0), board.subList(1, board.size())));
		RunAlerts a = new RunAlerts(k -> true, () -> "Me");
		List<String> titles = new ArrayList<>();
		long t = 0;
		for (String line : Samples.lines("chat_run.txt")) {
			Optional<ChatEvent> e = tracker.onChatLine(line);
			a.onState(tracker.state());
			t += 100;
			long now = t;
			e.flatMap(ev -> a.onChat(ev, tracker.state(), now)).ifPresent(s -> titles.add(s.title()));
		}
		assertEquals(List.of("Wither key", "Blood opened", "Last blood mobs", "Blood cleared", "Mimic dead"), titles);
		assertFalse(titles.contains("Score"));
	}

	@Test
	void soundGateLimitsEachSeverityToOncePerSecond() {
		SoundGate g = new SoundGate();
		assertTrue(g.allow(Severity.INFO, 1_000));
		assertFalse(g.allow(Severity.INFO, 1_999));
		assertTrue(g.allow(Severity.WARNING, 1_999), "other sounds are separate");
		assertTrue(g.allow(Severity.INFO, 2_000));
		assertTrue(g.allow(Severity.INFO, 500), "clock going backwards doesn't mute forever");
	}

	@Test
	void cuesFollowDesign() {
		assertEquals(1, SoundCue.notes(Severity.INFO).size());
		List<SoundCue.Note> rise = SoundCue.notes(Severity.WARNING);
		assertEquals(2, rise.size());
		assertTrue(rise.get(1).pitch() > rise.get(0).pitch());
		assertTrue(rise.get(1).delayTicks() > 0);
		assertEquals(1, SoundCue.notes(Severity.CRITICAL).size());
	}

	@Test
	void aKeyWithOnlyItsDoorLineAlertsOnce() {
		RunAlerts a = new RunAlerts(k -> true, () -> "Me");
		a.onState(CLEARING);
		AlertSpec s = a.onChat(new ChatEvent.KeyUsable(ChatEvent.KeyType.BLOOD), CLEARING, 0).orElseThrow();
		assertEquals("Blood key", s.title());
		assertTrue(a.onChat(new ChatEvent.KeyPickedUp(ChatEvent.KeyType.BLOOD, Optional.of("Alex")), CLEARING, 50)
				.filter(x -> !x.completes()).isEmpty(), "the same key");
	}

	/** Which of a pickup's lines comes first isn't known, and the nameless ones say less. */
	@Test
	void aNameThatComesLaterCompletesTheAlert() {
		for (ChatEvent first : List.of(WITHER_ANON, new ChatEvent.KeyUsable(ChatEvent.KeyType.WITHER))) {
			RunAlerts a = all();
			AlertSpec s = a.onChat(first, CLEARING, 1_000).orElseThrow();
			assertNull(s.subtitle());
			assertFalse(s.completes());
			AlertSpec named = a.onChat(WITHER_BY, CLEARING, 1_050).orElseThrow();
			assertEquals(new AlertSpec(RunAlert.KEY, "Wither key", Subtitle.detail("Picked up by Steve"), AlertSpec.Tone.NEUTRAL, true), named);
			assertTrue(a.onChat(WITHER_BY, CLEARING, 1_060).isEmpty(), "once");
			assertTrue(a.onChat(first, CLEARING, 1_070).isEmpty());
			assertFalse(a.onChat(WITHER_BY, CLEARING, 1_000 + RunAlerts.KEY_REPEAT_MS).orElseThrow().completes());
		}
	}

	@Test
	void aKeySomebodyElsePicksUpAtOnceIsAnotherKey() {
		RunAlerts a = all();
		ChatEvent byAlex = new ChatEvent.KeyPickedUp(ChatEvent.KeyType.WITHER, Optional.of("Alex"));
		a.onChat(WITHER_BY, CLEARING, 1_000);
		AlertSpec s = a.onChat(byAlex, CLEARING, 1_500).orElseThrow();
		assertEquals(Subtitle.detail("Picked up by Alex"), s.subtitle());
		assertFalse(s.completes(), "with its own sound");
		assertTrue(a.onChat(WITHER_ANON, CLEARING, 4_400).isEmpty(), "the window starts again with it");
	}

	/** The game prints your own name like anybody else's. */
	@Test
	void yourOwnNameIsYou() {
		RunAlerts a = all();
		ChatEvent byMe = new ChatEvent.KeyPickedUp(ChatEvent.KeyType.WITHER, Optional.of("Me"));
		ChatEvent byYou = new ChatEvent.KeyPickedUp(ChatEvent.KeyType.WITHER, Optional.of("You"));
		assertEquals(Subtitle.detail("You picked it up"), a.onChat(byMe, CLEARING, 0).orElseThrow().subtitle());
		assertTrue(a.onChat(byYou, CLEARING, 10).isEmpty(), "the same player");
		assertEquals(Subtitle.detail("You picked it up"), a.onChat(byYou, CLEARING, 9_000).orElseThrow().subtitle());
		assertEquals(Subtitle.detail("Called by you"), a.onChat(new ChatEvent.MimicKilled("Me"), CLEARING, 0).orElseThrow().subtitle());
	}

	@Test
	void charmingTheMimicYourselfNamesYou() {
		RunAlerts a = new RunAlerts(k -> true, () -> "Me");
		a.onState(CLEARING);
		assertEquals(Subtitle.detail("You charmed it"), a.onChat(new ChatEvent.MimicKilled("You"), CLEARING, 0).orElseThrow().subtitle());
	}

	/** Other dungeon mods count a call only from floor 6 on: below it there is no Mimic, so it is a joke or a mistake. */
	@Test
	void aMimicIsOnlyCalledWhereThereIsOne() {
		for (String code : List.of("E", "F1", "F5", "M1", "M5")) {
			DungeonState s = clearing(code);
			RunAlerts a = new RunAlerts(k -> true, () -> "Me");
			a.onState(s);
			assertTrue(a.onChat(new ChatEvent.MimicKilled("Alex"), s, 0).isEmpty(), code);
		}
		for (String code : List.of("F6", "F7", "M6", "M7")) {
			DungeonState s = clearing(code);
			RunAlerts a = new RunAlerts(k -> true, () -> "Me");
			a.onState(s);
			assertTrue(a.onChat(new ChatEvent.MimicKilled("Alex"), s, 0).isPresent(), code);
		}
		DungeonState unknown = SplitStates.at(null, RunPhase.CLEARING, 60, false, false);
		assertTrue(all().onChat(new ChatEvent.MimicKilled("Alex"), unknown, 0).isPresent(), "floor not read yet");
	}

	/** The Watcher is the Entrance's boss, so there is no way on to another one. */
	@Test
	void onTheEntranceNoWayToABossOpens() {
		DungeonState e = clearing("E");
		RunAlerts a = new RunAlerts(k -> true, () -> "Me");
		a.onState(e);
		AlertSpec s = a.onChat(new ChatEvent.BloodCleared(), e, 0).orElseThrow();
		assertEquals("Blood cleared", s.title());
		assertNull(s.subtitle());
		assertTrue(a.onChat(new ChatEvent.BloodCleared(), e, 1).isEmpty());
		DungeonState unknown = SplitStates.at(null, RunPhase.CLEARING, 60, false, false);
		assertEquals(RunAlerts.BLOOD_CLEARED, all().onChat(new ChatEvent.BloodCleared(), unknown, 0).orElseThrow());
	}

	private static DungeonState clearing(String floor) {
		return SplitStates.at(Floor.parse(floor).orElseThrow(), RunPhase.CLEARING, 60, false, false);
	}
}
