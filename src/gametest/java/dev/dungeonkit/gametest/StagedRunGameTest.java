package dev.dungeonkit.gametest;

import static dev.dungeonkit.gametest.GameSteps.SETTLE_TICKS;
import static dev.dungeonkit.gametest.GameSteps.await;
import static dev.dungeonkit.gametest.GameSteps.check;
import static dev.dungeonkit.gametest.GameSteps.command;
import static dev.dungeonkit.gametest.GameSteps.guiScale;

import com.mojang.authlib.GameProfile;
import dev.dungeonkit.DungeonKit;
import dev.dungeonkit.feature.sections.TerminalProgressFeature;
import dev.dungeonkit.feature.puzzles.PuzzleFailsFeature;
import dev.dungeonkit.core.config.FeatureSettings;
import dev.dungeonkit.core.dungeon.DungeonState;
import dev.dungeonkit.core.dungeon.RunPhase;
import dev.dungeonkit.ui.Panel;
import dev.dungeonkit.core.hud.HudPosition;
import dev.dungeonkit.core.hud.HudStack;
import dev.dungeonkit.core.hud.SidebarRule;
import dev.dungeonkit.core.model.BossPhase;
import dev.dungeonkit.core.model.DungeonClass;
import dev.dungeonkit.core.model.Floor;
import dev.dungeonkit.core.run.FinishedRun;
import dev.dungeonkit.core.run.RunLog;
import dev.dungeonkit.core.run.RunLogStore;
import dev.dungeonkit.core.splits.Split;
import dev.dungeonkit.core.splits.SplitMillis;
import dev.dungeonkit.core.model.PartyMember;
import dev.dungeonkit.core.model.Puzzle;
import dev.dungeonkit.core.puzzle.blaze.BlazeName;
import dev.dungeonkit.core.puzzle.creeper.CreeperBeam;
import dev.dungeonkit.core.puzzle.tictactoe.MapMarks;
import dev.dungeonkit.core.wording.WordingCheck;
import dev.dungeonkit.ui.Onboarding;
import dev.dungeonkit.feature.splits.RunSplits;
import dev.dungeonkit.ui.Theme;
import dev.dungeonkit.ui.hud.StepAside;
import dev.dungeonkit.ui.Toasts;
import dev.dungeonkit.ui.WorldLabel;
import dev.dungeonkit.feature.blaze.HigherOrLowerFeature;
import dev.dungeonkit.feature.creeper.CreeperBeamFeature;
import dev.dungeonkit.feature.starred.StarredMobsFeature;
import dev.dungeonkit.feature.livid.RealLividFeature;
import dev.dungeonkit.core.boss.Dragon;
import dev.dungeonkit.core.boss.GoldorGates;
import dev.dungeonkit.core.boss.Livid;
import dev.dungeonkit.ui.WorldHighlight;
import dev.dungeonkit.core.target.HealthText;
import dev.dungeonkit.feature.target.TargetCardFeature;
import dev.dungeonkit.core.mobs.MobKind;
import dev.dungeonkit.ui.hud.HudElement;
import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import java.nio.file.Path;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.OptionalInt;
import java.util.UUID;
import java.util.stream.Collectors;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestServerContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.minecraft.client.Minecraft;
import net.fabricmc.loader.api.FabricLoader;
import dev.dungeonkit.core.device.ArrowAlign;
import net.minecraft.client.gui.screens.ChatScreen;
import net.minecraft.client.player.RemotePlayer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Util;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.decoration.ItemFrame;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.MapItem;
import net.minecraft.world.level.block.Blocks;

/**
 * Two floor 7 runs and the end of an M7 one, staged in a flat world with the game's own sidebar ({@code /scoreboard}), chat
 * ({@code /tellraw}), tab list ({@link StagedTabList}), action bar, subtitles and boss bar, so everything comes in as it does on a server. The lines are those of {@code src/test/resources/samples}, as synthetic as they
 * are: this shows that the mod reads and draws them, not that Hypixel sends them. Checks that each moment brings its alert or
 * toast and the right floor, phase and panels, and saves pictures at GUI scale 4, one per run at 2.
 *
 * <p>The first run is in Cryptlight and loses a puzzle, so S is the best it can get; the second is in Competitive, reaches S+
 * and goes against the bests of the first. The player is Alex, of the sample's party.
 */
final class StagedRunGameTest {
	private static final Optional<Floor> F7 = Optional.of(new Floor(false, 7));
	private static final List<String> CHAT = sample("chat_run.txt");
	private static final List<String> GOLDOR = sample("chat_f7_terminals.txt");
	private static final List<String> CRYSTALS = sample("chat_f7_crystals.txt");
	/** The words are NoammAddons' (RunSplits.kt), the colours made up. */
	private static final String NECRON = "§4[BOSS] Necron§r§c: §r§cYou went further than any human before, congratulations.";
	private static final List<String> TAB = sample("tab_f7_clearing.txt");
	private static final List<String> SIDEBAR = sample("scoreboard_f7_clearing.txt");
	private static final String HUB = " §7⏣ §bVillage";

	/** No panel lies on the game's sidebar at GUI scale 2, but it stays away for a moment ({@link SidebarRule}). */
	private static final int SIDEBAR_BACK_TICKS = (int) (SidebarRule.BACK_MS / 50);

	private static final List<String> PARTY = List.of("Steve", "Alex", "Notch", "jeb_", "Dinnerbone");
	private static final String UNKNOWN_PUZZLE = line(TAB, "???"), TIC_TAC_TOE = UNKNOWN_PUZZLE.replace("???", "Tic Tac Toe"),
			HIGHER_OR_LOWER = UNKNOWN_PUZZLE.replace("???", "Higher Or Lower"),
			CREEPER_BEAMS = UNKNOWN_PUZZLE.replace("???", "Creeper Beams");
	/** The west lantern of each pair in the staged Creeper Beams room, from the player's block; see {@link #creeperBeams}. */
	private static final int[][] WEST_LANTERNS = {{-5, 0, 12}, {-4, 1, 9}, {-3, 2, 7}, {-2, 0, 5}};
	/** What the sample's tab list leaves to do, with and without the failed Quiz, with the Mimic called (2 points, 6 secrets). */
	private static final String OPEN_FOR_S = "1 puzzle, Quiz failed, 6 secrets", OPEN_FOR_S_PLUS = "65 secrets, 1 puzzle, 2 crypts";

	/** source: NoammAddons ArchitectDraft.kt (CC0); synthetic: the name and that it comes without colours. */
	private static final String QUIZ_FAIL =
			"[STATUE] Oruo the Omniscient: Steve chose the wrong answer! I shall never forget this moment of misrememberance.";

	/** In the order they are registered. */
	private static final List<String> RUN_PANELS =
			List.of("run_overview", "run_splits", "score_estimate", "teammates", "starred_mobs");

	/** Entity ids the server never gives out; the others count down from it. */
	private static final int FIRST_TEAMMATE = -100;
	private static final int FIRST_LIVID = -120;

	private final ClientGameTestContext context;
	private final TestServerContext server;
	private final StagedTabList tab;

	private StagedRunGameTest(ClientGameTestContext context, TestServerContext server) {
		this.context = context;
		this.server = server;
		this.tab = new StagedTabList(context, server, TAB);
	}

	/** When things happen, in the sidebar's words. */
	private record Times(String key, String mimic, String blood, String watcher, String boss, String storm, String goldor, String necron, String end) {}

	static void run(ClientGameTestContext context) {
		try (TestSingleplayerContext world = context.worldBuilder().create()) {
			StagedRunGameTest test = new StagedRunGameTest(context, world.getServer());
			test.server.runCommand("time set midnight"); // closer to a dungeon than a noon sky
			test.gateBlock("cracked_stone_bricks"); // section 1's gate, standing until gateFromItsBlocks takes it away
			command(context, "dk set theme cryptlight");
			guiScale(context, 4);
			RunCaptures.arm(context); // in the hub, where a player would start a capture
			test.sidebar();
			test.toast(Onboarding.TITLE, Onboarding.BODY);
			test.run("cryptlight", new Times("01m 02s", "02m 31s", "03m 12s", "04m 05s", "04m 40s", "05m 12s", "05m 30s", "05m 50s", "06m 12s"), "6:12", false);
			test.leaveByTheSidebar();
			command(context, "dk set theme competitive");
			// Slower at first, faster at the end: deltas of both signs, and another best.
			test.run("competitive", new Times("01m 10s", "02m 20s", "03m 20s", "04m 01s", "04m 33s", "05m 02s", "05m 22s", "05m 41s", "05m 58s"), "5:58", true);
			test.leaveByTheSidebar();
			test.masterMode();
			test.leaveByTheSidebar();
			test.livid("run-");
			test.tab.close();
		}
		// In the middle of the boss fight.
		await(context, "In a dungeon after leaving the world", false, () -> state().inDungeon());
	}

	/**
	 * What somebody who never opened {@code /dk} sees. The config folder is empty at the start, so
	 * Cryptlight's run is a fresh install, Vigil's and Orbit's have the same settings; Competitive's takes that theme's own defaults with {@code /dk theme defaults}
	 * first (and has the bests of the first run). Each stage at GUI scales 4 and 2:
	 * {@code fresh-<theme>-<nn>-<stage>-s<scale>}. Other parts change the config, so this one runs alone.
	 */
	static void fresh(ClientGameTestContext context) {
		try (TestSingleplayerContext world = context.worldBuilder().create()) {
			StagedRunGameTest test = new StagedRunGameTest(context, world.getServer());
			test.server.runCommand("time set midnight");
			check(context.computeOnClient(mc -> DungeonKit.CONFIG.global().allDefault()
					&& DungeonKit.CONFIG.features().stream().allMatch(FeatureSettings::isDefault)), "Not a fresh config");
			test.sidebar();
			test.freshRun("cryptlight", new Times("01m 02s", "02m 31s", "03m 12s", "04m 05s", "04m 40s", "05m 12s", "05m 30s", "05m 50s", "06m 12s"), false);
			command(context, "dk set theme vigil"); // no defaults of its own: Cryptlight's settings stay
			test.freshRun("vigil", new Times("01m 05s", "02m 25s", "03m 15s", "04m 03s", "04m 36s", "05m 07s", "05m 26s", "05m 45s", "06m 05s"), false);
			command(context, "dk set theme orbit"); // no defaults of its own either (docs/DESIGN.md "Orbit, the space theme"); slower than both, so no new bests
			test.freshRun("orbit", new Times("01m 12s", "02m 40s", "03m 25s", "04m 10s", "04m 45s", "05m 15s", "05m 35s", "05m 55s", "06m 15s"), false);
			command(context, "dk set theme competitive");
			context.waitTicks(2); // the offer comes a tick after the switch
			command(context, "dk theme defaults");
			await(context, "Competitive's own defaults taken", false,
					() -> DungeonKit.CONFIG.feature("starred_mobs").orElseThrow().options().bool("panel"));
			test.freshRun("competitive", new Times("01m 10s", "02m 20s", "03m 20s", "04m 01s", "04m 33s", "05m 02s", "05m 22s", "05m 41s", "05m 58s"), true);
			test.tab.close();
		}
		await(context, "In a dungeon after leaving the world", false, () -> state().inDungeon());
	}

	/** One floor 7 run and the last phase of an M7 one, with a picture of each stage at GUI scales 4 and 2. */
	private void freshRun(String theme, Times t, boolean flawless) {
		String name = "fresh-" + theme + "-";
		guiScale(context, 4);
		side("Cleared: ", "§c0% §8(0)");
		side("Time Elapsed: ", "§a0s");
		side("⏣", line(SIDEBAR, "⏣"));
		await(context, "Phase", RunPhase.LOBBY, () -> state().phase());
		tabAtTheStart();
		server.runCommand("clear @a");
		give("ender_pearl", "SPIRIT_LEAP", 2);
		give("tnt", "SUPERBOOM_TNT", 8);
		await(context, "Kit", "1 short", () -> status("kit_check"));
		both(name + "01-lobby");

		say("Mort");
		await(context, "Phase after Mort's line", RunPhase.CLEARING, () -> state().phase());
		clock(t.key());
		side("Cleared: ", "§c20% §8(40)");
		say("has obtained");
		say("was picked up");
		say("RIGHT CLICK");
		await(context, "Alert", "Wither key", StagedRunGameTest::alertTitle);
		clock(t.mimic());
		side("Cleared: ", "§a45% §8(123)");
		say("jeb_");
		tabWhileClearing(flawless);
		dungeonMap();
		noAlert();
		awaitNoToast();
		both(name + "02-clearing");

		clock(t.blood());
		say("BLOOD DOOR");
		await(context, "Alert", "Blood opened", StagedRunGameTest::alertTitle);
		picture(name + "03-blood-open-alert-s4");
		noAlert();
		both(name + "04-blood-open");
		clock(t.watcher());
		say("You may pass.");
		await(context, "Alert", "Blood cleared", StagedRunGameTest::alertTitle);
		picture(name + "05-blood-cleared-alert-s4");
		noAlert();
		both(name + "06-boss-door");

		clock(t.boss());
		side("Cleared: ", "§a100% §8(290)");
		tabBeforeTheBoss();
		noAlertAfter(flawless ? "S+ reached" : "S reached");
		say("Maxor§r");
		await(context, "Boss phase", Optional.of(BossPhase.MAXOR), () -> state().bossPhase());
		tell(line(CRYSTALS, "Steve §r§apicked up"));
		await(context, "Crystals", "0/2", () -> status("maxor_crystals"));
		// "jeb_ is back" came just before Crystals, which took its spot: it gives way a second after it landed, long before its 4 s.
		for (int i = 0; i < 40 && context.computeOnClient(mc -> !DungeonKit.TOASTS.visible().isEmpty()); i++) context.waitTick();
		String left = context.computeOnClient(mc -> DungeonKit.TOASTS.visible().stream()
				.map(o -> o.title() + "@" + o.x() + "," + o.y() + " " + o.width() + "x" + o.height()).toList() + " " + panels());
		check(context.computeOnClient(mc -> DungeonKit.TOASTS.visible().isEmpty()), "A toast stays on the panels that came up: " + left);
		both(name + "07-maxor");
		clock(t.storm());
		say("Storm§r");
		await(context, "Boss phase", Optional.of(BossPhase.STORM), () -> state().bossPhase());
		noAlert();
		both(name + "08-storm");
		clock(t.goldor());
		tell(line(GOLDOR, "Who dares"));
		await(context, "Boss phase", Optional.of(BossPhase.GOLDOR), () -> state().bossPhase());
		for (String part : List.of("activated a terminal", "completed a device", "activated a lever")) tell(line(GOLDOR, part));
		both(name + "09-goldor-terminals");
		clock(t.necron());
		tell(NECRON);
		await(context, "Boss phase", Optional.of(BossPhase.NECRON), () -> state().bossPhase());
		noAlert();
		both(name + "10-necron");

		clock(t.end());
		awaitNoToast();
		say("Floor VII");
		await(context, "Phase at the score screen", RunPhase.END, () -> state().phase());
		tell(line(CHAT, "Defeated").replace("06m 12s", t.end()));
		say("EXTRA STATS");
		say("Team Score");
		await(context, "Won", true, () -> state().won());
		both(name + "11-score");
		leaveByTheSidebar();
		awaitNoToast();

		side("Time Elapsed: ", "§a0s");
		side("⏣", line(SIDEBAR, "⏣").replace("F7", "M7"));
		await(context, "Floor", Optional.of(new Floor(true, 7)), () -> state().floor());
		say("Mort");
		clock("09m 41s");
		say("Maxor§r");
		await(context, "Boss phase", Optional.of(BossPhase.MAXOR), () -> state().bossPhase());
		server.runCommand("bossbar add dungeonkit:boss " + text("§e﴾ §c§lWither King §e﴿"));
		server.runCommand("bossbar set dungeonkit:boss players @a");
		await(context, "Boss phase with his boss bar", Optional.of(BossPhase.WITHER_KING), () -> state().bossPhase());
		noAlert();
		both(name + "12-wither-king");
		server.runCommand("bossbar remove dungeonkit:boss");
		leaveByTheSidebar();
	}

	/** The same moment at GUI scale 4 and at 2 (the game's sidebar comes back a moment after the panels left it). */
	private void both(String name) {
		guiScale(context, 4);
		picture(name + "-s4");
		guiScale(context, 2);
		context.waitTicks(SIDEBAR_BACK_TICKS);
		picture(name + "-s2");
		guiScale(context, 4);
	}

	private void awaitNoToast() {
		await(context, "Toasts", 0, () -> DungeonKit.TOASTS.visible().size());
	}

	/** Waits for {@code title} if it comes, then until no alert is up. */
	private void noAlertAfter(String title) {
		await(context, "Alert", title, StagedRunGameTest::alertTitle);
		noAlert();
	}

	/** @param flawless no puzzle fails, so the run gets S+ */
	private void run(String theme, Times t, String end, boolean flawless) {
		String name = "run-" + theme + "-";
		boolean plain = theme.equals("competitive"); // leaves out the small line of an alert that only explains
		side("Cleared: ", "§c0% §8(0)");
		side("Time Elapsed: ", "§a0s");
		side("⏣", line(SIDEBAR, "⏣"));
		await(context, "Phase", RunPhase.LOBBY, () -> state().phase());
		await(context, "Floor", F7, () -> state().floor());
		// Lobby briefing: nothing before any run on the floor, then the first run's time as best and as last run.
		if (theme.equals("competitive")) await(context, "Lobby briefing", true, () -> toastUp("F7 last 6:12, best 6:12"));
		else check(!context.computeOnClient(mc -> DungeonKit.TOASTS.visible().stream().anyMatch(x -> x.title().startsWith("F7 "))),
				"A lobby briefing before any run on the floor");
		// Nothing to say before anybody has moved, and a header alone says nothing: neither is up.
		await(context, "Splits and Score in the lobby (-1: not up)", List.of(-1, -1), () -> List.of(rows("run_splits"), rows("score_estimate")));
		tabAtTheStart();
		kitInTheLobby(name, flawless);

		say("Mort");
		await(context, "Phase after Mort's line", RunPhase.CLEARING, () -> state().phase());
		await(context, "Rows of Splits and Score after Mort's line", List.of(flawless ? 4 : 3, 5),
				() -> List.of(rows("run_splits"), rows("score_estimate")));
		if (flawless) check(!context.computeOnClient(mc -> toastUp("Kit is short")), "A message although the kit is complete");
		else toast("Kit is short", "2/4 leaps, 3/8 TNT");
		check(!context.computeOnClient(mc -> panels().contains("kit_check")), "The kit panel is up in the run");

		clock(t.key());
		side("Cleared: ", "§c20% §8(40)");
		say("has obtained");
		say("was picked up");
		say("RIGHT CLICK");
		alert("Wither key", "Picked up by Steve", name + "alert-key");
		await(context, "Wither keys", 1, () -> state().witherKeysPicked());

		clock(t.mimic());
		side("Cleared: ", "§a45% §8(123)");
		String bonus = context.computeOnClient(mc -> rowValue("score_estimate", "Bonus"));
		check(bonus.matches("\\d+"), "Score's Bonus before the Mimic is \"" + bonus + "\"");
		check(!context.computeOnClient(mc -> state().mimicKilled()), "The Mimic is dead before anybody called it");
		say("Mimic Killed!");
		alert("Mimic dead", "Called by Steve", name + "alert-mimic");
		await(context, "Mimic in the state", true, () -> state().mimicKilled());
		await(context, "Score's Bonus after the Mimic", Integer.toString(Integer.parseInt(bonus) + 2),
				() -> rowValue("score_estimate", "Bonus"));
		say("jeb_");
		if (!flawless) RunCaptures.again(context);
		// The first run's Quiz fails here: Oruo blames Steve before the tab list turns it ✖.
		if (!flawless) tell(QUIZ_FAIL);
		tabWhileClearing(flawless);
		if (!flawless) puzzleFailed(name);
		dungeonMap();
		noAlert();
		await(context, "Panels while clearing", RUN_PANELS, StagedRunGameTest::panels);
		// The first run has no bests; the second goes by its segments: 192, 53, 35, 32, 18, 20 and 22 s.
		heading(flawless, "≈6:12");
		picture(name + "clearing");
		alsoInOrbit(name, "clearing");
		makeWay(name);
		// Sharp at GUI scale 4, and the size at which everything that is up while clearing has room.
		command(context, "dk set hudScale 75");
		picture(name + "clearing-75");
		command(context, "dk set hudScale 100");
		ticTacToe(name);
		higherOrLower(name);
		creeperBeams(name);
		starredMobs(name);
		bracketsAtDistance(name);
		lowHealth(name, plain);

		clock(t.blood());
		say("BLOOD DOOR");
		alert("Blood opened", null, name + "alert-opened");
		// We play Healer: "Only as Mage" (on by default) keeps it away in the second run; the first switches it off and waits it out.
		if (flawless) check("no row".equals(context.computeOnClient(mc -> rowValue("run_overview", "Blood"))),
				"A Blood row for a Healer with \"Only as Mage\" on");
		else bloodMobs(name, theme);
		say("enough for now");
		alert("Last blood mobs", plain ? null : "No more will come", name + "alert-last-mobs-s4");
		guiScale(context, 2);
		picture(name + "alert-last-mobs-s2");
		guiScale(context, 4);
		clock(t.watcher());
		say("You may pass.");
		alert("Blood cleared", flawless ? "For S+: " + OPEN_FOR_S_PLUS : "For S: " + OPEN_FOR_S, name + "alert-cleared");
		check(context.computeOnClient(mc -> DungeonKit.TOASTS.visible().isEmpty()), "A toast beside the alert that says the same");
		heading(flawless, "≈6:08");

		clock(t.boss());
		side("Cleared: ", "§a100% §8(290)");
		tabBeforeTheBoss();
		alert(flawless ? "S+ reached" : "S reached", plain ? null : "Estimate is " + (flawless ? 300 : 270) + " or more", name + "alert-score");
		say("Maxor§r");
		await(context, "Phase after Maxor's line", RunPhase.BOSS, () -> state().phase());
		await(context, "Boss phase", Optional.of(BossPhase.MAXOR), () -> state().bossPhase());
		await(context, "Rows of Splits in the boss", 7, () -> rows("run_splits"));
		// We play Healer: Maxor's enraged line is our moment; once, in the first run.
		if (!flawless) ultimate(name);
		clock(t.storm());
		say("Storm§r");
		await(context, "Boss phase", Optional.of(BossPhase.STORM), () -> state().bossPhase());
		noAlert();
		heading(flawless, "≈6:02");
		teammates();
		picture(name + "boss");
		alsoInOrbit(name, "boss");
		small(name);
		bossCard(name);
		guiScale(context, 2);
		context.waitTicks(SIDEBAR_BACK_TICKS);
		picture(name + "boss-scale2");
		teammatesWithScores(name);
		guiScale(context, 4);

		clock(t.goldor());
		tell(line(GOLDOR, "Who dares"));
		await(context, "Boss phase", Optional.of(BossPhase.GOLDOR), () -> state().bossPhase());
		heading(flawless, "≈6:04");
		// The arrow device of section 3; once, in the first run, in every theme.
		if (!flawless) arrowAlign(name, theme);
		// The open terminals of section 1; once, in the first run, in every theme.
		if (!flawless) openTerminals(name, theme);
		// Goldor's terminals are where players leap most; once, in the first run, in every theme.
		if (!flawless) LeapMenus.pictures(context, server, name, theme);
		// The gate seen by its block; once, in the first run (its block is gone after it).
		if (theme.equals("cryptlight")) gateFromItsBlocks(name);
		clock(t.necron());
		tell(NECRON);
		await(context, "Boss phase", Optional.of(BossPhase.NECRON), () -> state().bossPhase());
		heading(flawless, "≈6:03");

		clock(t.end());
		await(context, "Toasts", 0, () -> DungeonKit.TOASTS.visible().size()); // no run is so short that one is still up
		say("Floor VII");
		await(context, "Phase at the score screen", RunPhase.END, () -> state().phase());
		check(!context.computeOnClient(mc -> state().won()), "Won before the boss was defeated");
		tell(line(CHAT, "Defeated").replace("06m 12s", t.end()));
		toast("New personal best", "F7 in " + end);
		say("EXTRA STATS");
		say("Team Score");
		await(context, "Score", 301, () -> state().score().orElse(-1));
		await(context, "Won", true, () -> state().won());
		// For 15 s Score lists what kept the run from full marks instead of its parts.
		String lost = context.computeOnClient(mc -> rowTexts("score_estimate"));
		System.out.println("[dk-gametest] points lost in " + name + ": " + lost);
		// Hypixel's 301 isn't the estimate (the sample's death and, in the first run, the failed Quiz), so the rows are marked "~".
		String expected = flawless ? "Deaths ≈-1" : "Quiz ≈-10, Deaths ≈-1";
		check(lost.equals(expected), "Points lost after the run: " + lost + ", not " + expected);
		// Beside the number, when the rank came: the flawless run's estimate had S+ as the boss began. The other one's never
		// did, though Hypixel's 301 is an S+, so its line stays empty as it was.
		String moment = context.computeOnClient(mc -> heroLabel("score_estimate"));
		System.out.println("[dk-gametest] beside Score's number in " + name + ": " + moment);
		check(flawless ? moment.matches("S\\+ \\d+:\\d\\d") : moment.equals("none"), "Beside Score's number after the run: " + moment);
		picture(name + "end");
		sPlusRow(name, flawless);
		gameText(name, theme.equals("cryptlight"));
		lastRun(name, end, flawless);
		// The loot chests come after the score; once, in the first run, in every theme.
		if (!flawless) WantedChests.pictures(context, server, name, theme);
		// The capture armed before the first run saves once the reward chest has been shut for 10 s.
		if (!flawless) RunCaptures.saved(context, name, PARTY);
	}

	/** {@code /dk last} after the score: the first run has no bests to compare with, the second beats the first. */
	private void lastRun(String name, String end, boolean second) {
		FinishedRun r = context.computeOnClient(mc -> DungeonKit.lastRun().run().orElseThrow());
		check(r.floor().equals(F7) && r.won() && r.whole(), "Last run: " + r);
		check(r.score().equals(OptionalInt.of(301)), "Last run's score: " + r.score());
		check(SplitMillis.text(r.time().orElse(-1)).equals(end), "Last run's time: " + r.time());
		check(r.compared() == second, "Last run compared with bests: " + r.compared());
		check(r.delta().isPresent() == second && (!second || r.delta().getAsLong() < 0), "Last run's delta: " + r.delta());
		command(context, "dk last");
		context.setScreen(() -> new ChatScreen("", false));
		picture(name + "last");
		context.setScreen(() -> null);
		if (second) runLog(name);
	}

	/** {@code /dk runs F7} after the second run: both are saved, in the file too (the test's config folder starts empty). */
	private void runLog(String name) {
		List<RunLog.Entry> runs = context.computeOnClient(mc -> DungeonKit.runLog().runs(F7.orElseThrow()));
		check(runs.size() == 2 && runs.stream().allMatch(RunLog.Entry::won), "Run log on F7: " + runs);
		check(runs.getFirst().splits().known(Split.END), "Run log keeps the split times: " + runs.getFirst());
		Path file = FabricLoader.getInstance().getConfigDir().resolve("dungeonkit-runs.json");
		RunLog saved = new RunLogStore(file, (message, cause) -> check(false, message)).load();
		check(saved.runs(F7.orElseThrow()).equals(runs), "Run log file: " + saved.runs(F7.orElseThrow()));
		command(context, "dk runs F7");
		context.setScreen(() -> new ChatScreen("", false));
		picture(name + "runs");
		context.setScreen(() -> null);
	}

	/**
	 * {@code /dk debug features} has to miss what this run never sends, and nothing else; {@code gateLines}: the run went
	 * through {@link #gateFromItsBlocks}, which sends terminal and gate lines, never the core's.
	 */
	private void gameText(String name, boolean gateLines) {
		Map<String, List<String>> missing = context.computeOnClient(mc -> DungeonKit.wording().rows().stream()
				.filter(r -> !r.missing().isEmpty()).collect(Collectors.toMap(WordingCheck.Row::feature, WordingCheck.Row::missing)));
		Map<String, List<String>> unsent = Map.of("Run alerts", List.of("blood key"),
				"Maxor crystals", List.of("pickup", "placing", "count"),
				"Terminal progress", gateLines ? List.of("core opening") : List.of("terminals", "gate", "core opening"),
				"Room secrets", List.of("action bar"));
		check(unsent.equals(missing), "Game text called missing: " + missing);
		command(context, "dk debug features");
		context.setScreen(() -> new ChatScreen("", false)); // a closed chat shows ten lines only
		picture(name + "debug-features");
		context.setScreen(() -> null);
	}

	/** Short of both items, as a stack and by Hypixel's id; in the flawless run the rest comes before the start. */
	private void kitInTheLobby(String name, boolean complete) {
		server.runCommand("clear @a");
		give("ender_pearl", "SPIRIT_LEAP", 2);
		give("tnt", "SUPERBOOM_TNT", 3);
		await(context, "Kit", "2 short", () -> status("kit_check"));
		picture(name + "lobby");
		if (!complete) return;
		give("ender_pearl", "SPIRIT_LEAP", 2);
		await(context, "Kit with enough leaps", "1 short", () -> status("kit_check"));
		give("tnt", "INFINITE_SUPERBOOM_TNT", 1);
		await(context, "Complete kit", "not up", () -> status("kit_check"));
	}

	private void give(String item, String id, int count) {
		server.runCommand("give @a minecraft:" + item + "[custom_data={id:\"" + id + "\"}] " + count);
	}

	/** Nobody has done anything yet: the sample's lines with their counts at zero. */
	private void tabAtTheStart() {
		tab.reset();
		tab.set("jeb_", "§r§8[§r§9150§r§8] §r§7jeb_ §r§f(§r§dArcher XL§r§f)§r");
		tab.set("Completed Rooms", "§r Completed Rooms: §r§d0§r");
		tab.set("§b42", "§r Secrets Found: §r§b0§r");
		tab.set("35.5%", "§r Secrets Found: §r§e0.0%§r");
		tab.set("Crypts: §r§63§r", "§r Crypts: §r§60§r");
		tab.set("Team Deaths", "§r Team Deaths: §r§c0§r");
		for (String puzzle : List.of("Three Weirdos", "Quiz")) tab.set(puzzle, UNKNOWN_PUZZLE);
		tab.send();
		await(context, "Party", PARTY, () -> state().party().stream().map(PartyMember::name).toList());
		await(context, "Dead", List.of(), StagedRunGameTest::dead);
		await(context, "Our class", Optional.of(DungeonClass.HEALER), () -> state().localClass());
		await(context, "Secrets", 0, () -> state().secretsFound().orElse(-1));
	}

	/** The sample as it is, but in a flawless run the Quiz is done. */
	private void tabWhileClearing(boolean flawless) {
		tab.reset();
		if (flawless) tab.set("Quiz", "§r Quiz: §r§8[§r§a§l✔§r§8]§r");
		tab.send();
		await(context, "Deaths", 1, () -> state().deaths().orElse(-1));
		await(context, "Dead", List.of("jeb_"), StagedRunGameTest::dead);
		await(context, "Secrets", 42, () -> state().secretsFound().orElse(-1));
		await(context, "Secrets percent", 35.5, () -> state().secretsPercent().orElse(-1));
		await(context, "Crypts", 3, () -> state().crypts().orElse(-1));
		await(context, "Completed rooms", 12, () -> state().completedRooms().orElse(-1));
		await(context, "Puzzles", List.of(new Puzzle("Three Weirdos", Puzzle.State.SOLVED),
				new Puzzle("Quiz", flawless ? Puzzle.State.SOLVED : Puzzle.State.FAILED),
				new Puzzle("???", Puzzle.State.PENDING)), () -> state().puzzles());
	}

	/**
	 * The puzzle's wall as NoammAddons finds it: stone buttons on the empty squares, and a frame with a map on each played
	 * one. The maps are plain, with the two colours the marks have in the middle.
	 */
	private void ticTacToe(String name) {
		tab.set("???", TIC_TAC_TOE);
		tab.send();
		// Looking south, so west is on the right. The lowest squares are a block above the feet.
		server.runCommand("execute at @p run fill ~-3 ~ ~4 ~3 ~5 ~4 minecraft:stone");
		server.runCommand("execute at @p run fill ~-1 ~1 ~3 ~1 ~3 ~3 minecraft:stone_button[face=wall,facing=north]");
		context.runOnClient(mc -> {
			mc.player.setYRot(0);
			mc.player.setXRot(0);
		});
		check(!context.computeOnClient(mc -> panels().contains("tic_tac_toe")), "A board before the first mark");
		mark(1, 3, MapMarks.X_COLOUR);
		await(context, "Best square after the bot's first mark", "Centre", StagedRunGameTest::bestSquare);
		picture(name + "tictactoe");
		mark(0, 2, MapMarks.O_COLOUR);
		await(context, "Best square on the bot's turn", Theme.UNKNOWN, StagedRunGameTest::bestSquare);
		mark(-1, 1, MapMarks.X_COLOUR);
		await(context, "Best square on the second turn", "Top", StagedRunGameTest::bestSquare);
		picture(name + "tictactoe-second");
		server.runCommand("kill @e[type=item_frame]");
		server.runCommand("execute at @p run fill ~-3 ~ ~3 ~3 ~5 ~4 minecraft:air");
		await(context, "Board after the wall is gone", "not up", () -> status("tic_tac_toe"));
		tab.set("Tic Tac Toe", UNKNOWN_PUZZLE);
		tab.send();
	}

	/**
	 * Four blazes in a row in front of the player, each with its health on an armor stand two blocks over it, as the
	 * name tags of the sample (`names_blaze.txt`, partly synthetic). The lowest dies first, which teaches the order.
	 */
	private void higherOrLower(String name) {
		tab.set("???", HIGHER_OR_LOWER);
		tab.send();
		server.runCommand("difficulty easy"); // on peaceful the blazes would be gone at once
		context.runOnClient(mc -> {
			mc.player.setYRot(0);
			mc.player.setXRot(0);
		});
		long[] health = {1_840, 320, 2_560, 760};
		for (int i = 0; i < health.length; i++) {
			String at = "~" + (3 - 2 * i) + " ~%s ~6";
			server.runCommand("execute at @p run summon blaze " + at.formatted("1")
					+ " {NoAI:1b,Silent:1b,PersistenceRequired:1b,Tags:[\"hol" + i + "\"]}");
			server.runCommand("execute at @p run summon armor_stand " + at.formatted("3")
					+ " {Invisible:1b,Marker:1b,NoGravity:1b,CustomNameVisible:1b,Tags:[\"hol" + i + "\"],CustomName:\"[Lv15] Blaze "
					+ BlazeName.format(health[i]) + "/" + BlazeName.format(health[i]) + "❤\"}");
		}
		await(context, "Blazes on the panel", "0/4", () -> status("higher_or_lower"));
		await(context, "Labels before the first kill", List.of("Lowest", "Highest"), StagedRunGameTest::blazeLabels);
		guiScale(context, 2);
		picture(name + "blazes");
		server.runCommand("kill @e[tag=hol1]");
		await(context, "Blazes on the panel after the first kill", "1/4", () -> status("higher_or_lower"));
		await(context, "Labels after the first kill", List.of("1", "2", "3"), StagedRunGameTest::blazeLabels);
		picture(name + "blazes-order");
		guiScale(context, 4);
		server.runCommand("kill @e[type=blaze]");
		server.runCommand("kill @e[type=armor_stand]");
		server.runCommand("kill @e[type=item]");
		tab.set("Higher Or Lower", UNKNOWN_PUZZLE);
		tab.send();
		await(context, "Higher or Lower after the room", "not up", () -> status("higher_or_lower"));
	}

	/**
	 * A creeper with four pairs of sea lanterns around it, each pair's beam crossing at the middle of its body
	 * ({@code CreeperBeamTest.theStagedRoomPairsAsBuilt}). A done pair turns into prismarine, as in NoammAddons'
	 * {@code CreeperBeamSolver.kt}; the second pair has only one lantern done, so it stays open.
	 */
	private void creeperBeams(String name) {
		tab.set("???", CREEPER_BEAMS);
		tab.send();
		context.waitTicks(2 * CreeperBeam.RESCAN_TICKS);
		check(context.computeOnClient(mc -> status("creeper_beams")).equals("not up"), "A Creeper panel with no creeper in range");
		server.runCommand("difficulty easy");
		context.runOnClient(mc -> {
			mc.player.setYRot(0);
			mc.player.setXRot(10);
		});
		server.runCommand("execute at @p align xyz run summon creeper ~0.5 ~ ~9.5"
				+ " {NoAI:1b,Silent:1b,PersistenceRequired:1b,Invulnerable:1b,Tags:[\"beams\"]}");
		for (int[] w : WEST_LANTERNS) {
			lantern(w[0], w[1], w[2], "sea_lantern");
			lantern(-w[0], 2 - w[1], 18 - w[2], "sea_lantern");
		}
		await(context, "Creeper pairs", "0/4", () -> status("creeper_beams"));
		await(context, "Creeper labels", List.of("1", "1", "2", "2", "3", "3", "4", "4"), StagedRunGameTest::creeperLabels);
		check(context.computeOnClient(mc -> creeper().lines().size()) == 4, "A line for each pair");
		guiScale(context, 2);
		picture(name + "creeper");
		if (name.contains("competitive")) {
			// Vigil's labels have a 1 px edge in their colour on the left of the plate: one picture of them, then back.
			command(context, "dk set theme vigil");
			context.waitTicks(2);
			picture("run-vigil-creeper");
			command(context, "dk set theme competitive");
		}
		int[] done = WEST_LANTERNS[0], half = WEST_LANTERNS[1];
		lantern(done[0], done[1], done[2], "prismarine");
		lantern(-done[0], 2 - done[1], 18 - done[2], "prismarine");
		lantern(half[0], half[1], half[2], "prismarine");
		await(context, "Creeper pairs after one", "1/4", () -> status("creeper_beams"));
		await(context, "Creeper labels after one", List.of("2", "2", "3", "3", "4", "4"), StagedRunGameTest::creeperLabels);
		picture(name + "creeper-one");
		guiScale(context, 4);
		server.runCommand("kill @e[tag=beams]");
		server.runCommand("execute at @p align xyz run fill ~-6 ~ ~4 ~6 ~3 ~14 minecraft:air");
		tab.set("Creeper Beams", UNKNOWN_PUZZLE);
		tab.send();
		await(context, "Creeper Beams after the room", "not up", () -> status("creeper_beams"));
		context.runOnClient(mc -> mc.player.setXRot(0));
	}

	/**
	 * Three marked mobs as Hypixel has them, each mob spawned just before its name tag: a starred husk with a plain one
	 * standing nearer its tag (so only pairing by id finds the right one, {@code MobPairing.bodyId}), a Fel enderman and
	 * a miniboss. Husks don't burn in daylight; NBT given to {@code summon} skips the random jockeys and gear.
	 */
	private void starredMobs(String name) {
		server.runCommand("difficulty easy");
		context.runOnClient(mc -> {
			mc.player.setYRot(0);
			mc.player.setXRot(0);
		});
		String body = " {NoAI:1b,Silent:1b,PersistenceRequired:1b,Invulnerable:1b,Tags:[\"stars\",\"%s\"]}";
		String tag = " {Invisible:1b,Marker:1b,NoGravity:1b,CustomNameVisible:1b,Tags:[\"stars\"],CustomName:\"%s\"}";
		server.runCommand("execute at @p run summon husk ~0.5 ~ ~6" + body.formatted("star"));
		server.runCommand("execute at @p run summon armor_stand ~0 ~2.2 ~6" + tag.formatted("§8[§7Lv90§8] §6✯ §aZombie Commander §e512k§f/§a1.2M§c❤"));
		server.runCommand("execute at @p run summon husk ~-0.2 ~ ~6.1" + body.formatted("plain"));
		server.runCommand("execute at @p run summon enderman ~-2.5 ~ ~6" + body.formatted("fel"));
		server.runCommand("execute at @p run summon armor_stand ~-2.5 ~3.2 ~6" + tag.formatted("§6✯ §dFel §a250k§c❤"));
		server.runCommand("execute at @p run summon husk ~2.8 ~ ~6" + body.formatted("mini"));
		server.runCommand("execute at @p run summon armor_stand ~2.8 ~2.2 ~6" + tag.formatted("§6✯ §cLost Adventurer §a4M§c❤"));
		await(context, "Mobs in sight", "3", () -> status("starred_mobs"));
		await(context, "Where the starred box is, east of the player", "0.5", () -> {
			double px = Minecraft.getInstance().player.getX();
			return starred().highlights().stream().filter(h -> h.outline() == StarredMobsFeature.colour(MobKind.STARRED))
					.map(h -> String.format(java.util.Locale.ROOT, "%.1f", (h.minX() + h.maxX()) / 2 - px)).collect(Collectors.joining(" "));
		});
		check(context.computeOnClient(mc -> starred().highlights().size()) == 4, "A box for each and a band for the Fel");
		check(context.computeOnClient(mc -> starred().bracketed().size()) == 3, "Lock-on brackets round each mob, none round the band");
		guiScale(context, 2);
		picture(name + "mobs");
		// The lock-on brackets close up (the mobs are 6 blocks ahead), then the plain box for comparison.
		picture(name + "lockon-scale2");
		command(context, "dk set starred_mobs highlight_style box");
		check(context.computeOnClient(mc -> starred().bracketed().isEmpty()), "No brackets in the Box style");
		picture(name + "lockon-box-scale2");
		command(context, "dk set starred_mobs highlight_style lock_on");
		guiScale(context, 4);
		picture(name + "lockon-scale4");
		// The crosshair on the starred husk (0.5 east, 6 south; the plain one beside it stays off the line).
		context.runOnClient(mc -> mc.player.setYRot((float) -Math.toDegrees(Math.atan2(0.5, 6))));
		await(context, "Target card on the starred husk", "Zombie Commander", () -> {
			var t = targetCard().shown();
			return t == null ? "none" : t.name();
		});
		context.waitTicks(4);
		picture(name + "card-scale4");
		guiScale(context, 2);
		picture(name + "card-scale2");
		alsoInVigil(name, "card-scale2", "card-scale4");
		context.runOnClient(mc -> mc.player.setYRot(0));
		guiScale(context, 4);
		server.runCommand("kill @e[tag=star]");
		await(context, "Mobs in sight after a kill", "2", () -> status("starred_mobs"));
		server.runCommand("kill @e[tag=stars]");
		server.runCommand("kill @e[type=armor_stand]");
		await(context, "Mobs in sight after the room", "0", () -> status("starred_mobs"));
	}

	/**
	 * The lock-on brackets at 3, 10 and 20 blocks (three starred husks, each beside the last so none hides another), at GUI
	 * scale 2 and 4: the arms must still read at 20 blocks. Lock on in every theme for these pictures.
	 */
	private void bracketsAtDistance(String name) {
		command(context, "dk set starred_mobs highlight_style lock_on");
		context.runOnClient(mc -> {
			mc.player.setYRot(0);
			mc.player.setXRot(0);
		});
		String body = " {NoAI:1b,Silent:1b,PersistenceRequired:1b,Invulnerable:1b,Tags:[\"stars\"]}";
		String tag = " {Invisible:1b,Marker:1b,NoGravity:1b,CustomNameVisible:1b,Tags:[\"stars\"],CustomName:\"%s\"}";
		double[][] spots = {{-1.5, 3}, {0.5, 10}, {3, 20}};
		for (double[] s : spots) {
			String at = "~%s ~ ~%s".formatted(s[0], s[1]);
			server.runCommand("execute at @p run summon husk " + at + body);
			server.runCommand("execute at @p run summon armor_stand ~%s ~2.2 ~%s".formatted(s[0], s[1])
					+ tag.formatted("§8[§7Lv90§8] §6✯ §aZombie Commander §e512k§f/§a1.2M§c❤"));
		}
		await(context, "Three mobs at 3, 10 and 20 blocks", "3", () -> status("starred_mobs"));
		check(context.computeOnClient(mc -> starred().bracketed().size()) == 3, "Brackets round all three");
		guiScale(context, 2);
		context.waitTicks(4);
		picture(name + "lockon-far-scale2");
		guiScale(context, 4);
		context.waitTicks(4);
		picture(name + "lockon-far-scale4");
		server.runCommand("kill @e[tag=stars]");
		server.runCommand("kill @e[type=armor_stand]");
		await(context, "Mobs in sight after the far ones", "0", () -> status("starred_mobs"));
	}

	/**
	 * A teammate in the crosshair, then Storm's bar at 40 % with nothing in it: the target card shows him with 160M of 400M (floor 7), at
	 * GUI scale 4 and 2. Then the bar goes, and the card after its linger.
	 */
	private void bossCard(String name) {
		// First a teammate: Notch, 0.5 east and 5 south; the card has his face and class.
		context.runOnClient(mc -> mc.player.setYRot((float) -Math.toDegrees(Math.atan2(0.5, 5))));
		await(context, "Target card on Notch", "Notch ?", StagedRunGameTest::cardLine);
		context.waitTicks(4);
		picture(name + "card-mate-scale4");
		guiScale(context, 2);
		picture(name + "card-mate-scale2");
		alsoInVigil(name, "card-mate-scale2", "card-mate-scale4");
		context.runOnClient(mc -> mc.player.setYRot(0));
		server.runCommand("bossbar add dungeonkit:storm " + text("§e﴾ §c§lStorm §e﴿"));
		server.runCommand("bossbar set dungeonkit:storm value 40");
		server.runCommand("bossbar set dungeonkit:storm players @a");
		await(context, "Target card on Storm's bar", "Storm 160M", StagedRunGameTest::cardLine);
		context.waitTicks(4);
		picture(name + "card-boss-scale4");
		guiScale(context, 2);
		picture(name + "card-boss-scale2");
		alsoInVigil(name, "card-boss-scale2", "card-boss-scale4");
		server.runCommand("bossbar remove dungeonkit:storm");
		await(context, "Target card after Storm's bar", "none", StagedRunGameTest::cardLine);
	}

	/** The card's target and the number in its bar, or "none". */
	private static String cardLine() {
		var t = targetCard().shown();
		return t == null ? "none" : t.name() + " " + HealthText.of(t.health());
	}

	/**
	 * In the Competitive run, the same moment in Vigil and Orbit at GUI scale 2 and 4 (neither has a run of its own); back to 4
	 * after.
	 */
	private void alsoInVigil(String name, String scale2, String scale4) {
		if (name.contains("competitive")) {
			for (String theme : List.of("vigil", "orbit")) {
				command(context, "dk set theme " + theme);
				context.waitTicks(2);
				guiScale(context, 2);
				picture("run-" + theme + "-" + scale2);
				guiScale(context, 4);
				picture("run-" + theme + "-" + scale4);
			}
			command(context, "dk set theme competitive");
		}
		guiScale(context, 4);
	}

	/**
	 * In the Cryptlight run, the same moment in Orbit at GUI scale 4 and 2 ({@code run-orbit-<what>-s4/-s2}), then
	 * Cryptlight again at scale 4. Orbit is Cryptlight's layout, so the panels stand where they stood.
	 */
	private void alsoInOrbit(String name, String what) {
		if (!name.contains("cryptlight")) return;
		command(context, "dk set theme orbit");
		context.waitTicks(2);
		check(context.computeOnClient(mc -> dev.dungeonkit.ui.Look.current() == dev.dungeonkit.ui.Look.ORBIT), "Orbit not drawn");
		guiScale(context, 4);
		picture("run-orbit-" + what + "-s4");
		guiScale(context, 2);
		context.waitTicks(SIDEBAR_BACK_TICKS);
		picture("run-orbit-" + what + "-s2");
		guiScale(context, 4);
		command(context, "dk set theme cryptlight");
		context.waitTicks(2);
	}

	/**
	 * Run splits, Party and Score set small (as the HUD editor does, saved with their place): their header line alone, the
	 * others close up; Splits says its last delta, Score its rank beside the number. In the run's theme at GUI scale 4 and 2, and Orbit or Vigil the same ({@code run-<theme>-small-s4/-s2}).
	 */
	private void small(String name) {
		Map<String, HudPosition> small = new java.util.HashMap<>();
		for (String id : List.of("run_splits", "teammates", "score_estimate")) small.put(id, HudStack.COLUMN.withSmall(true));
		context.runOnClient(mc -> DungeonKit.CONFIG.hud().apply(small));
		String theme = name.contains("cryptlight") ? "cryptlight" : "competitive";
		for (String look : theme.equals("cryptlight") ? List.of("cryptlight", "orbit") : List.of("competitive", "vigil")) {
			command(context, "dk set theme " + look);
			context.waitTicks(2);
			guiScale(context, 4);
			check("Splits".equals(context.computeOnClient(mc -> DungeonKit.HUD.all().stream()
					.filter(e -> e.id().equals("run_splits")).findFirst().orElseThrow().live().title())), "Splits not up");
			String scoreSmall = context.computeOnClient(mc -> DungeonKit.HUD.all().stream()
					.filter(e -> e.id().equals("score_estimate")).findFirst().orElseThrow().live().smallValue());
			check(scoreSmall != null && scoreSmall.matches("\\d+ [A-S]\\+?"), "Score's small form without its rank: " + scoreSmall);
			picture("run-" + look + "-small-s4");
			guiScale(context, 2);
			context.waitTicks(SIDEBAR_BACK_TICKS);
			picture("run-" + look + "-small-s2");
		}
		Map<String, HudPosition> back = new java.util.HashMap<>();
		for (String id : small.keySet()) back.put(id, null);
		context.runOnClient(mc -> DungeonKit.CONFIG.hud().apply(back));
		command(context, "dk set theme " + theme);
		context.waitTicks(2);
		guiScale(context, 4);
	}

	/**
	 * "When S+ came" (off on a fresh install), turned on for the table after the run: its last row is the moment the estimate
	 * first had S+, in the flawless run as the boss began, a dash in the other one, which never got there. In the run's theme
	 * and Orbit or Vigil, at GUI scale 4 and 2 ({@code run-<theme>-end-s-plus-s4/-s2}); then off again.
	 */
	private void sPlusRow(String name, boolean flawless) {
		context.runOnClient(mc -> splitsOptions().set(RunSplits.S_PLUS_KEY, true));
		String theme = name.contains("cryptlight") ? "cryptlight" : "competitive";
		for (String look : theme.equals("cryptlight") ? List.of("cryptlight", "orbit") : List.of("competitive", "vigil")) {
			command(context, "dk set theme " + look);
			context.waitTicks(2);
			guiScale(context, 4);
			String at = context.computeOnClient(mc -> rowValue("run_splits", RunSplits.S_PLUS));
			check(flawless ? at.matches("\\d+:\\d\\d(\\.\\d)?") : at.equals(Theme.UNKNOWN), "S+ row of the table: " + at);
			picture("run-" + look + "-end-s-plus-s4");
			guiScale(context, 2);
			context.waitTicks(SIDEBAR_BACK_TICKS);
			picture("run-" + look + "-end-s-plus-s2");
		}
		context.runOnClient(mc -> splitsOptions().set(RunSplits.S_PLUS_KEY, false));
		command(context, "dk set theme " + theme);
		context.waitTicks(2);
		guiScale(context, 4);
	}

	private static dev.dungeonkit.core.config.OptionValues splitsOptions() {
		return DungeonKit.CONFIG.feature(RunSplits.SPEC.id()).orElseThrow().options();
	}

	private static TargetCardFeature targetCard() {
		return DungeonKit.HUD.all().stream().filter(e -> e instanceof TargetCardFeature).map(e -> (TargetCardFeature) e)
				.findFirst().orElseThrow();
	}

	/**
	 * The floor 5 boss: red wool at the ceiling's place and three Livids as players only the client knows (Hypixel's are NPCs); the
	 * real one is outlined and named on the panel, which is turned on here (off on a fresh install). Then the wool turns lime.
	 */
	private void livid(String name) {
		side("Time Elapsed: ", "§a0s");
		side("⏣", line(SIDEBAR, "⏣").replace("F7", "F5"));
		await(context, "Floor", Optional.of(new Floor(false, 5)), () -> state().floor());
		say("Mort");
		clock("04m 10s");
		command(context, "dk set real_livid panel on");
		server.runCommand("setblock " + Livid.WOOL_X + " " + Livid.WOOL_Y + " " + Livid.WOOL_Z + " minecraft:red_wool");
		tell("§c[BOSS] Livid§r§f: Welcome, you've arrived right on time. I am Livid, the Master of Shadows."); // synthetic: colours as the Watcher's
		await(context, "In Livid's boss", true, () -> state().inBoss());
		// First boss countdowns: 340 ticks until Livid can be hurt, on the Cooldowns panel.
		check(context.computeOnClient(mc -> rowValue("second_life", "Livid")).startsWith("0:1"), "Livid's wait counts down from 0:17.0");
		picture(name + "livid-wait-s4");
		List<String> names = List.of("Smile Livid", "Hockey Livid", "Purple Livid");
		double[] right = {-2.5, 0, 2.5};
		context.runOnClient(mc -> {
			mc.player.setYRot(0);
			mc.player.setXRot(0);
			for (int i = 0; i < names.size(); i++) {
				RemotePlayer p = new RemotePlayer(mc.level, new GameProfile(UUID.nameUUIDFromBytes(names.get(i).getBytes(StandardCharsets.UTF_8)), names.get(i)));
				p.setId(FIRST_LIVID - i);
				p.snapTo(mc.player.getX() - right[i], mc.player.getY(), mc.player.getZ() + 6, 180, 0);
				p.setYHeadRot(180);
				mc.level.addEntity(p);
			}
		});
		await(context, "Real Livid", "Red", () -> status("real_livid"));
		await(context, "The box on Hockey Livid, east of the player", "0.0", () -> lividBoxEast());
		check(context.computeOnClient(mc -> livid().bracketed().size()) == 1, "Lock-on brackets round the real Livid");
		picture(name + "livid-s4");
		guiScale(context, 2);
		picture(name + "livid-s2");
		guiScale(context, 4);
		for (String theme : List.of("cryptlight", "vigil", "orbit")) {
			command(context, "dk set theme " + theme);
			context.waitTicks(2);
			picture(name + theme + "-livid-s4");
		}
		command(context, "dk set theme competitive");
		server.runCommand("setblock " + Livid.WOOL_X + " " + Livid.WOOL_Y + " " + Livid.WOOL_Z + " minecraft:lime_wool");
		await(context, "Real Livid after the wool changed", "Lime", () -> status("real_livid"));
		await(context, "The box on Smile Livid, west of the player", "2.5", () -> lividBoxEast());
		command(context, "dk set real_livid panel off");
		context.runOnClient(mc -> {
			for (int i = 0; i < names.size(); i++) mc.level.removeEntity(FIRST_LIVID - i, Entity.RemovalReason.DISCARDED);
		});
		await(context, "No box with the Livids gone", true, () -> livid().highlights().isEmpty());
		server.runCommand("setblock " + Livid.WOOL_X + " " + Livid.WOOL_Y + " " + Livid.WOOL_Z + " minecraft:air");
		// The welcome again, and its wait to the end: the row goes and "Hit Livid now" comes.
		tell("§c[BOSS] Livid§r§f: Welcome, you've arrived right on time. I am Livid, the Master of Shadows."); // synthetic: colours
		await(context, "Livid's wait from the top", true, () -> rowValue("second_life", "Livid").startsWith("0:1"));
		for (int i = 0; i < 400 && context.computeOnClient(mc -> rowValue("second_life", "Livid")).startsWith("0:"); i++) context.waitTick();
		await(context, "The alert when Livid can be hurt", "Hit Livid now", () -> alertTitle());
		picture(name + "livid-hit-s4");
		// The line that starts the fight itself (NoammAddons RunSplits.kt; colours synthetic): Run splits' "Livid" row after "Boss".
		clock("05m 02s");
		tell("§c[BOSS] Livid§r§f: I respect you for making it to here, but I'll be your undoing.");
		await(context, "Livid's row in Run splits has a time", true, () -> rowValue("run_splits", "Livid").contains(":"));
		picture(name + "livid-split-s4");
		leaveByTheSidebar();
	}

	/**
	 * The arrow device of section 3 at its place (frames at x -2, y 120 to 124, z 75 to 79, on a wall at x -3), board 0 with three arrows
	 * wrong: their clicks on them, nothing on the right ones, then "Aligned" once they are turned. The player stands on a platform in
	 * front of it, looking at it, and goes back afterwards.
	 */
	private void arrowAlign(String name, String theme) {
		double[] back = context.computeOnClient(mc -> new double[] {mc.player.getX(), mc.player.getY(), mc.player.getZ(),
				mc.player.getYRot(), mc.player.getXRot()});
		int x = ArrowAlign.X, y = ArrowAlign.Y, z = ArrowAlign.Z;
		server.runCommand("fill %d %d %d %d %d %d minecraft:air".formatted(x, y, z - 1, x + 7, y + 6, z + 5));
		server.runCommand("fill %d %d %d %d %d %d minecraft:stone".formatted(x - 1, y - 1, z - 1, x - 1, y + 5, z + 5));
		server.runCommand("fill %d %d %d %d %d %d minecraft:stone".formatted(x, y - 1, z - 1, x + 7, y - 1, z + 5));
		int[] board = ArrowAlign.board(0);
		int[] now = board.clone();
		now[0] = (board[0] + 6) % 8; // two clicks
		now[11] = (board[11] + 7) % 8; // one
		now[23] = (board[23] + 3) % 8; // five
		server.runOnServer(s -> {
			ServerLevel level = s.getPlayerList().getPlayers().getFirst().level();
			for (int i = 0; i < ArrowAlign.SIZE; i++) {
				if (now[i] == ArrowAlign.EMPTY) continue;
				ItemFrame frame = new ItemFrame(level, new BlockPos(x, y + i % ArrowAlign.SIDE, z + i / ArrowAlign.SIDE), Direction.EAST);
				frame.setItem(new ItemStack(Items.ARROW));
				frame.setRotation(now[i]);
				level.addFreshEntity(frame);
			}
		});
		server.runCommand(String.format(java.util.Locale.ROOT, "tp @p %.1f %d %.1f 90 -8", x + 6.5, y, z + 2.5));
		await(context, "Arrow Align labels", List.of("2", "1", "5"), StagedRunGameTest::arrowLabels);
		picture(name + "arrows-s4");
		guiScale(context, 2);
		picture(name + "arrows-s2");
		guiScale(context, 4);
		for (String other : List.of("competitive", "vigil", "orbit")) {
			command(context, "dk set theme " + other);
			context.waitTicks(2);
			picture(name + other + "-arrows-s4");
		}
		command(context, "dk set theme " + theme);
		arrowFrames(frame -> frame.setRotation(board[ArrowAlign.index(frame.blockPosition().getY(), frame.blockPosition().getZ())]));
		await(context, "Arrow Align once all are right", List.of("Aligned"), StagedRunGameTest::arrowLabels);
		picture(name + "arrows-aligned");
		arrowFrames(Entity::discard); // no drops, unlike /kill
		server.runCommand("fill %d %d %d %d %d %d minecraft:air".formatted(x - 1, y - 1, z - 1, x + 7, y + 6, z + 5));
		server.runCommand(String.format(java.util.Locale.ROOT, "tp @p %.2f %.2f %.2f %.1f %.1f", back[0], back[1], back[2], back[3], back[4]));
		await(context, "No arrow labels with the device gone", List.of(), StagedRunGameTest::arrowLabels);
	}

	/**
	 * The first two terminals of section 1 at their places (spots 110/113/73 and 110/119/79), each an invisible armour stand named
	 * "Inactive Terminal" over one named "CLICK HERE", as Hypixel has them (synthetic: the exact offsets). Both carry "Terminal"; once
	 * the lower one is renamed "Terminal Active" its label goes. The player stands west of them, looking east, and goes back afterwards.
	 */
	private void openTerminals(String name, String theme) {
		double[] back = context.computeOnClient(mc -> new double[] {mc.player.getX(), mc.player.getY(), mc.player.getZ(),
				mc.player.getYRot(), mc.player.getXRot()});
		server.runCommand("fill 100 112 68 114 128 84 minecraft:air");
		server.runCommand("fill 100 112 68 114 112 84 minecraft:stone");
		server.runCommand("fill 108 118 77 112 118 81 minecraft:stone");
		String stand = " {Invisible:1b,NoGravity:1b,CustomNameVisible:1b,Tags:[\"terms\",\"%s\"],CustomName:\"%s\"}";
		for (String[] t : new String[][] {{"t0", "110.5 113.02 73.5", "110.5 112.665 73.5"},
				{"t1", "110.5 119.02 79.5", "110.5 118.665 79.5"}}) {
			server.runCommand("summon armor_stand " + t[1] + stand.formatted(t[0], "§cInactive Terminal"));
			server.runCommand("summon armor_stand " + t[2] + stand.formatted(t[0] + "click", "§e§lCLICK HERE"));
		}
		server.runCommand("tp @p 103.5 113 76.5 -90 -12");
		await(context, "Open terminal labels", List.of("Terminal", "Terminal"), StagedRunGameTest::terminalLabels);
		picture(name + "terminals-s4");
		guiScale(context, 2);
		picture(name + "terminals-s2");
		guiScale(context, 4);
		for (String other : List.of("competitive", "vigil", "orbit")) {
			command(context, "dk set theme " + other);
			context.waitTicks(2);
			picture(name + other + "-terminals-s4");
		}
		command(context, "dk set theme " + theme);
		server.runCommand("data merge entity @e[tag=t0,limit=1] {CustomName:\"§aTerminal Active\"}");
		await(context, "One open terminal once the other is done", 1, () -> terminalLabels().size());
		picture(name + "terminals-one-done");
		server.runCommand("kill @e[tag=terms]");
		server.runCommand("fill 100 112 68 114 128 84 minecraft:air");
		server.runCommand(String.format(java.util.Locale.ROOT, "tp @p %.2f %.2f %.2f %.1f %.1f", back[0], back[1], back[2], back[3], back[4]));
		context.waitTicks(SETTLE_TICKS);
	}

	private static List<String> terminalLabels() {
		return DungeonKit.openTerminals().labels().stream().map(WorldLabel::text).toList();
	}

	/**
	 * "Blood mobs ready" for a Healer with "Only as Mage" off: the Run overview's "Blood" row counts down from the blood door (F7: 420
	 * ticks), in every theme and at GUI scale 2, then "Ready" with the alert. Switching the option back on takes the row away.
	 */
	/**
	 * Maxor's enraged line as a subtitle, as NoammAddons' F7Titles.kt reads it, then as chat, as its Abilities.kt does: one "Use your
	 * ultimate" for the Healer, and the chat line after it shows nothing new.
	 */
	private void ultimate(String name) {
		// synthetic: the colours
		String enraged = "§c⚠ §5Maxor §cis enraged! ⚠";
		server.runCommand("title @a subtitle " + text(enraged));
		alert("Use your ultimate", "Maxor is enraged", name + "alert-ultimate");
		context.runOnClient(mc -> DungeonKit.ALERTS.clear());
		tell(enraged);
		context.waitTicks(SETTLE_TICKS);
		noAlert();
	}

	/**
	 * The Quiz failed by Steve: a warning toast that names him and the Architect's First Draft. Then the line its user sees after a
	 * reset: "Quiz is open again". The tab list keeps the ✖ (the run's score is staged with it), which the feature takes as not caught
	 * up yet, so nothing more comes. Both gone before the clearing pictures.
	 */
	private void puzzleFailed(String name) {
		toast("Quiz failed by Steve", PuzzleFailsFeature.DRAFT);
		picture(name + "toast-puzzle-failed");
		tell("You used the Architect's First Draft to reset Quiz!");
		await(context, "Toast \"Quiz is open again\"", true, () -> toastUp("Quiz is open again"));
		picture(name + "toast-puzzle-open-again");
		guiScale(context, 2);
		picture(name + "toast-puzzle-open-again-s2");
		guiScale(context, 4);
		awaitNoToast();
		check(context.computeOnClient(mc -> DungeonKit.TOASTS.visible().isEmpty()), "A puzzle toast came back");
	}

	private void bloodMobs(String name, String theme) {
		command(context, "dk set blood_mobs only_mage off");
		await(context, "Blood row counting down", true,
				() -> rowValue("run_overview", "Blood").matches("0:(1\\d|0[2-9])"));
		picture(name + "blood-wait-s4");
		guiScale(context, 2);
		picture(name + "blood-wait-s2");
		guiScale(context, 4);
		for (String other : List.of("competitive", "vigil", "orbit")) {
			command(context, "dk set theme " + other);
			context.waitTicks(2);
			picture(name + other + "-blood-wait-s4");
		}
		command(context, "dk set theme " + theme);
		// The wait is longer than an await's timeout: tick until it is nearly over.
		for (int i = 0; i < 30 && context.computeOnClient(mc -> DungeonKit.bloodMobs().bloodLeft()) > 3; i++) context.waitTicks(20);
		alert("Blood mobs ready", null, name + "alert-blood-mobs");
		await(context, "Blood row once the mobs can be hit", "Ready", () -> rowValue("run_overview", "Blood"));
		command(context, "dk set blood_mobs only_mage on");
		await(context, "Blood row for a Healer with Only as Mage on", "no row", () -> rowValue("run_overview", "Blood"));
	}

	/** Does {@code what} to each item frame on the arrow device's wall, on the server. */
	private void arrowFrames(java.util.function.Consumer<ItemFrame> what) {
		int x = ArrowAlign.X, y = ArrowAlign.Y, z = ArrowAlign.Z;
		server.runOnServer(s -> s.getPlayerList().getPlayers().getFirst().level().getEntitiesOfClass(ItemFrame.class,
				new net.minecraft.world.phys.AABB(x, y, z, x + 1, y + ArrowAlign.SIDE, z + ArrowAlign.SIDE)).forEach(what));
	}

	private static List<String> arrowLabels() {
		return DungeonKit.arrowAlign().labels().stream().map(WorldLabel::text).toList();
	}

	/** How far east of the player the real Livid's box is (west is on the right looking south), "none" without one. */
	private String lividBoxEast() {
		List<WorldHighlight> boxes = livid().highlights();
		if (boxes.isEmpty()) return "none";
		WorldHighlight h = boxes.getFirst();
		return String.format(java.util.Locale.ROOT, "%.1f", (h.minX() + h.maxX()) / 2 - Minecraft.getInstance().player.getX());
	}

	private static RealLividFeature livid() {
		return DungeonKit.HUD.all().stream().filter(e -> e instanceof RealLividFeature).map(e -> (RealLividFeature) e)
				.findFirst().orElseThrow();
	}

	private static StarredMobsFeature starred() {
		return DungeonKit.HUD.all().stream().filter(e -> e instanceof StarredMobsFeature).map(e -> (StarredMobsFeature) e)
				.findFirst().orElseThrow();
	}

	private void lantern(int east, int up, int south, String block) {
		server.runCommand("execute at @p align xyz run setblock ~" + east + " ~" + up + " ~" + south + " minecraft:" + block);
	}

	private static CreeperBeamFeature creeper() {
		return DungeonKit.HUD.all().stream().filter(e -> e instanceof CreeperBeamFeature).map(e -> (CreeperBeamFeature) e)
				.findFirst().orElseThrow();
	}

	/** The numbers on the lanterns, in the order the feature gives them. */
	private static List<String> creeperLabels() {
		return creeper().labels().stream().map(WorldLabel::text).toList();
	}

	/** A hit that leaves a quarter of the hearts, and a heal: the alert comes once, and nothing after the heal. */
	/**
	 * "Fade for Tab and F3": while the player list key is held the panels fade to a quarter and come back when it is let go;
	 * under the debug screen they aren't drawn. In the Cryptlight run only.
	 */
	private void makeWay(String name) {
		if (!name.contains("cryptlight")) return;
		context.getInput().holdKey(o -> o.keyPlayerList);
		await(context, "Panels under the player list", StepAside.UNDER_PLAYER_LIST, () -> DungeonKit.STEP_ASIDE.getAlpha());
		picture(name + "tab-held-s4");
		context.getInput().releaseKey(o -> o.keyPlayerList);
		await(context, "Panels after the player list", 1f, () -> DungeonKit.STEP_ASIDE.getAlpha());
		context.runOnClient(mc -> mc.debugEntries.setOverlayVisible(true));
		await(context, "Panels under the debug screen", true, () -> DungeonKit.STEP_ASIDE.getHidden());
		picture(name + "f3-s4");
		context.runOnClient(mc -> mc.debugEntries.setOverlayVisible(false));
		await(context, "Panels after the debug screen", false, () -> DungeonKit.STEP_ASIDE.getHidden());
	}

	private void lowHealth(String name, boolean plain) {
		noAlert();
		String mode = context.computeOnClient(mc -> mc.gameMode.getPlayerMode().getName());
		server.runCommand("gamemode survival @p");
		server.runCommand("damage @p 15 minecraft:generic");
		alert("Low health", plain ? null : "Heal or step back", name + "alert-low-health");
		server.runCommand("effect give @p minecraft:instant_health 1 4");
		await(context, "Healed over 60%", true, () -> {
			var player = Minecraft.getInstance().player;
			return player.getHealth() >= player.getMaxHealth() * 0.6f;
		});
		server.runCommand("gamemode " + mode + " @p");
		noAlert();
	}

	/** The texts over the blazes, in the order the feature gives them. */
	private static List<String> blazeLabels() {
		return DungeonKit.HUD.all().stream().filter(e -> e instanceof HigherOrLowerFeature).findFirst()
				.map(e -> ((HigherOrLowerFeature) e).labels().stream().map(WorldLabel::text).toList()).orElse(List.of());
	}

	/**
	 * The dungeon map in the ninth hotbar slot, as Hypixel keeps it: F7's grid (16 px rooms, 4 px gaps, corner 5/5), the entrance, a
	 * cleared room, a puzzle with every secret, an opened 2×1 room and two grey ones beside doors: 3 rooms left. Not the selected slot,
	 * so the server doesn't draw the world over it.
	 */
	private void dungeonMap() {
		server.runOnServer(s -> {
			ServerPlayer player = s.getPlayerList().getPlayers().getFirst();
			ServerLevel level = player.level();
			ItemStack map = MapItem.create(level, 0, 0, (byte) 0, false, false);
			byte[] c = MapItem.getSavedData(map, level).colors;
			Arrays.fill(c, (byte) 0);
			mapRoom(c, 3, 5, 1, 30, 0);
			mapRoom(c, 3, 4, 1, 63, 34);
			mapDoor(c, 3, 4, false, 63);
			mapRoom(c, 1, 4, 2, 63, 0);
			mapDoor(c, 2, 4, true, 63);
			mapRoom(c, 4, 4, 1, 66, 30);
			mapDoor(c, 3, 4, true, 63);
			mapRoom(c, 3, 3, 1, 85, 119);
			mapDoor(c, 3, 3, false, 85);
			mapRoom(c, 1, 3, 1, 85, 119);
			mapDoor(c, 1, 3, false, 85);
			player.getInventory().setItem(8, map);
		});
		await(context, "Rooms left from the map", "3", () -> rowValue("run_overview", "Rooms left"));
		// A first map unlocks recipes, and the game says so in a toast of its own; Hypixel doesn't.
		context.waitTicks(SETTLE_TICKS);
		context.runOnClient(mc -> mc.gui.toastManager().clear());
	}

	/** Squares {@code gx}..{@code gx + w - 1} on row {@code gy} of F7's map in {@code colour}, {@code mark} (0: none) in the first. */
	private static void mapRoom(byte[] c, int gx, int gy, int w, int colour, int mark) {
		int x0 = 5 + gx * 20, y0 = 5 + gy * 20;
		for (int y = y0; y < y0 + 16; y++) for (int x = x0; x < x0 + (w - 1) * 20 + 16; x++) c[y * 128 + x] = (byte) colour;
		if (mark != 0) for (int y = y0 + 6; y < y0 + 10; y++) for (int x = x0 + 6; x < x0 + 10; x++) c[y * 128 + x] = (byte) mark;
	}

	/** A door from square {@code gx}/{@code gy} to the one right of it ({@code right}) or below it. */
	private static void mapDoor(byte[] c, int gx, int gy, boolean right, int colour) {
		int x0 = 5 + gx * 20 + (right ? 16 : 5), y0 = 5 + gy * 20 + (right ? 5 : 16);
		for (int y = y0; y < y0 + (right ? 6 : 4); y++) for (int x = x0; x < x0 + (right ? 4 : 6); x++) c[y * 128 + x] = (byte) colour;
	}

	/** A mark {@code east} and {@code up} of the player's feet, in place of the button there. */
	private void mark(int east, int up, byte colour) {
		server.runOnServer(s -> {
			ServerPlayer player = s.getPlayerList().getPlayers().getFirst();
			ServerLevel level = player.level();
			BlockPos at = player.blockPosition().offset(east, up, 3);
			level.setBlockAndUpdate(at, Blocks.AIR.defaultBlockState());
			ItemStack map = MapItem.create(level, 0, 0, (byte) 0, false, false);
			Arrays.fill(MapItem.getSavedData(map, level).colors, colour);
			ItemFrame frame = new ItemFrame(level, at, Direction.NORTH);
			frame.setItem(map);
			level.addFreshEntity(frame);
		});
	}

	/** Section 1's gate block ({@link GoldorGates#spot}) in the test world. */
	private void gateBlock(String block) {
		GoldorGates.Spot at = GoldorGates.spot(1);
		server.runCommand(String.format(Locale.ROOT, "forceload add %d %d", at.x, at.z)); // 7 chunks from spawn
		server.runCommand(String.format(Locale.ROOT, "setblock %d %d %d %s", at.x, at.y, at.z, block));
	}

	/**
	 * "Gate from its blocks": the rest of section 1 done and the gate about to open, then its block taken away without the line
	 * that says it fell. The panel goes on to section 2 all the same. Once, in the first run.
	 */
	private void gateFromItsBlocks(String name) {
		GoldorGates.Spot spot = GoldorGates.spot(1);
		BlockPos at = new BlockPos(spot.x, spot.y, spot.z);
		// The client loads only a few chunks around the player in a test: stand below the gate for a moment.
		String back = server.computeOnServer(s -> {
			ServerPlayer p = s.getPlayerList().getPlayers().getFirst();
			return String.format(Locale.ROOT, "tp @a %.2f %.2f %.2f", p.getX(), p.getY(), p.getZ());
		});
		// "Outline the gate": stand in front of the gate's box (GoldorGates.box, up in the air in this flat world) on a barrier,
		// looking at it, so the outline is in the picture.
		GoldorGates.Box box = GoldorGates.box(1);
		int standX = (box.minX + box.maxX) / 2, standY = box.minY + 8, standZ = box.minZ - 14;
		server.runCommand(String.format(Locale.ROOT, "setblock %d %d %d barrier", standX, standY - 1, standZ));
		server.runCommand(String.format(Locale.ROOT, "tp @a %d.5 %d %d.5 0 -10", standX, standY, standZ));
		await(context, "Section 1's gate in a loaded chunk", true, () -> context.computeOnClient(mc -> mc.level.isLoaded(at)
				&& mc.level.getBlockState(at).is(Blocks.CRACKED_STONE_BRICKS)));
		for (int i = 4; i <= 7; i++) tell("§bSteve§r§a activated a terminal! (§r§c" + i + "§r§a/7)");
		await(context, "Gate row with the tasks done", "Closed", () -> context.computeOnClient(mc -> rowValue("terminal_progress", "Gate")));
		await(context, "The gate's outline after the last task", 1, () -> context.computeOnClient(mc -> sections().highlights().size()));
		picture(name + "09a-gate-outline-s4");
		tell(line(GOLDOR, "will open"));
		await(context, "Gate row after its line", "Opening", () -> context.computeOnClient(mc -> rowValue("terminal_progress", "Gate")));
		picture(name + "09b-gate-opening-s4");
		gateBlock("air");
		await(context, "Section 2 after the gate's block fell", "0/8 no row", () -> context.computeOnClient(mc ->
				DungeonKit.HUD.all().stream().filter(e -> e.id().equals("terminal_progress") && e.live() != null).findFirst()
						.map(e -> e.live().status()).orElse("not up") + " " + rowValue("terminal_progress", "Gate")));
		await(context, "No outline once the gate fell", 0, () -> context.computeOnClient(mc -> sections().highlights().size()));
		picture(name + "09c-gate-fell-s4");
		server.runCommand(back);
		server.runCommand(String.format(Locale.ROOT, "setblock %d %d %d air", standX, standY - 1, standZ));
	}

	/** Terminal progress, which has no static accessor of its own. */
	private static TerminalProgressFeature sections() {
		return DungeonKit.HUD.all().stream().filter(e -> e instanceof TerminalProgressFeature).map(e -> (TerminalProgressFeature) e)
				.findFirst().orElseThrow();
	}

	/** Everything done that still could be. */
	private void tabBeforeTheBoss() {
		tab.set("jeb_", "§r§8[§r§9150§r§8] §r§7jeb_ §r§f(§r§dArcher XL§r§f)§r");
		tab.set("Completed Rooms", "§r Completed Rooms: §r§d26§r");
		tab.set("§b42", "§r Secrets Found: §r§b118§r");
		tab.set("35.5%", "§r Secrets Found: §r§e100%§r");
		tab.set("Crypts: §r§63§r", "§r Crypts: §r§65§r");
		tab.set("???", "§r Ice Fill: §r§8[§r§a§l✔§r§8]§r");
		tab.send();
	}

	/** What comes neither by chat, sidebar nor tab list: the action bar, a subtitle, and the boss bar that alone starts M7's last phase. */
	private void masterMode() {
		statues();
		side("Time Elapsed: ", "§a0s");
		side("⏣", line(SIDEBAR, "⏣").replace("F7", "M7"));
		await(context, "Floor", Optional.of(new Floor(true, 7)), () -> state().floor());
		say("Mort");
		clock("09m 41s");
		server.runCommand("title @a actionbar " + text("§c1,234/1,234❤     §76/10 Secrets§r     §b567/890✎ Mana"));
		await(context, "Room secrets is up", true, () -> panels().contains("room_secrets"));
		say("Maxor§r");
		await(context, "Boss phase", Optional.of(BossPhase.MAXOR), () -> state().bossPhase());
		await(context, "Rows of Splits in the boss on M7", 8, () -> rows("run_splits"));
		server.runCommand("title @a subtitle " + text("§a1/2 Energy Crystals are now active!"));
		await(context, "Crystals", "1/2", () -> status("maxor_crystals"));
		// synthetic: the signs around the name
		server.runCommand("bossbar add dungeonkit:boss " + text("§e﴾ §c§lWither King §e﴿"));
		server.runCommand("bossbar set dungeonkit:boss players @a");
		await(context, "Boss phase with his boss bar", Optional.of(BossPhase.WITHER_KING), () -> state().bossPhase());
		picture("run-wither-king");
		dragons();
	}

	/** Statues standing before the last phase starts: in this flat world their chins would otherwise be air, and the dragons done. */
	private void statues() {
		server.runCommand("forceload add 32 56 80 128");
		for (Dragon d : Dragon.values()) {
			server.runCommand(String.format(Locale.ROOT, "setblock %d %d %d cobblestone_slab", d.getChinX(), d.getChinY(), d.getChinZ()));
		}
	}

	/** The Dragons panel: two dragons alive on the sidebar, then the Apex statue destroyed. */
	private void dragons() {
		String back = server.computeOnServer(s -> {
			ServerPlayer p = s.getPlayerList().getPlayers().getFirst();
			return String.format(Locale.ROOT, "tp @a %.2f %.2f %.2f", p.getX(), p.getY(), p.getZ());
		});
		// The client loads only the chunks near the player: stand beside the Apex statue, on a barrier.
		server.runCommand("setblock 40 24 94 barrier");
		server.runCommand("tp @a 40.5 25 94.5 90 10");
		BlockPos apex = new BlockPos(Dragon.APEX.getChinX(), Dragon.APEX.getChinY(), Dragon.APEX.getChinZ());
		await(context, "The Apex statue in a loaded chunk", true, () -> context.computeOnClient(mc -> mc.level.isLoaded(apex)
				&& mc.level.getBlockState(apex).is(Blocks.COBBLESTONE_SLAB)));
		await(context, "Green row before any line", Theme.UNKNOWN, () -> rowValue("dragon_board", "Green"));
		// synthetic: how a dragon's line looks (NoammAddons reads only the name and a number such as "1.2B")
		side("[M]", "§c§lPower Dragon §e1.2B§c❤");
		side("[H]", "§bIce Dragon §a640M§c❤");
		await(context, "Red row from the sidebar", "1.2B", () -> rowValue("dragon_board", "Red"));
		await(context, "Blue row from the sidebar", "640M", () -> rowValue("dragon_board", "Blue"));
		server.runCommand(String.format(Locale.ROOT, "setblock %d %d %d air", apex.getX(), apex.getY(), apex.getZ()));
		await(context, "Green row once its statue is gone", "Done", () -> rowValue("dragon_board", "Green"));
		await(context, "Dragons header", "1 done", () -> status("dragon_board"));
		picture("run-dragons-s4");
		side("[M]", line(SIDEBAR, "[M]"));
		side("[H]", line(SIDEBAR, "[H]"));
		await(context, "Red row once its line is gone", Theme.UNKNOWN, () -> rowValue("dragon_board", "Red"));
		server.runCommand(back);
		server.runCommand("setblock 40 24 94 air");
		server.runCommand("forceload remove 32 56 80 128");
	}

	/**
	 * The four others of the party and somebody who isn't in it, for the class tags. Only the game's own client knows them.
	 * Dinnerbone stands behind a wall: no tag may be seen there.
	 */
	private void teammates() {
		context.runOnClient(mc -> {
			List<String> names = List.of("Steve", "Notch", "jeb_", "Stranger", "Dinnerbone");
			double[] right = {-2, -0.5, 1, 2.5, 4}, ahead = {6, 5, 7, 6, 9};
			mc.player.setYRot(0);
			mc.player.setXRot(0);
			for (int i = 0; i < names.size(); i++) {
				RemotePlayer p = new RemotePlayer(mc.level, new GameProfile(UUID.nameUUIDFromBytes(names.get(i).getBytes(StandardCharsets.UTF_8)), names.get(i)));
				p.setId(FIRST_TEAMMATE - i);
				// Looking south, west is on the right.
				p.snapTo(mc.player.getX() - right[i], mc.player.getY(), mc.player.getZ() + ahead[i], 180, 0);
				p.setYHeadRot(180);
				mc.level.addEntity(p);
			}
		});
		server.runCommand("execute at @p run fill ~-5 ~ ~8 ~-3 ~4 ~8 minecraft:stone");
	}

	/** The tags with the whole word, and a score under the names; then everybody leaves. */
	private void teammatesWithScores(String name) {
		command(context, "dk set class_tags full_name on");
		server.runCommand("scoreboard objectives add hp dummy " + text("§c❤"));
		server.runCommand("scoreboard objectives setdisplay below_name hp");
		for (String p : List.of("Steve", "Notch", "jeb_")) server.runCommand("scoreboard players set " + p + " hp 20");
		picture(name + "class-names");
		command(context, "dk set class_tags full_name off");
		server.runCommand("scoreboard objectives remove hp");
		context.runOnClient(mc -> {
			for (int i = 0; i < 5; i++) mc.level.removeEntity(FIRST_TEAMMATE - i, Entity.RemovalReason.DISCARDED);
		});
		server.runCommand("execute at @p run fill ~-5 ~ ~8 ~-3 ~4 ~8 minecraft:air");
	}

	private static List<String> dead() {
		return state().party().stream().filter(PartyMember::dead).map(PartyMember::name).toList();
	}

	/** The sidebar shows the hub; the run is over 2 s later, without a change of world. */
	private void leaveByTheSidebar() {
		side("⏣", HUB);
		await(context, "In a dungeon with the hub's sidebar", false, () -> state().inDungeon());
		check(context.computeOnClient(mc -> state().inSkyblock()), "Not in SkyBlock with the hub's sidebar");
		List<String> up = context.computeOnClient(mc -> panels());
		// The table after a run stays for 15 s.
		check(up.isEmpty() || up.equals(List.of("run_splits")), "Panels in the hub: " + up);
	}

	private static DungeonState state() {
		return DungeonKit.tracker().state();
	}

	/** Ids of the panels that are up. */
	private static List<String> panels() {
		return DungeonKit.HUD.all().stream().filter(e -> e.enabled() && e.live() != null).map(HudElement::id).toList();
	}

	/** What a panel's header says on the right, "not up" if it isn't. */
	private static String status(String id) {
		return DungeonKit.HUD.all().stream().filter(e -> e.id().equals(id) && e.live() != null).findFirst()
				.map(e -> String.valueOf(e.live().status())).orElse("not up");
	}

	/**
	 * Waits until End on Splits says where the run is heading. Without bests it says nothing: while clearing it isn't there
	 * at all, in the boss it is a dash.
	 */
	private void heading(boolean bests, String end) {
		String nothing = state().phase() == RunPhase.CLEARING ? "no row" : Theme.UNKNOWN;
		await(context, "End on Splits", bests ? end : nothing, () -> DungeonKit.HUD.all().stream()
				.filter(e -> e.id().equals("run_splits") && e.live() != null).findFirst().map(e -> {
					Panel p = e.live();
					for (int i = 0; i < p.rowCount(); i++) if (p.rowAt(i).label().equals("End")) return p.rowAt(i).shownValue();
					return "no row";
				}).orElse("not up"));
	}

	/** The value of a panel's row by its label: "no row", or "not up" if the panel isn't. */
	private static String rowValue(String id, String label) {
		return DungeonKit.HUD.all().stream().filter(e -> e.id().equals(id) && e.live() != null).findFirst().map(e -> {
			Panel p = e.live();
			for (int i = 0; i < p.rowCount(); i++) if (label.equals(p.rowAt(i).label())) return p.rowAt(i).shownValue();
			return "no row";
		}).orElse("not up");
	}

	/** The line beside a panel's big number, "none" without one, "not up" if the panel isn't. */
	private static String heroLabel(String id) {
		return DungeonKit.HUD.all().stream().filter(e -> e.id().equals(id) && e.live() != null).findFirst().map(e -> {
			Panel.Row hero = e.live().hero();
			return hero == null || hero.label() == null ? "none" : hero.label();
		}).orElse("not up");
	}

	/** A panel's rows as "label value" joined with ", ", "not up" if it isn't. */
	private static String rowTexts(String id) {
		return DungeonKit.HUD.all().stream().filter(e -> e.id().equals(id) && e.live() != null).findFirst().map(e -> {
			Panel p = e.live();
			List<String> rows = new java.util.ArrayList<>();
			for (int i = 0; i < p.rowCount(); i++) rows.add(p.rowAt(i).label() + " " + p.rowAt(i).shownValue());
			return String.join(", ", rows);
		}).orElse("not up");
	}

	/** How many rows a panel has, -1 if it isn't up. */
	private static int rows(String id) {
		return DungeonKit.HUD.all().stream().filter(e -> e.id().equals(id) && e.live() != null).findFirst()
				.map(e -> e.live().rowCount()).orElse(-1);
	}

	/** The square the Tic Tac Toe panel names, "not up" if it isn't. */
	private static String bestSquare() {
		return DungeonKit.HUD.all().stream().filter(e -> e.id().equals("tic_tac_toe") && e.live() != null).findFirst()
				.map(e -> e.live().rowAt(0).shownValue()).orElse("not up");
	}

	/** Waits for the alert, and takes its picture while it is fully there. */
	private void alert(String title, String subtitle, String picture) {
		await(context, "Alert", title, StagedRunGameTest::alertTitle);
		String small = context.computeOnClient(mc -> DungeonKit.ALERTS.subtitle());
		check(Objects.equals(subtitle, small), title + " says \"" + small + "\", not \"" + subtitle + "\"");
		picture(picture);
		boolean still = context.computeOnClient(mc -> title.equals(alertTitle()) && DungeonKit.ALERTS.alpha(Util.getMillis()) == 1f);
		check(still, title + " was gone before its picture was taken");
	}

	private void noAlert() {
		await(context, "Alert", "none", StagedRunGameTest::alertTitle);
	}

	private static String alertTitle() {
		return DungeonKit.ALERTS.visible(Util.getMillis()) ? DungeonKit.ALERTS.title() : "none";
	}

	private void toast(String title, String body) {
		await(context, "Toast \"" + title + "\" with \"" + body + "\"", true, () -> {
			for (Toasts.Toast t : DungeonKit.TOASTS.visible()) if (t.title().equals(title) && body.equals(t.body())) return true;
			return false;
		});
	}

	private static boolean toastUp(String title) {
		return DungeonKit.TOASTS.visible().stream().anyMatch(t -> t.title().equals(title));
	}

	private void picture(String name) {
		context.waitTicks(SETTLE_TICKS);
		context.takeScreenshot(name);
	}

	/** Puts up the sample's sidebar, in the hub. */
	private void sidebar() {
		server.runCommand("scoreboard objectives add sb dummy " + text(SIDEBAR.getFirst()));
		for (int i = 1; i < SIDEBAR.size(); i++) {
			server.runCommand("scoreboard players set l" + i + " sb " + (20 - i));
			String line = SIDEBAR.get(i);
			name(i, line.contains("⏣") ? HUB : line);
		}
		server.runCommand("scoreboard objectives setdisplay sidebar sb");
	}

	private void clock(String time) {
		side("Time Elapsed: ", "§a" + time);
		String[] parts = time.split("m |s");
		int seconds = Integer.parseInt(parts[0]) * 60 + Integer.parseInt(parts[1]);
		await(context, "Run time", seconds, () -> state().elapsedSeconds().orElse(-1));
	}

	/** Changes the sidebar's line with {@code key}; a label ending in a space stays in front. */
	private void side(String key, String text) {
		for (int i = 1; i < SIDEBAR.size(); i++) {
			if (!SIDEBAR.get(i).contains(key)) continue;
			name(i, key.endsWith(" ") ? key + text : text);
			return;
		}
		throw new AssertionError("No sidebar line with " + key);
	}

	private void name(int line, String text) {
		server.runCommand("scoreboard players display name l" + line + " sb " + text(text));
	}

	/** The one line of the sample chat with {@code part}. */
	private void say(String part) {
		tell(line(CHAT, part));
	}

	private void tell(String line) {
		server.runCommand("tellraw @a " + text(line));
	}

	private static String text(String s) {
		return "{text:\"" + s.replace("\\", "\\\\").replace("\"", "\\\"") + "\"}";
	}

	private static String line(List<String> lines, String part) {
		List<String> found = lines.stream().filter(l -> l.contains(part)).toList();
		check(found.size() == 1, found.size() + " sample lines with " + part);
		return found.getFirst();
	}

	private static List<String> sample(String name) {
		try (InputStream in = StagedRunGameTest.class.getResourceAsStream("/samples/" + name)) {
			check(in != null, "No sample " + name);
			return new String(in.readAllBytes(), StandardCharsets.UTF_8).lines().filter(l -> !l.startsWith("#")).toList();
		} catch (IOException e) {
			throw new UncheckedIOException(e);
		}
	}
}
