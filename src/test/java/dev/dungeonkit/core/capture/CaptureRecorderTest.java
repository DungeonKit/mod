package dev.dungeonkit.core.capture;

import static org.junit.jupiter.api.Assertions.*;

import dev.dungeonkit.core.Samples;
import dev.dungeonkit.core.capture.CaptureRecorder.Stage;
import dev.dungeonkit.core.dungeon.DungeonTracker;
import dev.dungeonkit.core.dungeon.RunPhase;
import dev.dungeonkit.core.event.ActionBarEvent;
import dev.dungeonkit.core.event.ChatLineEvent;
import dev.dungeonkit.core.event.EventBus;
import dev.dungeonkit.core.event.ScoreboardEvent;
import dev.dungeonkit.core.event.TabListEvent;
import dev.dungeonkit.core.event.TickEvent;
import dev.dungeonkit.core.event.TrackerBinding;
import dev.dungeonkit.core.event.WorldChangeEvent;
import dev.dungeonkit.core.parse.ChatParser;
import dev.dungeonkit.core.parse.ScoreboardParser;
import dev.dungeonkit.core.parse.TabListParser;
import dev.dungeonkit.core.text.Text;
import java.nio.file.Path;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import org.junit.jupiter.api.Test;

/** The recorder on a real bus behind a real tracker, as in the game. */
class CaptureRecorderTest {
	static final String MORT = "§e[NPC] §bMort§f: Here, I found this map when I first entered the dungeon.";

	final EventBus bus = new EventBus((event, ex) -> fail(ex));
	final TrackerBinding tracker = new TrackerBinding(new DungeonTracker(), bus);
	final TickEvent tick = new TickEvent();
	final List<Capture> written = new ArrayList<>();
	final List<CaptureRecorder.Saved> announced = new ArrayList<>();
	List<String> players = List.of("Steve");
	boolean writerFails;
	long now = 1_000_000;
	final CaptureRecorder recorder = new CaptureRecorder(tracker::state, () -> players, () -> null, () -> now,
			() -> LocalDateTime.of(2026, 12, 16, 16, 5), c -> {
				written.add(c);
				return writerFails ? Optional.empty() : Optional.of(Path.of("captures", c.folder()));
			}, announced::add);

	CaptureRecorderTest() {
		recorder.subscribe(bus);
	}

	void chat(String raw) {
		bus.post(new ChatLineEvent(Text.cleanLine(raw), raw));
	}

	void actionBar(String raw) {
		bus.post(ActionBarEvent.of(raw));
	}

	void sidebar(List<String> titleAndLines) {
		String title = titleAndLines.getFirst();
		List<String> lines = titleAndLines.subList(1, titleAndLines.size());
		bus.post(new ScoreboardEvent(title, lines, ScoreboardParser.parse(title, lines)));
	}

	void sidebar(String sample) {
		sidebar(Samples.lines(sample));
	}

	void tab(List<String> lines) {
		bus.post(new TabListEvent(lines, TabListParser.parse(lines)));
	}

	/** In ticks of 50 ms, as in the game. */
	void pass(long ms) {
		for (long end = now + ms; now < end; ) {
			now = Math.min(end, now + 50);
			bus.post(tick.advance());
		}
	}

	void changeWorld() {
		bus.post(WorldChangeEvent.INSTANCE);
	}

	void enterF7() {
		sidebar(List.of("SKYBLOCK", "The Catacombs (F7)", "Cleared: 0%"));
	}

	void endRun() {
		chat("> EXTRA STATS <");
	}

	List<String> file(String name) {
		assertEquals(1, written.size());
		return written.getFirst().files().get(name);
	}

	List<String> content(String name) {
		return Samples.parse(String.join("\n", file(name)));
	}

	Stage stage() {
		return recorder.status().stage();
	}

	@Test
	void armedInTheHubItWaitsThroughTheWorldChangeAndRecordsTheRun() {
		sidebar("scoreboard_hub.txt");
		recorder.arm();
		chat("hub line");
		changeWorld();
		assertEquals(Stage.ARMED, stage());
		enterF7();
		assertEquals(Stage.RECORDING, stage());
		chat(MORT);
		pass(2_500);
		chat("§cThe §c§lBLOOD DOOR§c has been opened!");
		assertEquals(2, recorder.status().chatLines());
		endRun();
		pass(9_999);
		chat("after the end");
		assertTrue(written.isEmpty());
		pass(1);
		assertEquals("2026-12-16-1605-F7", written.getFirst().folder());
		assertEquals(List.of("# capture: F7, 2026-12-16", "# +0:00.0", MORT, "# +0:02.5",
				"§cThe §c§lBLOOD DOOR§c has been opened!", "# +0:02.5", "> EXTRA STATS <", "# +0:12.4", "after the end"),
				file("chat.txt"));
		assertEquals(Stage.IDLE, stage());
		assertEquals(List.of(new CaptureRecorder.Saved(Optional.of(Path.of("captures/2026-12-16-1605-F7")))), announced);
	}

	@Test
	void idleRecordsNothing() {
		enterF7();
		chat(MORT);
		endRun();
		pass(20_000);
		changeWorld();
		assertTrue(written.isEmpty());
		assertEquals(Stage.IDLE, stage());
		assertTrue(recorder.stop().isEmpty());
	}

	@Test
	void mortsLineStartsItWhenTheSidebarIsLate() {
		recorder.arm();
		chat(MORT);
		recorder.stop();
		assertEquals(List.of(MORT), content("chat.txt"));
		assertEquals("2026-12-16-1605-unknown", written.getFirst().folder());
	}

	@Test
	void leavingMidRunSavesAtOnce() {
		recorder.arm();
		enterF7();
		chat(MORT);
		changeWorld();
		assertEquals(1, written.size());
		assertEquals(1, announced.size());
		changeWorld(); // a disconnect can post it twice
		assertEquals(1, written.size());
		assertEquals(Stage.IDLE, stage());
	}

	/** Leaving the lobby again before Mort spoke must not use up the capture. */
	@Test
	void leavingTheLobbyKeepsItArmedAndWritesNothing() {
		recorder.arm();
		enterF7();
		chat("lobby line");
		changeWorld();
		assertTrue(written.isEmpty());
		assertEquals(Stage.ARMED, stage());
		enterF7();
		chat(MORT);
		recorder.stop();
		assertEquals(List.of(MORT), content("chat.txt"), "nothing of the first lobby");
	}

	@Test
	void aSidebarReadWithoutTheDungeonLineDoesNotEndIt() {
		recorder.arm();
		enterF7();
		chat(MORT);
		sidebar(List.of("SKYBLOCK", "half a sidebar"));
		pass(2_999);
		assertEquals(Stage.RECORDING, stage());
		enterF7();
		pass(5_000);
		assertEquals(Stage.RECORDING, stage());
		sidebar(List.of("SKYBLOCK", "Village"));
		pass(3_000);
		assertEquals(1, written.size(), "really left");
	}

	@Test
	void anotherFloorWithoutAWorldChangeEndsIt() {
		recorder.arm();
		enterF7();
		chat(MORT);
		sidebar("scoreboard_m3_lobby.txt");
		assertEquals("2026-12-16-1605-F7", written.getFirst().folder());
		assertNull(file("scoreboard_lobby.txt").stream().filter(l -> l.contains("M3")).findAny().orElse(null));
	}

	@Test
	void stopSavesWithoutAnAnnouncementAndCancelsWhenOnlyArmed() {
		recorder.arm();
		assertTrue(recorder.stop().isEmpty());
		assertEquals(Stage.IDLE, stage());
		recorder.arm();
		enterF7();
		assertEquals(Optional.of(Path.of("captures/2026-12-16-1605-F7")), recorder.stop().orElseThrow().folder());
		assertTrue(announced.isEmpty(), "the command answers");
		assertEquals(Stage.IDLE, stage());
	}

	@Test
	void aFailedWriteIsAnnouncedAsFailed() {
		writerFails = true;
		recorder.arm();
		enterF7();
		chat(MORT);
		changeWorld();
		assertEquals(List.of(new CaptureRecorder.Saved(Optional.empty())), announced);
	}

	@Test
	void armingAgainChangesNothing() {
		recorder.arm();
		enterF7();
		chat(MORT);
		recorder.arm();
		assertEquals(Stage.RECORDING, stage());
		assertEquals(1, recorder.status().chatLines());
	}

	/** Sidebar and tab are only posted when they change, so the ones already there count. */
	@Test
	void armedMidRunItStartsAtOnceWithWhatIsOnScreen() {
		sidebar("scoreboard_f7_clearing.txt");
		tab(Samples.lines("tab_f7_clearing.txt"));
		recorder.arm();
		assertEquals(Stage.RECORDING, stage());
		assertEquals(2, recorder.status().snapshots());
		recorder.stop();
		assertEquals(Set.of("scoreboard_clearing.txt", "tab_clearing.txt"), written.getFirst().files().keySet());
	}

	@Test
	void oneSnapshotPerPhaseTheFirstFullOne() {
		recorder.arm();
		enterF7();
		sidebar(List.of("SKYBLOCK", "The Catacombs (F7)", "Cleared: 0%", "", "www")); // filled up a moment later
		sidebar(List.of("SKYBLOCK", "The Catacombs (F7)", "Cleared: 1%", "", "www"));
		tab(List.of("lobby tab"));
		chat(MORT);
		sidebar(List.of("SKYBLOCK", "The Catacombs (F7)", "Time Elapsed: 5s"));
		chat("[BOSS] Maxor: WELL!");
		sidebar(List.of("SKYBLOCK", "The Catacombs (F7)", "Time Elapsed: 4m 1s"));
		tab(List.of("boss tab"));
		endRun();
		pass(10_000);
		assertEquals(List.of("# capture: F7, 2026-12-16", "SKYBLOCK", "The Catacombs (F7)", "Cleared: 0%", "", "www"),
				file("scoreboard_lobby.txt"));
		assertEquals("Time Elapsed: 5s", content("scoreboard_clearing.txt").getLast());
		assertEquals("Time Elapsed: 4m 1s", content("scoreboard_boss.txt").getLast());
		assertEquals("Time Elapsed: 4m 1s", content("scoreboard_end.txt").getLast(), "unchanged in this phase: the last one");
		assertEquals(List.of("lobby tab"), content("tab_lobby.txt"));
		assertEquals(List.of("lobby tab"), content("tab_clearing.txt"));
		assertEquals(List.of("boss tab"), content("tab_boss.txt"));
		assertEquals(List.of("boss tab"), content("tab_end.txt"));
		assertEquals(8, written.getFirst().files().size() - 1);
	}

	/** After a dropped sidebar read the tracker says "clearing" again although the boss has started. */
	@Test
	void phasesOnlyMoveForward() {
		recorder.arm();
		enterF7();
		chat(MORT);
		sidebar(List.of("SKYBLOCK", "The Catacombs (F7)", "Time Elapsed: 5s"));
		chat("[BOSS] Maxor: WELL!");
		sidebar(List.of("SKYBLOCK", "x"));
		pass(2_000);
		sidebar(List.of("SKYBLOCK", "The Catacombs (F7)", "Time Elapsed: 4m 1s", "", "longer", "than before"));
		assertEquals(RunPhase.CLEARING, tracker.state().phase());
		recorder.stop();
		assertEquals("Time Elapsed: 5s", content("scoreboard_clearing.txt").getLast());
		assertEquals("than before", content("scoreboard_boss.txt").getLast());
	}

	@Test
	void namesAreTheSamePlayerInEveryFileEvenWhenSeenLater() {
		recorder.arm();
		enterF7();
		chat("Notch is now ready!");
		chat(MORT);
		sidebar("scoreboard_f7_clearing.txt");
		players = List.of("Steve", "Silent");
		tab(Samples.lines("tab_f7_clearing.txt"));
		chat("Silent looks around");
		chat("§7Notch§7: hello all");
		chat("§9Party §8> §b[MVP§c+§b] Alex§f: Mimic Killed!");
		chat("Guild > Alex: secret");
		recorder.stop();
		String all = String.join("\n", written.getFirst().files().values().stream().flatMap(List::stream).toList());
		for (String name : List.of("Steve", "Alex", "Notch", "jeb_", "Dinnerbone", "Silent", "hello", "secret")) {
			assertFalse(all.contains(name), name);
		}
		List<String> names = TabListParser.parse(content("tab_clearing.txt")).members().stream().map(m -> m.name()).toList();
		assertEquals("Player1", names.getFirst(), "you are Player1");
		assertEquals(5, Set.copyOf(names).size());
		String notch = names.get(2), alex = names.get(1);
		assertEquals(notch + " is now ready!", content("chat.txt").getFirst());
		assertTrue(content("chat.txt").getLast().contains(alex + "§f: Mimic Killed!"));
		assertTrue(content("scoreboard_clearing.txt").contains("§e[H] §b" + alex + " §a18,002§c❤"));
		assertEquals(4, content("chat.txt").size());
	}

	@Test
	void chatIsCappedAndSaysSo() {
		recorder.arm();
		enterF7();
		for (int i = 0; i < CaptureRecorder.MAX_CHAT_LINES + 3; i++) chat("line " + i);
		assertEquals(CaptureRecorder.MAX_CHAT_LINES, recorder.status().chatLines());
		recorder.stop();
		assertEquals(CaptureRecorder.MAX_CHAT_LINES, content("chat.txt").size());
		assertEquals("# full: kept the first 5000 chat lines, left out 3 later ones", file("chat.txt").getLast());
	}

	@Test
	void aMessageOfSeveralLinesIsWrittenAsSeveral() {
		recorder.arm();
		enterF7();
		chat("one\ntwo");
		recorder.stop();
		assertEquals(List.of("# capture: F7, 2026-12-16", "# +0:00.0", "one", "two"), file("chat.txt"));
	}

	/** The point of it all: what comes out can replace a fixture. */
	@Test
	void aCaptureOfTheFixturesParsesTheSame() {
		List<String> board = Samples.lines("scoreboard_f7_clearing.txt"), tab = Samples.lines("tab_f7_clearing.txt");
		recorder.arm();
		sidebar(board);
		tab(tab);
		for (String line : Samples.lines("chat_run.txt")) chat(line);
		pass(10_000);
		assertEquals(ScoreboardParser.parse(board.getFirst(), board), ScoreboardParser.parse(
				content("scoreboard_clearing.txt").getFirst(), content("scoreboard_clearing.txt")));
		TabListParser.Info before = TabListParser.parse(tab), after = TabListParser.parse(content("tab_clearing.txt"));
		assertEquals(before.puzzles(), after.puzzles());
		assertEquals(before.secretsPercent(), after.secretsPercent());
		assertEquals(before.members().stream().map(m -> List.of(m.dungeonClass(), m.classLevel(), m.dead())).toList(),
				after.members().stream().map(m -> List.of(m.dungeonClass(), m.classLevel(), m.dead())).toList());
		List<String> was = Samples.lines("chat_run.txt"), is = content("chat.txt");
		assertEquals(was.size(), is.size());
		for (int i = 0; i < was.size(); i++) {
			String expected = ChatParser.parse(was.get(i)).toString().replace("Steve", "Player1").replace("jeb_", "Player4");
			assertEquals(expected, ChatParser.parse(is.get(i)).toString());
		}
		for (List<String> f : written.getFirst().files().values()) {
			assertTrue(f.getFirst().startsWith("# capture: F7, "), f.getFirst());
		}
	}

	@Test
	void armedOnTheScoreScreenItWaitsForTheNextRun() {
		enterF7();
		chat(MORT);
		endRun();
		recorder.arm();
		assertEquals(Stage.ARMED, stage());
		tab(Samples.lines("tab_f7_clearing.txt"));
		assertEquals(Stage.ARMED, stage(), "the old run's tab still changes");
		changeWorld();
		enterF7();
		assertEquals(Stage.RECORDING, stage());
	}

	@Test
	void anotherFloorFromTheLobbyStartsOverWithoutTheOldSidebar() {
		recorder.arm();
		List<String> longBoard = new ArrayList<>(List.of("SKYBLOCK", "The Catacombs (F7)"));
		for (int i = 0; i < 13; i++) longBoard.add("old " + i);
		sidebar(longBoard);
		chat("old lobby");
		sidebar("scoreboard_m3_lobby.txt");
		assertTrue(written.isEmpty());
		assertEquals(Stage.RECORDING, stage());
		recorder.stop();
		assertEquals("2026-12-16-1605-M3", written.getFirst().folder());
		assertEquals(Samples.lines("scoreboard_m3_lobby.txt"), content("scoreboard_lobby.txt"));
		assertNull(file("chat.txt"));
	}

	@Test
	void whatShowsWhileTheDungeonIsGoneIsNotASnapshot() {
		recorder.arm();
		enterF7();
		chat(MORT);
		sidebar("scoreboard_hub.txt");
		tab(List.of("hub tab"));
		recorder.stop();
		assertEquals(List.of("The Catacombs (F7)", "Cleared: 0%"), content("scoreboard_clearing.txt").subList(1, 3));
		assertNull(file("tab_clearing.txt"));
	}

	@Test
	void tabListsAreTakenAgainAfterAGap() {
		recorder.arm();
		enterF7();
		chat(MORT);
		sidebar(List.of("SKYBLOCK", "half a sidebar"));
		enterF7();
		tab(Samples.lines("tab_f7_clearing.txt"));
		recorder.stop();
		assertNotNull(file("tab_clearing.txt"));
	}

	@Test
	void theTenSecondsAfterTheEndAreNotCutShort() {
		recorder.arm();
		enterF7();
		chat(MORT);
		endRun();
		sidebar("scoreboard_hub.txt");
		pass(9_999);
		assertEquals(Stage.RECORDING, stage());
		pass(1);
		assertEquals(1, written.size());
	}

	@Test
	void blankMessagesAreKept() {
		recorder.arm();
		enterF7();
		chat("");
		chat("x");
		recorder.stop();
		assertEquals(List.of("", "x"), content("chat.txt"));
	}

	/** A speaker in no list can't be told from a game line like "Deaths: 3", so the words stay out; when it was is noted. */
	@Test
	void aLineThatMayBeAStrangersChatLeavesOnlyANote() {
		recorder.arm();
		enterF7();
		chat("§7Zed§7: my address is");
		pass(1_000);
		chat("Deaths: 3");
		recorder.stop();
		assertEquals(List.of("# capture: F7, 2026-12-16", "# +0:00.0 left out: may be someone's chat", "# +0:01.0", "Deaths: 3"),
				file("chat.txt"));
	}

	/** A player who shares a boss's name must not hide who speaks in the boss fight. */
	@Test
	void aPlayerNamedLikeABossDoesNotHideTheBoss() {
		players = List.of("Steve", "Storm");
		recorder.arm();
		enterF7();
		chat("§c[BOSS] Storm§r§f: Pathetic Maxor, Storm wins.");
		chat("§7 ☠ §bStorm §7was killed by §cWither Skeleton §7and became a ghost§7.");
		recorder.stop();
		assertEquals(List.of("§c[BOSS] Storm§r§f: Pathetic Maxor, Player2 wins.",
				"§7 ☠ §bPlayer2 §7was killed by §cWither Skeleton §7and became a ghost§7."), content("chat.txt"));
	}

	/** Regression: such a line was read back as one of the file's own comments. */
	@Test
	void linesThatLookLikeCommentsAreReadBack() {
		recorder.arm();
		chat(MORT);
		sidebar(List.of("SKYBLOCK", "The Catacombs (F7)", "# 1"));
		chat("# 1 Steve\n# 2 x");
		recorder.stop();
		assertEquals(List.of("# 1 Player1", "# 2 x"),
				content("chat.txt").stream().skip(1).map(Text::cleanLine).toList());
		assertEquals("# 1", Text.cleanLine(content("scoreboard_clearing.txt").getLast()));
	}

	/** Labels of game lines are kept, but not when a player has that name. Nobody needs a note about known players. */
	@Test
	void aPlayerNamedLikeALabelIsStillLeftOut() {
		players = List.of("Steve", "Time");
		recorder.arm();
		enterF7();
		chat("Time: my address is");
		chat("Deaths: 3");
		recorder.stop();
		assertEquals(List.of("# capture: F7, 2026-12-16", "# +0:00.0", "Deaths: 3"), file("chat.txt"));
	}

	@Test
	void theActionBarIsRecordedOncePerShapeWithTheFirstExample() {
		recorder.arm();
		enterF7();
		actionBar("§c1,200/1,500❤     §b900/900✎ Mana");
		pass(500);
		actionBar("§c980/1,500❤     §b1,000/1,000✎ Mana");
		pass(2_000);
		actionBar("§c980/1,500❤     §73/7 Secrets");
		actionBar("§c1,200/1,500❤     §b900/900✎ Mana");
		assertEquals(2, recorder.status().actionBars());
		recorder.stop();
		assertEquals(List.of("# capture: F7, 2026-12-16", "# +0:00.0", "§c1,200/1,500❤     §b900/900✎ Mana",
				"# +0:02.5", "§c980/1,500❤     §73/7 Secrets"), file("actionbar.txt"));
	}

	/** Which of Hypixel's two glyph sets a player gets is something a capture should show. */
	@Test
	void theActionBarKeepsTheGlyphsThatReallyCame() {
		recorder.arm();
		enterF7();
		actionBar("§c1,200/1,500\uE010     §b900/900\uE003 Mana");
		recorder.stop();
		assertEquals(List.of("§c1,200/1,500\uE010     §b900/900\uE003 Mana"), content("actionbar.txt"));
	}

	/** Health turns from red to gold and back; that is not worth a line each time. */
	@Test
	void anotherColourIsNotAnotherActionBarShape() {
		recorder.arm();
		enterF7();
		actionBar("§c1,200/1,500❤");
		actionBar("§61,800/1,500❤");
		recorder.stop();
		assertEquals(List.of("§c1,200/1,500❤"), content("actionbar.txt"));
	}

	@Test
	void noActionBarFileWhenNothingWasSeen() {
		actionBar("before arming");
		recorder.arm();
		actionBar("armed in the hub");
		enterF7();
		actionBar("");
		actionBar("§r ");
		chat(MORT);
		assertEquals(0, recorder.status().actionBars());
		recorder.stop();
		assertNull(file("actionbar.txt"));
	}

	@Test
	void actionBarShapesAreCappedAndTheFileSaysSo() {
		recorder.arm();
		enterF7();
		for (int i = 0; i < CaptureRecorder.MAX_ACTION_BARS; i++) actionBar("x".repeat(i + 1));
		actionBar("xx");
		assertEquals(CaptureRecorder.MAX_ACTION_BARS, recorder.status().actionBars());
		actionBar("one too many");
		assertEquals(CaptureRecorder.MAX_ACTION_BARS, recorder.status().actionBars());
		recorder.stop();
		assertEquals(CaptureRecorder.MAX_ACTION_BARS, content("actionbar.txt").size());
		assertEquals("# full: kept the first 200 kinds of line, left out later ones", file("actionbar.txt").getLast());
	}

	@Test
	void aFullActionBarFileThatMissedNothingDoesNotSayFull() {
		recorder.arm();
		enterF7();
		for (int i = 0; i < CaptureRecorder.MAX_ACTION_BARS; i++) actionBar("x".repeat(i + 1));
		actionBar("xx");
		recorder.stop();
		assertFalse(file("actionbar.txt").getLast().startsWith("# full"));
	}

	/** The names are only known for sure at the end, and then the two lines say the same. */
	@Test
	void theSameActionBarAboutTwoPlayersIsWrittenOnceWithoutNames() {
		recorder.arm();
		enterF7();
		actionBar("§bAlex §ahealed you for 120❤");
		pass(1_000);
		actionBar("§bjeb_ §ahealed you for 90❤");
		players = List.of("Steve", "Alex", "jeb_");
		tab(List.of("a tab"));
		recorder.stop();
		assertEquals(List.of("# capture: F7, 2026-12-16", "# +0:00.0", "§bPlayer2 §ahealed you for 120❤"),
				file("actionbar.txt"));
	}

	/** Someone in no list is still given away by the rank, also in the other files. */
	@Test
	void aRankedNameInTheActionBarIsReplacedEverywhere() {
		recorder.arm();
		enterF7();
		actionBar("§b[MVP§c+§b] Zed §7is near, id 0123456789abcdef0123456789abcdef");
		chat("Zed opened a door");
		recorder.stop();
		assertEquals(List.of("§b[MVP§c+§b] Player2 §7is near, id 00000000000000000000000000000000"), content("actionbar.txt"));
		assertEquals(List.of("Player2 opened a door"), content("chat.txt"));
	}

	/** In chat this could be a stranger talking; nobody can talk in the action bar. */
	@Test
	void aWordAndAColonStaysInTheActionBar() {
		recorder.arm();
		enterF7();
		actionBar("§7Charge: 3/5");
		recorder.stop();
		assertEquals(List.of("§7Charge: 3/5"), content("actionbar.txt"));
	}

	@Test
	void anActionBarThatLooksLikeACommentIsReadBack() {
		recorder.arm();
		enterF7();
		actionBar("# 1\n# 2");
		recorder.stop();
		assertEquals(List.of("# 1", "# 2"), content("actionbar.txt").stream().map(Text::cleanLine).toList());
	}
}
