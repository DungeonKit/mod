package dev.dungeonkit.ui.command;

import static org.junit.jupiter.api.Assertions.*;

import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import com.mojang.brigadier.suggestion.Suggestion;
import dev.dungeonkit.core.ConfigTest;
import dev.dungeonkit.core.capture.CaptureRecorder;
import dev.dungeonkit.core.config.Category;
import dev.dungeonkit.core.config.Config;
import dev.dungeonkit.core.config.FeatureSettings;
import dev.dungeonkit.core.config.FeatureSpec;
import dev.dungeonkit.core.deaths.DeathLog;
import dev.dungeonkit.core.deaths.RunStates;
import dev.dungeonkit.core.dungeon.DungeonState;
import dev.dungeonkit.core.dungeon.DungeonTracker;
import dev.dungeonkit.core.event.ActionBarEvent;
import dev.dungeonkit.core.event.ChatLineEvent;
import dev.dungeonkit.core.event.EventBus;
import dev.dungeonkit.core.dungeon.RunPhase;
import dev.dungeonkit.core.parse.ChatEvent;
import dev.dungeonkit.core.parse.ScoreboardParser;
import dev.dungeonkit.core.parse.TabListParser;
import dev.dungeonkit.core.model.DungeonClass;
import dev.dungeonkit.core.model.Floor;
import dev.dungeonkit.core.model.PartyMember;
import dev.dungeonkit.core.run.FinishedRun;
import dev.dungeonkit.core.run.RunLog;
import dev.dungeonkit.core.splits.BestsReset;
import dev.dungeonkit.core.splits.Split;
import dev.dungeonkit.core.splits.SplitBests;
import dev.dungeonkit.core.splits.SplitTable;
import dev.dungeonkit.core.splits.SplitTimes;
import dev.dungeonkit.core.event.DungeonStateChanged;
import dev.dungeonkit.core.wanted.WantedItems;
import dev.dungeonkit.core.wanted.WantedList;
import dev.dungeonkit.core.wording.WordingCheck;
import dev.dungeonkit.ui.HudEditorTest;
import dev.dungeonkit.ui.Theme;
import java.nio.file.Path;
import dev.dungeonkit.core.theme.ThemePacks;
import dev.dungeonkit.core.theme.ThemeRegistry;
import java.time.LocalDateTime;
import dev.dungeonkit.core.terminal.TerminalKind;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.OptionalDouble;
import java.util.OptionalInt;
import java.util.OptionalLong;
import java.util.TreeSet;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

/** The whole {@code /dk} command on a real Brigadier dispatcher, with a string as the command source. */
class DkTreeTest {
	final CommandDispatcher<String> dispatcher = new CommandDispatcher<>();
	final List<Reply> replies = new ArrayList<>();
	final List<String> opened = new ArrayList<>();
	DungeonState state = new DungeonTracker().state();
	Config config;
	FeatureSettings splits;
	FeatureSettings debug;
	int errors;
	List<String> unreadable = List.of();
	DungeonState captured = state;
	Optional<Path> captureFolder = Optional.of(Path.of("/game/config/dungeonkit/captures/x-F7"));
	Optional<Path> roomFile = Optional.of(Path.of("/game/config/dungeonkit/captures/2026-12-16-rooms/room_3.txt"));
	final DeathLog deaths = new DeathLog(() -> "Steve");
	final SplitBests bests = new SplitBests();
	int bestChanges;
	final WordingCheck wording = new WordingCheck();
	Optional<FinishedRun> lastRun = Optional.empty();
	final RunLog runLog = new RunLog();
	final WantedItems wanted = new WantedItems(WantedList.EMPTY, list -> {});
	final List<Optional<TerminalKind>> practised = new ArrayList<>();
	ThemeRegistry themes = ThemeRegistry.BUILT_IN;
	final java.util.Map<String, String> written = new java.util.LinkedHashMap<>();
	final EventBus bus = new EventBus((event, ex) -> fail(ex));
	final CaptureRecorder recorder = new CaptureRecorder(() -> captured, List::of, () -> null, () -> 0, () -> LocalDateTime.MIN,
			capture -> captureFolder, saved -> {});

	@BeforeEach
	void setUp() {
		config = new Config();
		splits = config.register(ConfigTest.splits());
		debug = config.register(FeatureSpec.of("debug_logging", "Debug logging", "Writes lines.", Category.GENERAL, false));
		DkTree.Actions actions = new DkTree.Actions(() -> opened.add("settings"), () -> opened.add("editor"),
				() -> opened.add("welcome"), () -> state, () -> errors, () -> unreadable, "0.1.0, Minecraft 26.3", recorder, () -> roomFile, deaths, new BestsReset(bests, () -> bestChanges++), wording, () -> lastRun, runLog,
				() -> themes, (folder, json) -> {
					if (written.containsKey(folder)) return Optional.of("themes/" + folder + " is there already");
					written.put(folder, json);
					themes = ThemePacks.read(written.entrySet().stream().map(e -> new ThemePacks.Source(e.getKey(), e.getValue())).toList());
					return Optional.empty();
				}, kind -> practised.add(kind), () -> opened.add("clickgui"),
				() -> opened.add("classic"), () -> opened.add("clickgui reset"), wanted);
		wording.subscribe(bus);
		recorder.subscribe(bus);
		DkTree<String> tree = new DkTree<>(new DkReplies(config, () -> 4), actions, (source, reply) -> {
			assertEquals("player", source);
			replies.add(reply);
		});
		dispatcher.register(tree.build("dungeonkit"));
		dispatcher.register(tree.build("dk"));
	}

	/** Runs a command that must answer with exactly one reply. */
	Reply run(String command) {
		replies.clear();
		int result = execute(command);
		assertEquals(1, replies.size(), command);
		assertEquals(replies.getFirst().kind() == Reply.Kind.ERROR ? 0 : 1, result, command);
		return replies.getFirst();
	}

	int execute(String command) {
		try {
			return dispatcher.execute(command, "player");
		} catch (CommandSyntaxException e) {
			return fail("Brigadier refused \"" + command + "\", which Fabric may send to the server", e);
		}
	}

	String line(String command) {
		Reply r = run(command);
		assertEquals(1, r.lines().size(), command);
		return r.lines().getFirst().plain();
	}

	/** The command typed by the piece of {@code reply} whose text contains {@code text}. */
	static String clickOn(Reply reply, String text) {
		return reply.lines().stream().flatMap(l -> l.spans().stream()).filter(s -> s.text().contains(text))
				.map(ChatLine.Span::command).findFirst().orElseThrow();
	}

	List<String> suggest(String typed) {
		return dispatcher.getCompletionSuggestions(dispatcher.parse(typed, "player")).join().getList().stream()
				.map(Suggestion::getText).toList();
	}

	@Test
	void themeReloadNamesThePacksAndTheirProblems() {
		assertEquals(List.of("defaults", "export", "reload"), suggest("dk theme "));
		assertEquals("[DK] Theme packs read: none", line("dk theme reload"));
		themes = ThemePacks.read(List.of(new ThemePacks.Source("Ember", "{\"name\": \"Ember\"}"),
				new ThemePacks.Source("odd", "{\"colours\": {\"accent\": \"red\"}}"),
				new ThemePacks.Source("broken", "{")));
		List<String> lines = run("dk theme reload").lines().stream().map(ChatLine::plain).toList();
		assertEquals("[DK] Theme packs read: Ember, odd", lines.getFirst());
		assertEquals(3, lines.size(), lines.toString());
		assertTrue(lines.get(1).startsWith("[DK]   odd: colours.accent: "), lines.toString());
		assertTrue(lines.get(2).startsWith("[DK]   broken: theme.json: can't be read"), lines.toString());
	}

	@Test
	void themeExportWritesThePackAndReadsItBack() {
		config.global().set(Config.THEME, "competitive");
		Reply r = run("dk theme export My Theme");
		assertEquals(Reply.Kind.CONFIRM, r.kind(), r.plain());
		assertEquals("[DK] Competitive saved as My Theme (themes/My Theme/theme.json) · use it", r.plain());
		assertEquals("/dk set theme my-theme", clickOn(r, "use it"));
		assertTrue(written.get("My Theme").contains("\"extends\": \"competitive\""));
		dev.dungeonkit.core.theme.ThemeSpec mine = themes.find("my-theme").orElseThrow();
		assertTrue(themes.problems("my-theme").isEmpty(), themes.problems("my-theme").toString());
		// The same file again (a choice among the defaults reads back as its word, which the defaults' check takes).
		assertEquals(dev.dungeonkit.core.theme.ThemeFile.write(
				dev.dungeonkit.core.theme.BuiltinThemes.COMPETITIVE.renamed("my-theme", "My Theme", "competitive"), "competitive"),
				dev.dungeonkit.core.theme.ThemeFile.write(mine, "competitive"));
	}

	@Test
	void themeExportRefusesABadNameATakenOneAndAFolderThatIsThere() {
		assertEquals(Reply.Kind.ERROR, run("dk theme export").kind());
		assertEquals(Reply.Kind.ERROR, run("dk theme export a/b").kind());
		assertEquals(Reply.Kind.ERROR, run("dk theme export Vigil").kind(), "a built-in's id");
		assertEquals(Reply.Kind.ERROR, run("dk theme export abcdefghijklmnopqrstuvwxyz").kind(), "longer than a name");
		written.put("Mine", "{}");
		Reply r = run("dk theme export Mine");
		assertEquals("[DK] Couldn't write the theme: themes/Mine is there already", r.plain());
	}

	@Test
	void themeReloadSaysWhenTheChosenPackIsMissingAndCapsTheProblems() {
		config.global().set(Config.THEME, "gone");
		List<ThemePacks.Source> many = new ArrayList<>();
		for (int i = 0; i < 7; i++) many.add(new ThemePacks.Source("p" + i, "{\"colours\": {\"accent\": \"x\"}}"));
		themes = ThemePacks.read(many);
		List<String> lines = run("dk theme reload").lines().stream().map(ChatLine::plain).toList();
		assertEquals("[DK]   gone isn't installed: Cryptlight is drawn until it is", lines.get(1));
		assertEquals(2 + DkReplies.MAX_PROBLEM_LINES + 1, lines.size(), lines.toString());
		assertEquals("[DK]   +2 more in the log", lines.getLast());
	}

	@Test
	void screensAndWelcomeOpenOnce() {
		execute("dk");
		execute("dungeonkit");
		execute("dk gui");
		execute("dk clickgui");
		execute("dk classic");
		assertEquals(List.of("settings", "settings", "editor", "clickgui", "classic"), opened);
		assertTrue(replies.isEmpty(), "screens answer nothing in chat");
		assertEquals("[DK] ClickGUI panels are back in their start places · open it", line("dk clickgui reset"));
		assertEquals("clickgui reset", opened.getLast());
		opened.removeLast();
		assertEquals("[DK] Welcome to DungeonKit · /dk for settings · /dk gui for the HUD editor", line("dk welcome"));
		assertEquals("welcome", opened.getLast());
	}

	/** The game logs a warning for each of these on every world join. */
	@Test
	void noArgumentTakesWhatASubcommandIsCalled() {
		List<String> found = new ArrayList<>();
		dispatcher.findAmbiguities((parent, child, sibling, inputs) ->
				found.add(dispatcher.getPath(child) + " and " + dispatcher.getPath(sibling) + ": " + inputs));
		assertEquals(List.of(), found);
	}

	/** Only the whole first word is a subcommand's name. */
	@Test
	void wordsThatOnlyLookLikeASubcommandAreAnswered() {
		assertEquals(line("dk lists").replace("lists", "x"), line("dk x"));
		assertEquals(line("dk lists all").replace("lists all", "x"), line("dk x"));
		assertEquals(Reply.Kind.ERROR, run("dk List").kind());
		assertEquals(Reply.Kind.ERROR, run("dk capture stopped").kind());
		assertEquals(Reply.Kind.ERROR, run("dk list list").kind());
	}

	/** Whatever is typed after /dk stays local and gets a [DK] answer; nothing changes. */
	@Test
	void nothingTypedReachesTheServerOrVanillasErrors() {
		String before = config.toJson().toString();
		for (String typed : List.of("foo", "foo bar", "list foo", "help me", "gui foo", "welcome foo", "debug", "debug foo",
				"debug state foo", "debug features foo", "capture foo", "capture stop foo", "capture here foo", "deaths foo", "bests foo", "bests reset", "bests reset F9", "bests reset F7 x", "bests undo", "bests undo x", "toggle", "toggle foo", "toggle foo bar", "toggle #x", "toggle \"run", "toggle é", "reset",
				"reset foo", "reset run_splits rows", "reset \"", "set", "set foo", "set \"x\" \\", "set hudScale", "List",
				"/dk", "§a", "🎲")) {
			Reply r = run("dk " + typed);
			assertEquals(Reply.Kind.ERROR, r.kind(), typed);
			assertTrue(r.plain().startsWith("[DK] "), typed);
			assertTrue(r.lines().getFirst().spans().getLast().command().startsWith("/dk"), "ends with a hint: " + typed);
		}
		assertEquals(before, config.toJson().toString());
		assertTrue(opened.isEmpty());
	}

	@Test
	void unknownWordsAreNamedInFull() {
		assertEquals("[DK] No command called /dk list foo · /dk help for commands", line("dk list foo"));
		assertEquals("[DK] No command called /dk debug state x · /dk help for commands", line("dk debug state x"));
		assertEquals("[DK] No command called /dk foo bar · /dk help for commands", line("dk foo bar"));
	}

	/** Regression: /dk toggle and /dk reset only knew the exact lower-case id, while /dk set ignored case. */
	@Test
	void toggleSwitchesAndUndoes() {
		Reply r = run("dk toggle Run_Splits");
		assertEquals("[DK] Run splits Off · undo", r.plain());
		assertEquals(Reply.Kind.CONFIRM, r.kind());
		assertFalse(r.collapses(), "on, off, on within 2 s must show three lines");
		assertFalse(splits.enabled());
		assertEquals("[DK] Run splits On · undo", line(clickOn(r, "undo").substring(1)));
		assertTrue(splits.enabled());
		assertEquals("[DK] No feature called nope · /dk list for names", line("dk toggle nope"));
		assertTrue(run("dk toggle nope").collapses());
	}

	@Test
	void setAnswersWithTheNewValue() {
		Reply r = run("dk set hudScale 125");
		assertEquals("[DK] HUD scale 125% · undo", r.plain());
		assertEquals("/dk set hudScale 100", clickOn(r, "undo"));
		assertEquals("[DK] HUD scale 200% (nearest allowed) · undo", line("dk set hudScale 999"));
		assertEquals("[DK] HUD scale 200% (already)", line("dk set hudScale 200"));
		assertEquals("[DK] Run splits · Layout Full width · undo", line("dk set run_splits layout full width"));
		assertEquals("[DK] HUD scale takes 50–200 %, not big · try again", line("dk set hudScale big"));
	}

	/** It can still be typed, and is kept as typed. */
	@Test
	void aBlurryHudScaleIsSetAndSaysWhichOneIsSharp() {
		assertEquals("[DK] HUD scale 70% (blurry, 75% is sharp) · undo", line("dk set hudScale 70"));
		assertEquals(70, config.global().integer(Config.HUD_SCALE));
		assertEquals("[DK] HUD scale 70% (blurry, 75% is sharp) (already)", line("dk set HUDSCALE 70"));
		assertEquals("[DK] HUD scale 75% · undo", line("dk set hudScale 75"));
		String longest = line("dk set hudScale 110");
		assertTrue(dev.dungeonkit.ui.HudEditorTest.vanillaWidth(longest) <= 320, longest);
	}

	/** On and off look the same wherever they come from: the pill of /dk toggle and /dk list. */
	@Test
	void switchesShowTheSamePillEverywhere() {
		ChatLine.Span on = new ChatLine.Span("On", Theme.ACCENT, List.of(), null);
		ChatLine.Span off = new ChatLine.Span("Off", Theme.TEXT_MUTED, List.of(), null);
		assertTrue(run("dk toggle debug_logging").lines().getFirst().spans().contains(on));
		assertTrue(run("dk set debug_logging off").lines().getFirst().spans().contains(off));
		assertTrue(run("dk set colourblind on").lines().getFirst().spans().contains(on));
		assertTrue(run("dk set run_splits showPb no").lines().getFirst().spans().contains(off));
	}

	@Test
	void resetAnswersAndUndoes() {
		splits.toggle();
		config.global().set(Config.HUD_SCALE, 150);
		String before = config.toJson().toString();
		Reply r = run("dk reset run_splits");
		assertEquals("[DK] Run splits reset to defaults, now On · undo", r.plain());
		assertEquals("[DK] Run splits already at defaults, now On", line("dk reset run_splits"));
		assertEquals("[DK] Reset undone: Run splits", line(clickOn(r, "undo").substring(1)));
		assertEquals("[DK] General settings reset to defaults · undo", line("dk reset general"));
		run("dk reset undo");
		assertEquals("[DK] All settings reset to defaults (HUD layout kept) · undo", line("dk reset all"));
		assertTrue(splits.isDefault());
		run("dk reset undo");
		assertEquals(before, config.toJson().toString());
		assertEquals("[DK] No reset to undo · /dk for settings", line("dk reset undo"));
	}

	@Test
	void listShowsEverySettingWithItsState() {
		config.global().set(Config.COLOURBLIND, true);
		splits.toggle();
		Reply r = run("dk list");
		assertEquals(Reply.Kind.INFO, r.kind());
		assertEquals(List.of("[DK] DungeonKit settings", "[DK] General", "[DK]   Theme Cryptlight",
				"[DK]   Panel background On", "[DK]   Reduce motion Off",
				"[DK]   Colourblind mode On", "[DK]   HUD scale 100%", "[DK]   Hide sidebar If covered", "[DK]   Fade for Tab and F3 On",
				"[DK]   Debug logging Off", "[DK] Run info",
				"[DK]   Run splits Off", "[DK] Click a feature to toggle it · /dk for all settings · /dk help for commands"),
				r.lines().stream().map(ChatLine::plain).toList());
		assertEquals("/dk toggle run_splits", clickOn(r, "Run splits"));
		assertEquals("/dk set hudScale ", clickOn(r, "HUD scale"));
		ChatLine.Span name = r.lines().get(11).spans().stream().filter(s -> s.text().contains("Run splits")).findFirst()
				.orElseThrow();
		assertEquals("Times each part of the run.\nClick to toggle (run_splits)",
				String.join("", name.hover().stream().map(ChatLine.Span::text).toList()));
	}

	/** Every subcommand is in /dk help, and everything in /dk help exists. */
	@Test
	void helpMatchesTheTree() {
		TreeSet<String> listed = new TreeSet<>();
		for (DkReplies.Help h : DkReplies.HELP) {
			if (!h.command().equals("/dk")) listed.add(h.command().split(" ")[1]);
			Reply r = null;
			replies.clear();
			execute(h.command().substring(1));
			if (!replies.isEmpty()) r = replies.getFirst();
			if (r != null) {
				assertFalse(r.plain().contains("No command called"), h.command());
				assertEquals(!h.argument().isEmpty(), r.kind() == Reply.Kind.ERROR, h.command() + " alone");
			}
		}
		TreeSet<String> inTree = new TreeSet<>();
		dispatcher.getRoot().getChild("dk").getChildren().forEach(n -> inTree.add(n.getName()));
		inTree.remove("words");
		assertEquals(inTree, listed);
		Reply help = run("dk help");
		assertEquals(DkReplies.HELP.size() + 1, help.lines().size());
		assertEquals("[DK]   /dk toggle <feature> switches a feature on or off", help.lines().get(6).plain());
		assertEquals("/dk toggle ", clickOn(help, "/dk toggle"));
	}

	@Test
	void debugStateShowsEventErrorsMutedWhileZero() {
		Reply r = run("dk debug state");
		assertEquals("[DK] Location Not in SkyBlock", r.lines().get(1).plain());
		ChatLine line = r.lines().get(r.lines().size() - 2);
		assertEquals("[DK] Event errors 0", line.plain());
		assertEquals(Theme.TEXT_MUTED, line.spans().getLast().argb());
		errors = 2;
		r = run("dk debug state");
		ChatLine.Span count = r.lines().get(r.lines().size() - 2).spans().getLast();
		assertEquals("2, see the game log", count.text());
		assertEquals(Theme.TEXT_PRIMARY, count.argb());
	}

	/** A screenshot without it can't be matched to a build. */
	@Test
	void debugStateStartsWithTheVersion() {
		assertEquals("[DK] DungeonKit 0.1.0, Minecraft 26.3", run("dk debug state").lines().getFirst().plain());
	}

	/** One screenshot has to show all of it: the open chat is 20 lines high. Only the two lists of names may wrap. */
	@Test
	void debugStateFitsTheOpenChat() {
		String player = "WWWWWWWWWWWWWWWW";
		DungeonTracker t = new DungeonTracker();
		t.setLocalPlayer(player);
		t.onScoreboard(ScoreboardParser.parse("SKYBLOCK", List.of("The Catacombs (M7)", "Time Elapsed: 1h 02m 03s", "Cleared: 100% (300)")));
		List<PartyMember> party = new ArrayList<>();
		for (int i = 0; i < 5; i++) party.add(new PartyMember(player, Optional.of(DungeonClass.BERSERK), OptionalInt.of(50), false));
		t.onTabList(new TabListParser.Info(party, OptionalInt.of(99), OptionalDouble.of(100), OptionalInt.of(10), OptionalInt.of(10),
				OptionalInt.of(5), List.of(), OptionalInt.of(36)));
		t.onChat(new ChatEvent.BloodCleared());
		t.onChatLine("[BOSS] Maxor: hello");
		t.onChat(new ChatEvent.BossDialogue("Wither King"));
		t.onChat(new ChatEvent.RunEnded(OptionalInt.of(300), Optional.of("S+"), false));
		state = t.state();
		errors = 12345;
		unreadable = List.of("action bar packet", "boss bars", "font changes");
		List<ChatLine> lines = run("dk debug state").lines();
		assertTrue(lines.size() <= 18, "two lines left for wrapping: " + lines.size());
		for (ChatLine l : lines) {
			if (l.plain().startsWith("[DK] Party")) continue;
			int w = HudEditorTest.vanillaWidth(l.plain());
			assertTrue(w <= 320, w + ": " + l.plain());
		}
	}

	@Test
	void debugStateNamesWhatCannotBeRead() {
		ChatLine line = run("dk debug state").lines().getLast();
		assertEquals("[DK] Can't read nothing", line.plain());
		assertEquals(Theme.TEXT_MUTED, line.spans().getLast().argb());
		unreadable = List.of("action bar packet", "boss bars");
		line = run("dk debug state").lines().getLast();
		assertEquals("[DK] Can't read action bar packet, boss bars", line.plain());
		assertEquals(Theme.TEXT_PRIMARY, line.spans().getLast().argb());
	}

	@Test
	void tabCompletion() {
		assertEquals(List.of("bests", "capture", "classic", "clickgui", "deaths", "debug", "gui", "help", "last", "list", "practice", "reset", "runs", "set", "theme", "toggle", "want", "welcome"), suggest("dk "));
		assertEquals(List.of("debug_logging", "run_splits"), suggest("dk toggle "));
		assertEquals(List.of("run_splits"), suggest("dk toggle Ru"));
		assertEquals(List.of("all", "debug_logging", "general", "run_splits"), suggest("dk reset "));
		assertEquals(List.of("features", "state"), suggest("dk debug "));
		assertEquals(List.of("here", "stop"), suggest("dk capture "));
		assertEquals(List.of("compact", "full_width"), suggest("dk set run_splits layout "));
		Suggestion s = dispatcher.getCompletionSuggestions(dispatcher.parse("dk set run_splits ro", "player")).join()
				.getList().getFirst();
		assertEquals("dk set run_splits rows", s.apply("dk set run_splits ro"), "completes the last word only");
	}

	@Test
	void everyLineStartsWithTheBrandAndClicksOnlyTypeDkCommands() {
		for (String c : List.of("list", "help", "welcome", "debug state", "debug features", "capture", "capture", "capture stop", "deaths", "last", "bests", "bests undo", "toggle run_splits", "reset all", "set")) {
			for (ChatLine l : run("dk " + c).lines()) {
				assertEquals(new ChatLine.Span(Theme.CHAT_PREFIX, Theme.ACCENT, List.of(), null), l.spans().getFirst());
				for (ChatLine.Span s : l.spans()) {
					assertTrue(s.command() == null || s.command().startsWith("/dk"), s.toString());
					assertEquals(s.command() == null, s.hover().isEmpty(), "clickable pieces say what they do");
				}
			}
		}
	}

	static List<String> plain(Reply r) {
		return r.lines().stream().map(ChatLine::plain).toList();
	}

	@Test
	void deathsListsWhoToWhatAndWhen() {
		assertEquals("[DK] No dungeon run seen yet", line("dk deaths"));
		assertEquals(Reply.Kind.INFO, replies.getFirst().kind());
		deaths.onState(RunStates.state(7, RunPhase.CLEARING, -1));
		assertEquals("[DK] Nobody has died this run", line("dk deaths"));
		deaths.onChat(new ChatEvent.PlayerDied("You", "died"));
		deaths.onState(RunStates.state(7, RunPhase.CLEARING, 247));
		deaths.onChat(new ChatEvent.PlayerDied("jeb_", "Wither Skeleton"));
		Reply r = run("dk deaths");
		assertEquals(List.of("[DK] Deaths this run", "[DK]   — You: died", "[DK]   4:07 jeb_: Wither Skeleton"), plain(r));
		assertEquals(Theme.TEXT_MUTED, r.lines().get(1).spans().get(3).argb(), "unknown time");
		deaths.onState(DungeonState.OUTSIDE);
		assertEquals("[DK] Deaths in your last run", run("dk deaths").lines().getFirst().plain());
	}

	@Test
	void deathsSaysWhenItMayHaveMissedSome() {
		String gap = "[DK] Some may be missing, DungeonKit did not see the whole run";
		deaths.onState(RunStates.state(7, RunPhase.CLEARING, 200));
		assertEquals(List.of("[DK] Nobody has died this run", gap), plain(run("dk deaths")));
		deaths.onChat(new ChatEvent.PlayerDied("jeb_", "Zombie"));
		assertEquals(gap, run("dk deaths").lines().getLast().plain());
		deaths.onState(DungeonState.OUTSIDE);
		deaths.onState(RunStates.state(7, RunPhase.CLEARING, 0));
		deaths.onState(DungeonState.OUTSIDE);
		assertEquals("[DK] Nobody died in your last run", line("dk deaths"));
	}

	/** Posts a run on floor 7 to the bus: each line as the tracker and the parsers make it. */
	void play(DungeonTracker t, String... lines) {
		for (String l : lines) {
			DungeonState before = t.state();
			Optional<ChatEvent> event = t.onChatLine(l);
			if (!t.state().equals(before)) bus.post(new DungeonStateChanged(before, t.state()));
			event.ifPresent(bus::post);
		}
	}

	static DungeonTracker lobby(String floor) {
		DungeonTracker t = new DungeonTracker();
		t.onScoreboard(ScoreboardParser.parse("SKYBLOCK", List.of("The Catacombs (" + floor + ")")));
		return t;
	}

	static final String MORT = "[NPC] Mort: Here, I found this map when I first entered the dungeon.";

	@Test
	void debugFeaturesNamesWhatDidNotCome() {
		assertEquals("[DK] No dungeon run seen yet", line("dk debug features"));
		DungeonTracker t = lobby("F7");
		play(t, MORT);
		assertEquals(List.of("[DK] Game text in this run (F7)", "[DK]   Run splits 1/1", "[DK] Nothing missing"),
				plain(run("dk debug features")));
		play(t, "The BLOOD DOOR has been opened!");
		Reply r = run("dk debug features");
		assertEquals(Reply.Kind.INFO, r.kind());
		assertEquals("[DK]   Score estimate 0/4, missing: secrets, crypts +2", plain(r).get(2));
		List<ChatLine.Span> spans = r.lines().get(2).spans();
		assertEquals(Theme.WARNING, spans.getLast().argb());
		assertEquals(Theme.TEXT_MUTED, spans.get(spans.size() - 2).argb());
		assertEquals("[DK]   Run splits 2/2", plain(r).get(plain(r).size() - 2), "what came stands last");
		assertEquals("[DK] The game may word it another way · /dk capture", r.lines().getLast().plain());
		assertEquals("/dk capture", clickOn(r, "/dk capture"));
		bus.post(new DungeonStateChanged(t.state(), DungeonState.OUTSIDE));
		assertEquals("[DK] Game text in your last run (F7)", plain(run("dk debug features")).getFirst());
	}

	@Test
	void debugFeaturesSaysWhenItCannotTell() {
		DungeonTracker t = lobby("F7");
		t.onScoreboard(ScoreboardParser.parse("SKYBLOCK", List.of("The Catacombs (F7)", "Time Elapsed: 05m 00s")));
		play(t, "The BLOOD DOOR has been opened!");
		assertEquals(List.of("[DK] Game text in this run (F7)", "[DK]   Run overview 1/1", "[DK]   Run splits 1/1",
				"[DK] Not the whole run was seen, so nothing counts as missing"), plain(run("dk debug features")));
	}

	/** One screenshot has to show it, also when the game has changed every line. */
	@Test
	void debugFeaturesFitsTheOpenChat() {
		DungeonTracker t = lobby("M7");
		play(t, MORT, "[BOSS] Maxor: WELL!", "[BOSS] Goldor: Who dares?", "☠ Defeated Necron in 06m 12s",
				"Your Phoenix Pet saved you from certain death!");
		List<ChatLine> all = new ArrayList<>(run("dk debug features").lines());
		assertTrue(all.size() <= 18, "lines: " + all.size());
		DungeonTracker joined = lobby("M7");
		joined.onScoreboard(ScoreboardParser.parse("SKYBLOCK", List.of("The Catacombs (M7)", "Time Elapsed: 05m 00s")));
		play(joined, "The BLOOD DOOR has been opened!");
		all.addAll(run("dk debug features").lines());
		for (ChatLine l : all) {
			int w = HudEditorTest.vanillaWidth(l.plain());
			assertTrue(w <= 320, w + ": " + l.plain());
		}
	}

	static DungeonState inDungeon() {
		DungeonTracker t = new DungeonTracker();
		t.onScoreboard(ScoreboardParser.parse("SKYBLOCK", List.of("The Catacombs (F7)")));
		return t.state();
	}

	@Test
	void captureSaysWhatHappensNext() {
		assertEquals("[DK] No capture to stop · /dk capture to start one", line("dk capture stop"));
		Reply armed = run("dk capture");
		assertEquals("[DK] Capture armed. Play one dungeon run and it saves by itself · /dk capture stop to cancel",
				armed.plain());
		assertEquals(Reply.Kind.CONFIRM, armed.kind());
		Reply waiting = run("dk capture");
		assertEquals("[DK] Capture armed, waiting for a dungeon · /dk capture stop to cancel", waiting.plain());
		assertEquals(Reply.Kind.INFO, waiting.kind());
		assertEquals("[DK] Capture cancelled, nothing was recorded", line("dk capture stop"));
	}

	@Test
	void captureHereSavesAtOnceAndLinksTheFolder() {
		Reply r = run("dk capture here");
		assertEquals("[DK] Room saved to config/dungeonkit/captures/2026-12-16-rooms/room_3.txt · open folder", r.plain());
		assertEquals(Reply.Kind.CONFIRM, r.kind());
		assertFalse(r.collapses(), "each room gets its line");
		assertEquals(List.of(roomFile.get().getParent(), roomFile.get().getParent()),
				r.lines().getFirst().spans().stream().map(ChatLine.Span::folder).filter(Objects::nonNull).toList());
		assertEquals("[DK] No capture to stop · /dk capture to start one", line("dk capture stop"), "it arms nothing");
		roomFile = Optional.empty();
		assertEquals("[DK] Room could not be saved, the game log says why", line("dk capture here"));
		assertEquals(Reply.Kind.ERROR, replies.getFirst().kind());
	}

	@Test
	void captureInADungeonShowsProgressAndWhereItWent() {
		captured = inDungeon();
		assertEquals("[DK] Capture recording: 0 chat lines, 0 menus · /dk capture stop to save now", line("dk capture"));
		bus.post(new ChatLineEvent("a line"));
		bus.post(ActionBarEvent.of("3/7 Secrets"));
		assertEquals("[DK] Capture recording: 1 chat line, 0 menus · /dk capture stop to save now", line("dk capture"));
		assertEquals("[DK] Capture saved to config/dungeonkit/captures/x-F7 · open folder", line("dk capture stop"));
		run("dk capture");
		captureFolder = Optional.empty();
		assertEquals(Reply.Kind.ERROR, run("dk capture stop").kind());
		assertEquals("[DK] No capture to stop · /dk capture to start one", line("dk capture stop"));
	}

	static FinishedRun finished(boolean won, long time, Long delta, Integer score, SplitTable.Loss loss, boolean compared,
			boolean whole) {
		return new FinishedRun(Optional.of(new Floor(false, 7)), won, OptionalLong.of(time),
				delta == null ? OptionalLong.empty() : OptionalLong.of(delta),
				score == null ? OptionalInt.empty() : OptionalInt.of(score), Optional.ofNullable(score == null ? null : "S+"),
				OptionalInt.of(48), OptionalInt.of(5), OptionalInt.of(1), Optional.ofNullable(loss), compared, whole, SplitTimes.NONE);
	}

	@Test
	void lastSaysWhenNoRunHasEnded() {
		run("dk last");
		assertEquals("[DK] No finished run seen yet", replies.get(0).lines().get(0).plain());
	}

	@Test
	void lastSumsUpTheRun() {
		lastRun = Optional.of(finished(true, 341_200, 3_100L, 302, new SplitTable.Loss(Split.BLOOD_CLEARED, 12_000), true,
				true));
		run("dk last");
		List<ChatLine> lines = replies.get(0).lines();
		assertEquals(List.of("[DK] Last run: F7, won", "[DK] Time 5:41.2 +3.1 against your best", "[DK] Score 302 (S+)",
				"[DK] Secrets 48, crypts 5, deaths 1", "[DK] Most time lost Blood cleared +12"),
				lines.stream().map(ChatLine::plain).toList());
		assertEquals(Theme.WARNING, colourOf(lines.get(1), "+3.1"));
		assertEquals(Theme.DANGER, colourOf(lines.get(4), "+12"));
	}

	@Test
	void lastNamesANewPersonalBestInGold() {
		lastRun = Optional.of(finished(true, 338_100, -3_100L, 305, null, true, true));
		run("dk last");
		ChatLine time = replies.get(0).lines().get(1);
		assertEquals("[DK] Time 5:38.1 -3.1, a new personal best", time.plain());
		assertEquals(Theme.GOLD, colourOf(time, "-3.1"));
		assertEquals("[DK] Most time lost none", replies.get(0).lines().get(4).plain());
	}

	@Test
	void lastShowsDashesForWhatWasNeverKnownAndSaysWhenPartWasMissed() {
		lastRun = Optional.of(new FinishedRun(Optional.empty(), false, OptionalLong.empty(), OptionalLong.empty(),
				OptionalInt.empty(), Optional.empty(), OptionalInt.empty(), OptionalInt.of(2), OptionalInt.empty(),
				Optional.empty(), false, false, SplitTimes.NONE));
		run("dk last");
		List<ChatLine> lines = replies.get(0).lines();
		assertEquals(List.of("[DK] Last run: lost", "[DK] Time —", "[DK] Score —", "[DK] Secrets —, crypts 2, deaths —",
				"[DK] Most time lost —", "[DK] Not the whole run was seen, so counts may be short"),
				lines.stream().map(ChatLine::plain).toList());
		assertEquals(Theme.TEXT_MUTED, colourOf(lines.get(1), "—"));
		assertEquals(Theme.TEXT_PRIMARY, colourOf(lines.get(3), "2"));
	}

	@Test
	void lastFitsTheChatAtItsLongest() {
		lastRun = Optional.of(finished(true, 3_599_900, 3_540_100L, 317, new SplitTable.Loss(Split.BLOOD_CLEARED, 3_540_100),
				true, false));
		run("dk last");
		for (ChatLine l : replies.get(0).lines()) {
			int w = HudEditorTest.vanillaWidth(l.plain());
			assertTrue(w <= 320, w + ": " + l.plain());
		}
	}

	/** 2026-12-17 14:32 in UTC, which the test's dates are read in. */
	static final long DEC_17 = 1_797_517_920_000L;

	List<String> runsLines(String command) {
		Reply r = run(command);
		return r.lines().stream().map(ChatLine::plain).toList();
	}

	@Test
	void runsNeedAFloorAndSayWhenNoneAreSaved() {
		Reply which = run("dk runs");
		assertEquals(Reply.Kind.ERROR, which.kind());
		assertTrue(which.plain().startsWith("[DK] Runs on which floor?"), which.plain());
		assertEquals(Reply.Kind.ERROR, run("dk runs F12").kind());
		assertEquals("[DK] No F7 runs saved yet", line("dk runs f7"));
		lastRun = Optional.of(finished(true, 341_200, null, 302, null, false, true));
		assertEquals("[DK] No F7 runs saved yet", line("dk runs"), "without a floor: your last run's");
	}

	@Test
	void runsListTheLatestFiveWithBestAndMedian() {
		Floor f7 = new Floor(false, 7);
		long[] times = {401_000, 361_200, 358_000, 3_599_900, 375_400, 362_100};
		for (int i = 0; i < times.length; i++) {
			runLog.record(finished(true, times[i], null, 300 + i, null, false, true), DEC_17 + i * 60_000L, false);
		}
		runLog.record(new FinishedRun(Optional.of(f7), false, OptionalLong.of(130_000), OptionalLong.empty(),
				OptionalInt.empty(), Optional.empty(), OptionalInt.empty(), OptionalInt.empty(), OptionalInt.empty(),
				Optional.empty(), false, true, SplitTimes.NONE), DEC_17 + 3_600_000L, false);
		java.util.TimeZone was = java.util.TimeZone.getDefault();
		java.util.TimeZone.setDefault(java.util.TimeZone.getTimeZone("UTC"));
		List<String> lines;
		Reply reply;
		try {
			reply = run("dk runs F7");
			lines = reply.lines().stream().map(ChatLine::plain).toList();
		} finally {
			java.util.TimeZone.setDefault(was);
		}
		assertEquals(List.of("[DK] F7: 7 runs saved, 6 won", "[DK] Best 5:58, median 6:08.7",
				"[DK]   Dec 17 15:32  2:10  lost", "[DK]   Dec 17 14:37  6:02.1  305 (S+)",
				"[DK]   Dec 17 14:36  6:15.4  304 (S+)", "[DK]   Dec 17 14:35  59:59.9  303 (S+)",
				"[DK]   Dec 17 14:34  5:58  302 (S+)"), lines);
		assertEquals(Theme.DANGER, colourOf(reply.lines().get(2), "lost"));
		for (ChatLine l : reply.lines()) {
			int w = HudEditorTest.vanillaWidth(l.plain());
			assertTrue(w <= 320, w + ": " + l.plain());
		}
		assertEquals(List.of("F7"), suggest("dk runs "));
		assertEquals(List.of(), suggest("dk runs m"));
	}

	private static int colourOf(ChatLine line, String text) {
		return line.spans().stream().filter(s -> s.text().strip().equals(text)).findFirst().orElseThrow().argb();
	}

	/** The chat is 320 px wide at default settings; a line that wraps makes the list hard to scan. */
	@Test
	void everyHelpLineFitsOneChatLine() {
		for (ChatLine l : run("dk help").lines()) {
			int w = HudEditorTest.vanillaWidth(l.plain());
			assertTrue(w <= 320, w + ": " + l.plain());
		}
	}

	@Test
	void bestsAreListedResetAndBroughtBack() {
		assertEquals("[DK] No best times yet", line("dk bests"));
		Floor f7 = new Floor(false, 7);
		bests.record(f7, SplitTimes.NONE.with(Split.END, 341_200));
		bests.record(new Floor(true, 3), SplitTimes.NONE.with(Split.BOSS, 120_000));
		assertEquals(List.of("[DK] Personal bests", "[DK]   F7 5:41.2", "[DK]   M3 —",
				"[DK] Bugged time or new gear? · /dk bests reset"), run("dk bests").lines().stream().map(ChatLine::plain).toList());
		assertEquals(List.of("all", "F7", "M3"), suggest("dk bests reset "));
		assertEquals(List.of("F7"), suggest("dk bests reset f"));
		Reply done = run("dk bests reset f7");
		assertEquals("[DK] F7 best times reset · undo", done.plain());
		assertEquals(Reply.Kind.CONFIRM, done.kind());
		assertTrue(bests.of(f7).isEmpty());
		assertEquals("[DK] F7 best times already empty", line("dk bests reset F7"));
		assertEquals("[DK] Reset undone: F7 best times", line(clickOn(done, "undo").substring(1)));
		assertEquals("[DK] All best times reset · undo", line("dk bests reset ALL"));
		assertTrue(bests.floors().isEmpty());
		assertEquals(3, bestChanges);
	}

	@Test
	void bestsNameThePossibleTimeOnceItIsKnown() {
		bests.record(new Floor(true, 3), SplitTimes.NONE.with(Split.BLOOD_OPEN, 61_200).with(Split.BLOOD_CLEARED, 150_300)
				.with(Split.BOSS, 212_100).with(Split.END, 400_400));
		bests.record(new Floor(true, 3), SplitTimes.NONE.with(Split.BLOOD_OPEN, 70_200).with(Split.BLOOD_CLEARED, 140_300)
				.with(Split.BOSS, 230_100).with(Split.END, 410_400));
		bests.record(new Floor(false, 7), SplitTimes.NONE.with(Split.END, 341_200));
		List<ChatLine> lines = run("dk bests").lines();
		assertEquals("[DK]   F7 5:41.2", lines.get(1).plain());
		assertEquals("[DK]   M3 6:40.4, possible 6:13.4", lines.get(2).plain());
		assertEquals(Theme.TEXT_MUTED, lines.get(2).spans().getLast().argb());
	}

	@Test
	void practiceOpensTheKindAskedForOrARandomOneAndSaysNothing() {
		replies.clear();
		assertEquals(1, execute("dk practice same"));
		assertEquals(List.of(Optional.of(TerminalKind.SAME_COLOUR)), practised);
		assertEquals(1, execute("dk practice"));
		assertEquals(Optional.empty(), practised.get(1), "no word: the screen picks one");
		assertEquals(1, execute("dk practice SELECT"));
		assertEquals(Optional.of(TerminalKind.SELECT_COLOUR), practised.get(2));
		assertEquals(List.of(), replies, "the screen says its keys; a chat line would stand under it");
	}

	@Test
	void practiceSaysWhichWordsItTakes() {
		Reply r = run("dk practice melody");
		assertEquals(Reply.Kind.ERROR, r.kind());
		assertEquals(List.of(), practised, "nothing opened");
		assertEquals("[DK] No terminal called melody · try order, panes, same, starts, select", r.lines().getFirst().plain());
		assertEquals(List.of("order", "panes", "same", "select", "starts"), suggest("dk practice "));
		assertEquals(List.of("same", "select", "starts"), suggest("dk practice s"));
	}
}
