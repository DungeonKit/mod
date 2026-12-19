package dev.dungeonkit.mc;

import static org.junit.jupiter.api.Assertions.*;

import dev.dungeonkit.core.Samples;
import dev.dungeonkit.core.config.Config;
import dev.dungeonkit.core.dungeon.DungeonState;
import dev.dungeonkit.core.event.EventBus;
import dev.dungeonkit.core.hud.SidebarSize;
import dev.dungeonkit.core.parse.ScoreboardParser;
import dev.dungeonkit.ui.HudEditorTest;
import dev.dungeonkit.ui.hud.HudLayout;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.network.chat.numbers.BlankFormat;
import net.minecraft.network.chat.numbers.NumberFormat;
import net.minecraft.network.chat.numbers.NumberFormatType;
import net.minecraft.world.scores.DisplaySlot;
import net.minecraft.world.scores.Objective;
import net.minecraft.world.scores.PlayerScoreEntry;
import net.minecraft.world.scores.PlayerTeam;
import net.minecraft.world.scores.ScoreHolder;
import net.minecraft.world.scores.Scoreboard;
import net.minecraft.world.scores.TeamColor;
import net.minecraft.world.scores.criteria.ObjectiveCriteria;
import org.junit.jupiter.api.Test;

/** Reads the sidebar from the game's own scoreboard, filled the way a server fills it. */
class SidebarReadTest {
	private final Scoreboard board = new Scoreboard();
	private final List<PlayerScoreEntry> scratch = new ArrayList<>();
	private final List<String> lines = new ArrayList<>(List.of("stale"));

	private Objective objective(String name) {
		return board.addObjective(name, ObjectiveCriteria.DUMMY, Component.literal(name),
				ObjectiveCriteria.RenderType.INTEGER, false, null);
	}

	private void line(Objective o, String owner, int score, String prefix, String suffix) {
		board.getOrCreatePlayerScore(ScoreHolder.forNameOnly(owner), o).set(score);
		PlayerTeam team = board.addPlayerTeam("team_" + owner);
		team.setPlayerPrefix(Component.literal(prefix));
		team.setPlayerSuffix(Component.literal(suffix));
		board.addPlayerToTeam(owner, team);
	}

	private List<String> read(Objective o) {
		MinecraftBridge.sidebarLines(board, o, scratch, lines);
		return lines;
	}

	/** One team per line, its text split over prefix and suffix, with an invisible owner. */
	@Test
	void aDungeonSidebarComesOutInOrderAndParses() {
		List<String> wanted = Samples.lines("scoreboard_f7_clearing.txt");
		Objective o = objective("SBScoreboard");
		for (int i = wanted.size() - 1; i >= 0; i--) {
			String text = wanted.get(i);
			int half = text.length() / 2;
			if (half > 0 && text.charAt(half - 1) == '§') half++; // a code stays in one piece
			line(o, "§" + (char) ('a' + i), wanted.size() - i, text.substring(0, half), text.substring(half));
		}
		List<String> plain = read(o).stream().map(s -> s.replaceAll("§.", "")).toList();
		assertEquals(wanted.stream().map(s -> s.replaceAll("§.", "")).toList(), plain);
		assertTrue(ScoreboardParser.parse("SKYBLOCK", lines).inDungeon());
		assertTrue(scratch.isEmpty(), "keeps no entries of a world that may be gone");
	}

	@Test
	void hiddenLinesAndThoseOfOtherObjectivesAreLeftOut() {
		Objective o = objective("side");
		line(o, "a", 1, "shown", "");
		line(o, "#b", 2, "hidden", "");
		line(objective("other"), "c", 3, "elsewhere", "");
		assertEquals(List.of("showna"), read(o));
	}

	@Test
	void theSlotOfTheTeamsColourWinsOverTheSidebar() {
		Objective plain = objective("plain"), red = objective("red");
		assertEquals(Optional.empty(), MinecraftBridge.sidebarObjective(board, "Steve"));
		board.setDisplayObjective(DisplaySlot.SIDEBAR, plain);
		assertEquals(Optional.of(plain), MinecraftBridge.sidebarObjective(board, "Steve"));
		PlayerTeam team = board.addPlayerTeam("reds");
		board.addPlayerToTeam("Steve", team);
		assertEquals(Optional.of(plain), MinecraftBridge.sidebarObjective(board, "Steve"), "a team without a colour");
		team.setColor(Optional.of(TeamColor.RED));
		assertEquals(Optional.of(plain), MinecraftBridge.sidebarObjective(board, "Steve"), "nothing in the red slot");
		board.setDisplayObjective(TeamColor.RED.displaySlot(), red);
		assertEquals(Optional.of(red), MinecraftBridge.sidebarObjective(board, "Steve"));
		assertEquals(Optional.of(plain), MinecraftBridge.sidebarObjective(board, "Alex"));
	}

	/** Plain digits. The game's own default only adds a colour, and needs its registries. */
	private static final NumberFormat DIGITS = new NumberFormat() {
		@Override
		public MutableComponent format(int value) {
			return Component.literal(Integer.toString(value));
		}

		@Override
		public NumberFormatType<? extends NumberFormat> type() {
			throw new UnsupportedOperationException();
		}
	};

	private SidebarSize measure(Objective o) {
		return GameSidebar.measure(board, o, DIGITS, scratch, c -> HudEditorTest.vanillaWidth(c.getString()));
	}

	/** Fabric throws for an element it doesn't know, which would stop the game while it starts. */
	@Test
	void fabricKnowsTheSidebar() {
		new GameSidebar(new Config(), () -> DungeonState.OUTSIDE, new HudLayout()).register(new EventBus((e, x) -> { }));
	}

	/** Title or widest line, ": " and the score included unless the server blanks it; only what is drawn counts. */
	@Test
	void itsSizeIsThatOfWhatTheGameDraws() {
		Objective o = objective("A title"); // 4 wide letters, i, l and a space
		int title = HudEditorTest.vanillaWidth("A title");
		assertEquals(new SidebarSize(title, 0), measure(o));
		line(o, "a", 12, "ab", "c");
		assertEquals(new SidebarSize(Math.max(title, 4 * 6 + 6 + 2 * 6), 1), measure(o), "abac: 12");
		line(o, "#b", 13, "hidden, however long it is", "");
		assertEquals(1, measure(o).lines());
		o.setNumberFormat(BlankFormat.INSTANCE);
		assertEquals(new SidebarSize(title, 1), measure(o));
		for (int i = 0; i < 20; i++) line(o, "x" + i, i, "", "");
		assertEquals(15, measure(o).lines());
		assertTrue(scratch.isEmpty());
	}
}
