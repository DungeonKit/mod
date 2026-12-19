package dev.dungeonkit.core.capture;

import static org.junit.jupiter.api.Assertions.*;

import dev.dungeonkit.core.dungeon.DungeonTracker;
import dev.dungeonkit.core.event.ChatLineEvent;
import dev.dungeonkit.core.event.EventBus;
import dev.dungeonkit.core.event.ScoreboardEvent;
import dev.dungeonkit.core.event.TickEvent;
import dev.dungeonkit.core.event.TrackerBinding;
import dev.dungeonkit.core.event.WorldChangeEvent;
import dev.dungeonkit.core.parse.ScoreboardParser;
import dev.dungeonkit.core.text.Text;
import java.nio.file.Path;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.Test;

/** The containers a capture writes down, through the whole recorder. One tick is 50 ms. */
class CaptureMenusTest {
	static final String RED = "minecraft:red_stained_glass_pane", LIME = "minecraft:lime_stained_glass_pane";
	static final String HEADER = "# capture: F7, 2026-12-16";

	/** A container on screen. Like the game, a new item in a slot is a new object, and taking some only lowers the count. */
	static final class Chest implements CaptureMenu {
		final Object menu = new Object();
		final String title;
		final MenuSlot[] items;
		final Object[] stacks;
		boolean carrying;
		int reads;

		Chest(String title, MenuSlot... items) {
			this.title = title;
			this.items = items;
			this.stacks = new Object[items.length];
			for (int i = 0; i < items.length; i++) stacks[i] = new Object();
		}

		Chest set(int i, MenuSlot item) {
			items[i] = item;
			stacks[i] = new Object();
			return this;
		}

		@Override
		public Object menu() {
			return menu;
		}

		@Override
		public String title() {
			return title;
		}

		@Override
		public int size() {
			return items.length;
		}

		@Override
		public Object stack(int i) {
			return stacks[i];
		}

		@Override
		public int count(int i) {
			return items[i] == null ? 0 : items[i].count();
		}

		@Override
		public boolean carrying() {
			return carrying;
		}

		@Override
		public MenuSlot read(int i) {
			reads++;
			return items[i];
		}
	}

	final EventBus bus = new EventBus((event, ex) -> fail(ex));
	final TrackerBinding tracker = new TrackerBinding(new DungeonTracker(), bus);
	final TickEvent tick = new TickEvent();
	final List<Capture> written = new ArrayList<>();
	List<String> players = List.of("Steve");
	CaptureMenu open;
	int asked;
	long now = 1_000_000;
	final CaptureRecorder recorder = new CaptureRecorder(tracker::state, () -> players, () -> {
		asked++;
		return open;
	}, () -> now, () -> LocalDateTime.of(2026, 12, 16, 16, 5), c -> {
		written.add(c);
		return Optional.of(Path.of(c.folder()));
	}, saved -> {});

	CaptureMenusTest() {
		recorder.subscribe(bus);
	}

	static MenuSlot item(String id, int count, String name, String... lore) {
		return new MenuSlot(id, count, false, false, name, List.of(lore));
	}

	static MenuSlot pane(String id, int count) {
		return item(id, count, "§a" + count);
	}

	void chat(String raw) {
		bus.post(new ChatLineEvent(Text.cleanLine(raw), raw));
	}

	void startRun() {
		recorder.arm();
		List<String> lines = List.of("The Catacombs (F7)", "Cleared: 0%");
		bus.post(new ScoreboardEvent("SKYBLOCK", lines, ScoreboardParser.parse("SKYBLOCK", lines)));
		chat(CaptureRecorderTest.MORT);
	}

	void ticks(int n) {
		for (int i = 0; i < n; i++) {
			now += 50;
			bus.post(tick.advance());
		}
	}

	void show(CaptureMenu menu, int ticks) {
		open = menu;
		ticks(ticks);
	}

	List<String> saved(String file) {
		if (written.isEmpty()) recorder.stop();
		return written.getFirst().files().get(file);
	}

	List<String> lines(String file, String start) {
		return saved(file).stream().filter(l -> l.startsWith(start)).toList();
	}

	long menuFiles() {
		saved("");
		return written.getFirst().files().keySet().stream().filter(f -> f.startsWith("menu_")).count();
	}

	@Test
	void aMenuIsWrittenWithTitleAndEveryItem() {
		startRun();
		show(new Chest("§8Click in order!", pane(RED, 1), null,
				new MenuSlot("minecraft:nether_star", 3, true, true, "§aStar", List.of("§7first", "", "§7third"))), 2);
		assertEquals(1, recorder.status().menus());
		assertEquals(List.of(HEADER, "title §8Click in order!", "slots 3", "state +0:00.0",
				"slot 0 " + RED + " 1", "name §a1",
				"slot 2 minecraft:nether_star 3 glint enchanted", "name §aStar", "lore §7first", "lore ", "lore §7third"),
				saved("menu_1.txt"));
	}

	@Test
	void aLaterStateHoldsOnlyWhatChanged() {
		startRun();
		Chest chest = new Chest("Click in order!", pane(RED, 1), pane(RED, 2), pane(RED, 3));
		show(chest, 10);
		chest.set(0, pane(LIME, 1)).set(2, null);
		ticks(10);
		assertEquals(List.of("state +0:00.0", "slot 0 " + RED + " 1", "name §a1", "slot 1 " + RED + " 2", "name §a2",
				"slot 2 " + RED + " 3", "name §a3", "state +0:00.5", "slot 0 " + LIME + " 1", "name §a1", "slot 2 empty"),
				saved("menu_1.txt").subList(3, 14));
		assertEquals(14, saved("menu_1.txt").size());
	}

	@Test
	void anotherCountOfTheSameStackIsAChange() {
		startRun();
		Chest chest = new Chest("Chest", pane(RED, 5));
		show(chest, 3);
		chest.items[0] = pane(RED, 4);
		ticks(3);
		assertEquals(List.of("slot 0 " + RED + " 5", "slot 0 " + RED + " 4"), lines("menu_1.txt", "slot "));
	}

	@Test
	void theSameItemsSentAgainAreNoChange() {
		startRun();
		Chest chest = new Chest("Chest", pane(RED, 5));
		show(chest, 3);
		chest.set(0, pane(RED, 5));
		ticks(3);
		assertEquals(1, lines("menu_1.txt", "state").size());
	}

	@Test
	void anUnchangedMenuIsReadOnlyOnce() {
		startRun();
		Chest chest = new Chest("Chest", pane(RED, 5), null);
		show(chest, 100);
		assertEquals(2, chest.reads);
	}

	@Test
	void idleOrArmedItNeverLooksAtTheScreen() {
		show(new Chest("Chest", pane(RED, 1)), 5);
		recorder.arm();
		ticks(5);
		assertEquals(0, asked);
	}

	/** The server fills a menu after it opened, sometimes over several ticks. */
	@Test
	void aMenuThatIsStillFillingUpIsOneState() {
		startRun();
		Chest chest = new Chest("Chest", null, null, null);
		show(chest, 4);
		chest.set(0, pane(RED, 1));
		ticks(1);
		chest.set(1, pane(RED, 2));
		ticks(1);
		chest.set(2, pane(RED, 3));
		ticks(5);
		assertEquals(List.of("state +0:00.2"), lines("menu_1.txt", "state"));
		assertEquals(3, lines("menu_1.txt", "slot ").size());
	}

	@Test
	void aMenuThatNeverStandsStillIsWrittenAllTheSame() {
		startRun();
		Chest chest = new Chest("Click the button on time!", pane(RED, 1));
		open = chest;
		for (int i = 2; i < 12; i++) {
			chest.set(0, pane(RED, i));
			ticks(1);
		}
		int states = lines("menu_1.txt", "state").size();
		assertTrue(states >= 2 && states <= 4, "states: " + states);
	}

	@Test
	void closingRightAfterAChangeKeepsIt() {
		startRun();
		Chest chest = new Chest("Click in order!", pane(RED, 1));
		show(chest, 5);
		chest.set(0, pane(LIME, 1));
		ticks(1);
		show(null, 1);
		assertEquals(2, lines("menu_1.txt", "state").size());
	}

	@Test
	void savingWithTheMenuOpenKeepsTheLastChange() {
		startRun();
		show(new Chest("Click in order!", pane(RED, 1)), 1);
		bus.post(WorldChangeEvent.INSTANCE);
		assertEquals(1, lines("menu_1.txt", "state").size());
	}

	@Test
	void anItemOnTheCursorIsWaitedOut() {
		startRun();
		Chest chest = new Chest("Click in order!", pane(RED, 1), pane(RED, 2));
		show(chest, 5);
		chest.set(0, null);
		chest.carrying = true;
		ticks(5);
		chest.set(0, pane(LIME, 1));
		chest.carrying = false;
		ticks(5);
		assertEquals(List.of("slot 0 " + RED + " 1", "slot 1 " + RED + " 2", "slot 0 " + LIME + " 1"),
				lines("menu_1.txt", "slot "));
	}

	/** Terminals may be opened again by the server after each click, empty at first. */
	@Test
	void theSameMenuOpenedAgainAtOnceGoesOnInTheSameFile() {
		startRun();
		show(new Chest("Click in order!", pane(RED, 1), pane(RED, 2)), 5);
		show(null, 2);
		Chest again = new Chest("Click in order!", null, null);
		show(again, 2);
		again.set(0, pane(LIME, 1)).set(1, pane(RED, 2));
		ticks(3);
		assertEquals(List.of("slot 0 " + RED + " 1", "slot 1 " + RED + " 2", "slot 0 " + LIME + " 1"),
				lines("menu_1.txt", "slot "));
		assertEquals(1, menuFiles());
	}

	@Test
	void openedAgainLaterOrWithAnotherTitleOrSizeItIsAnotherMenu() {
		startRun();
		show(new Chest("Click in order!", pane(RED, 1)), 3);
		show(null, 20);
		show(new Chest("Click in order!", pane(RED, 1)), 3);
		show(new Chest("Correct all the panes!", pane(RED, 1)), 3);
		show(new Chest("Correct all the panes!", pane(RED, 1), null), 3);
		assertEquals(4, menuFiles());
		assertEquals(List.of("title Click in order!"), lines("menu_2.txt", "title"));
		assertEquals(List.of("title Correct all the panes!"), lines("menu_3.txt", "title"));
		assertEquals(List.of("slots 2"), lines("menu_4.txt", "slots"));
	}

	@Test
	void statesAreCappedAndTheFileSaysSo() {
		startRun();
		Chest chest = new Chest("Click the button on time!", pane(RED, 1));
		open = chest;
		for (int i = 1; i <= MenuLog.MAX_STATES + 3; i++) {
			chest.set(0, pane(RED, i));
			ticks(3);
			if (i == MenuLog.MAX_STATES) assertEquals(1, recorder.status().menus());
		}
		assertEquals(20, lines("menu_1.txt", "state").size());
		assertEquals("# full: left out 3 later states", saved("menu_1.txt").getLast());
	}

	/** A Spirit Leap menu opens dozens of times a run and must not push out the terminals. */
	@Test
	void menusWithOneTitleAreCappedOnTheirOwn() {
		startRun();
		for (int i = 0; i < MenuLog.MAX_PER_TITLE + 2; i++) {
			show(new Chest("Spirit Leap", pane(RED, 1)), 3);
			show(null, 20);
		}
		show(new Chest("Click in order!", pane(RED, 1)), 3);
		assertEquals(MenuLog.MAX_PER_TITLE + 1, menuFiles());
		String last = "menu_" + (MenuLog.MAX_PER_TITLE + 1) + ".txt";
		assertEquals(List.of("title Click in order!"), lines(last, "title"));
		assertEquals("# full: left out 2 other menus", saved(last).getLast());
	}

	@Test
	void menusAreCappedAltogether() {
		startRun();
		for (int i = 0; i < MenuLog.MAX_MENUS + 1; i++) show(new Chest("Menu " + i, pane(RED, 1)), 2);
		assertEquals(MenuLog.MAX_MENUS, menuFiles());
		assertEquals("# full: left out 1 other menu", saved("menu_" + MenuLog.MAX_MENUS + ".txt").getLast());
	}

	@Test
	void namesAreReplacedInTitleItemNameAndLore() {
		players = List.of("Steve", "Alex");
		startRun();
		show(new Chest("Alex's things", item("minecraft:player_head", 1, "§bAlex",
				"§7Owner: §b[MVP§c+§b] Zed", "§7id 0123456789abcdef0123456789abcdef")), 3);
		chat("Zed opened a door");
		assertEquals(List.of("title Player2's things", "slots 1", "state +0:00.0", "slot 0 minecraft:player_head 1",
				"name §bPlayer2", "lore §7Owner: §b[MVP§c+§b] Player3", "lore §7id 00000000000000000000000000000000"),
				saved("menu_1.txt").subList(1, 8));
		assertTrue(saved("chat.txt").contains("Player3 opened a door"));
	}

	/** Party Finder shows strangers, in no list of the game's, and what they wrote. */
	@Test
	void partyFinderNamesAndNotesStayOut() {
		startRun();
		show(new Chest("Party Finder", item("minecraft:player_head", 1, "§6Notch's Party",
				"§7Dungeon: §bThe Catacombs", "§7§7Note: §fcall me at", "§f555 1234", "", "§7Members:",
				" §bjeb_§f: §eMage§b (§e42§b)", " §bDinnerbone §eTank (§e9§b)"),
				item("minecraft:paper", 1, "§aSet Group Note", "§7Currently:", "§fmy address is")), 3);
		assertEquals(List.of("lore §7Dungeon: §bThe Catacombs", "lore Note: (left out: written by a player)", "lore ",
				"lore §7Members:", "lore  §bPlayer3§f: §eMage§b (§e42§b)", "lore  §bPlayer4 §eTank (§e9§b)",
				"lore (left out: written by a player)"), lines("menu_1.txt", "lore"));
		assertEquals("name §6Player2's Party", lines("menu_1.txt", "name").getFirst());
		String all = String.join("\n", saved("menu_1.txt"));
		for (String secret : List.of("Notch", "jeb_", "Dinnerbone", "555", "address")) assertFalse(all.contains(secret), secret);
	}

	/** A line break inside a name would read as another entry of the file. */
	@Test
	void lineBreaksInsideATextStayOnOneLine() {
		startRun();
		show(new Chest("a\nb", item(RED, 1, "c\nslot 5 empty", "d\ne")), 3);
		assertEquals(List.of("title a b", "slots 1", "state +0:00.0", "slot 0 " + RED + " 1", "name c slot 5 empty", "lore d e"),
				saved("menu_1.txt").subList(1, 7));
	}

	@Test
	void aMenuThatNeverShowedAnythingIsNotWritten() {
		startRun();
		show(new Chest("Chest", null, null), 5);
		show(null, 20);
		show(new Chest("Loot", pane(RED, 1)), 3);
		assertEquals(1, menuFiles());
		assertEquals(List.of("title Loot"), lines("menu_1.txt", "title"));
	}

	/** The reward chests are looked at after the score, for longer than the capture would wait. */
	@Test
	void afterTheEndItWaitsUntilNoMenuWasOpenForTenSeconds() {
		startRun();
		chat("> EXTRA STATS <");
		ticks(100);
		show(new Chest("Obsidian Chest", pane(RED, 1)), 400);
		show(null, 199);
		assertTrue(written.isEmpty());
		ticks(1);
		assertEquals(1, menuFiles());
	}

	/** An item the game can't describe must not keep the capture from ever ending. */
	@Test
	void aMenuThatCannotBeReadDoesNotStopTheSave() {
		EventBus quiet = new EventBus((event, ex) -> {});
		List<Capture> saves = new ArrayList<>();
		TrackerBinding state = new TrackerBinding(new DungeonTracker(), quiet);
		CaptureRecorder broken = new CaptureRecorder(state::state, () -> players, () -> {
			throw new IllegalStateException("broken item");
		}, () -> now, () -> LocalDateTime.of(2026, 12, 16, 16, 5), c -> {
			saves.add(c);
			return Optional.empty();
		}, saved -> {});
		broken.subscribe(quiet);
		broken.arm();
		quiet.post(new ChatLineEvent(Text.cleanLine(CaptureRecorderTest.MORT), CaptureRecorderTest.MORT));
		quiet.post(new ChatLineEvent("> EXTRA STATS <", "> EXTRA STATS <"));
		now += 10_000;
		quiet.post(tick.advance());
		assertEquals(1, saves.size());
	}

	/** A server that sends every item again each tick must not blur two changes into one. */
	@Test
	void theSameItemsSentAgainDoNotHoldAStateBack() {
		startRun();
		Chest chest = new Chest("Click in order!", pane(RED, 1), pane(RED, 2));
		show(chest, 3);
		chest.set(0, pane(LIME, 1));
		ticks(1);
		chest.set(0, pane(LIME, 1));
		ticks(1);
		chest.set(1, pane(LIME, 2));
		ticks(2);
		assertEquals(3, lines("menu_1.txt", "state").size());
	}

	@Test
	void aRankedNameOnlyTheTitleGivesAwayIsReplacedEverywhere() {
		startRun();
		show(new Chest("[MVP+] Zed", pane(RED, 1)), 3);
		chat("Zed opened a door");
		assertEquals(List.of("title [MVP+] Player2"), lines("menu_1.txt", "title"));
		assertTrue(saved("chat.txt").contains("Player2 opened a door"));
	}

	/** Only the score screen is waited on: once the dungeon is gone, what opens no longer belongs to the run. */
	@Test
	void aMenuOpenWhileLeavingDoesNotHoldTheSaveBack() {
		startRun();
		List<String> hub = List.of("Village");
		bus.post(new ScoreboardEvent("SKYBLOCK", hub, ScoreboardParser.parse("SKYBLOCK", hub)));
		show(new Chest("Bank", pane(RED, 1)), 60);
		assertEquals(1, written.size());
	}

	/** Taking the names out of everything happens in one go when the capture is saved, and the game waits for it. */
	@Test
	void theTextOfAllMenusTogetherIsCapped() {
		startRun();
		String[] lore = new String[MenuLog.MAX_LINES / 2 - 1];
		Arrays.fill(lore, "x");
		Chest chest = new Chest("Big", item(RED, 1, "a", lore));
		show(chest, 3);
		chest.set(0, item(RED, 2, "b", lore));
		ticks(3);
		chest.set(0, item(RED, 3, "c", lore));
		ticks(3);
		show(new Chest("Small", item(RED, 1, "d")), 3);
		assertEquals(2, lines("menu_1.txt", "state").size());
		assertEquals(List.of("# full: left out 1 later state", "# full: left out 1 other menu"), lines("menu_1.txt", "# full"));
		assertEquals(1, menuFiles());
	}
}
