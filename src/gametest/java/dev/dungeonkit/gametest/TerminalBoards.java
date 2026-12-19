package dev.dungeonkit.gametest;

import static dev.dungeonkit.gametest.GameSteps.SETTLE_TICKS;
import static dev.dungeonkit.gametest.GameSteps.check;
import static dev.dungeonkit.gametest.GameSteps.command;
import static dev.dungeonkit.gametest.GameSteps.guiScale;

import com.mojang.blaze3d.platform.InputConstants;
import dev.dungeonkit.core.hud.Rect;
import dev.dungeonkit.core.terminal.board.Board;
import dev.dungeonkit.core.terminal.TerminalKind;
import dev.dungeonkit.core.terminal.practice.Practice;
import dev.dungeonkit.mc.PracticeBestsFile;
import dev.dungeonkit.mc.TerminalBoardScreen;
import dev.dungeonkit.mc.TerminalPracticeScreen;
import dev.dungeonkit.ui.terminal.BoardFeedback;
import dev.dungeonkit.ui.terminal.BoardLayout;
import java.lang.reflect.Field;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestServerContext;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.SimpleMenuProvider;
import net.minecraft.world.inventory.ChestMenu;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.item.ItemStack;

/**
 * Terminals opened by the server as real chests with a terminal's title (synthetic contents in Hypixel's
 * layouts): the board must come up in place of the chest, be pictured, send one click per click, and close the
 * container on Esc. Pictures {@code terminal-<kind>-<theme>-scale<n>}.
 */
final class TerminalBoards {
	private static final int[] IN_ORDER = {10, 11, 12, 13, 14, 15, 16, 19, 20, 21, 22, 23, 24, 25};
	private static final String[] SAME = {"red", "orange", "yellow", "green", "blue", "red", "red", "green", "red"};
	private static final String[] SELECT = {"light_blue_wool", "blue_wool", "red_dye", "light_blue_stained_glass",
			"lime_concrete", "light_blue_dye", "white_wool"};

	private TerminalBoards() {}

	static void pictures(ClientGameTestContext context, TestServerContext server, String name) {
		open(context, server, "Click in order!", 4, inOrder(3));
		context.takeScreenshot("terminal-order-" + name);
		close(context);
		open(context, server, "Change all to same color!", 5, same());
		context.takeScreenshot("terminal-same-" + name);
		close(context);
		open(context, server, "Select all the LIGHT BLUE items!", 6, select());
		context.takeScreenshot("terminal-select-" + name);
		close(context);
		open(context, server, "Click the button on time!", 6, onTime(2, 4, 3));
		context.takeScreenshot("terminal-ontime-" + name);
		close(context);
		open(context, server, "Click the button on time!", 6, onTime(2, 3, 3));
		context.takeScreenshot("terminal-ontime-now-" + name);
		close(context);
	}

	/** One click on the tile to click now takes exactly that pane on the server; Esc closes the container; off is the chest. */
	static void clicksAndCloses(ClientGameTestContext context, TestServerContext server) {
		SimpleContainer chest = open(context, server, "Click in order!", 4, inOrder(3));
		double[] at = context.computeOnClient(mc -> {
			BoardLayout layout = field(mc.gui.screen(), "layout", BoardLayout.class);
			Rect r = layout.placed().stream().filter(p -> p.tile().status() == Board.Status.NEXT).findFirst().orElseThrow()
					.rect();
			double scale = mc.getWindow().getGuiScale();
			return new double[] {(r.x() + r.w() / 2.0) * scale, (r.y() + r.h() / 2.0) * scale};
		});
		context.getInput().setCursorPos(at[0], at[1]);
		context.waitTick();
		context.getInput().pressMouse(InputConstants.MOUSE_BUTTON_LEFT);
		context.waitTicks(SETTLE_TICKS);
		int left = server.computeOnServer(s -> {
			int n = 0;
			for (int i = 0; i < chest.getContainerSize(); i++) if (chest.getItem(i).isEmpty()) n++;
			return n;
		});
		check(left == 1, "One click on the board emptied " + left + " slots, not 1");
		boolean fourGone = server.computeOnServer(s -> chest.getItem(IN_ORDER[4 * 5 % 14]).isEmpty());
		check(fourGone, "The click didn't take pane 4");
		context.takeScreenshot("terminal-order-clicked");
		close(context);
		boolean closed = server.computeOnServer(s -> player(s).containerMenu == player(s).inventoryMenu);
		check(closed, "Esc on the board left the container open on the server");

		command(context, "dk set terminal_helper custom_gui off");
		open(context, server, "Click in order!", 4, inOrder(3), false);
		boolean plain = context.computeOnClient(mc -> mc.gui.screen() != null
				&& mc.gui.screen().getClass() == net.minecraft.client.gui.screens.inventory.ContainerScreen.class);
		check(plain, "With the board off a terminal isn't the chest");
		context.takeScreenshot("terminal-order-off");
		close(context);
		command(context, "dk set terminal_helper custom_gui on");
	}

	/** {@code /dk practice <kind>} for every kind that can be practised: {@code practice-<kind>-<theme>-scale<n>}. */
	static void practicePictures(ClientGameTestContext context, String name) {
		for (TerminalKind kind : Practice.KINDS) {
			practice(context, Practice.word(kind));
			context.takeScreenshot("practice-" + Practice.word(kind) + "-" + name);
			close(context);
		}
	}

	/**
	 * A practice terminal is played to the end with real mouse clicks: three clicks start the clock and turn three tiles
	 * ({@code practice-clicked}), the rest solve it and keep a best ({@code practice-solved}); R deals again, Tab goes to the
	 * next kind, Esc closes. No container is opened on the server at any point.
	 */
	static void practicePlays(ClientGameTestContext context, TestServerContext server) {
		practice(context, "order");
		for (int i = 0; i < 3; i++) clickNext(context);
		Practice p = context.computeOnClient(mc -> ((TerminalPracticeScreen) mc.gui.screen()).practice());
		check(p.clicks() == 3 && p.started() && !p.solved() && p.misses() == 0,
				"Three clicks on practice: " + p.clicks() + " clicks, " + p.misses() + " wrong, solved " + p.solved());
		context.getInput().setCursorPos(0, 0);
		context.waitTicks(SETTLE_TICKS);
		context.takeScreenshot("practice-clicked");
		for (int i = 0; i < 20 && !p.solved(); i++) clickNext(context);
		check(p.solved() && p.clicks() == 10 && p.misses() == 0, "Practice wasn't solved in 10 clicks: " + p.clicks());
		boolean kept = context.computeOnClient(mc -> PracticeBestsFile.get().bests().best(TerminalKind.IN_ORDER).isPresent());
		check(kept, "A solved practice kept no best");
		context.getInput().setCursorPos(0, 0);
		context.waitTicks(SETTLE_TICKS);
		context.takeScreenshot("practice-solved");
		context.getInput().pressKey(InputConstants.KEY_R);
		context.waitTicks(2);
		Practice again = context.computeOnClient(mc -> ((TerminalPracticeScreen) mc.gui.screen()).practice());
		check(again != p && !again.started(), "R didn't deal a new practice terminal");
		context.getInput().pressKey(InputConstants.KEY_TAB);
		context.waitTicks(2);
		TerminalKind next = context.computeOnClient(mc -> ((TerminalPracticeScreen) mc.gui.screen()).practice().kind());
		check(next == TerminalKind.PANES, "Tab went to " + next + ", not the panes");
		boolean noMenu = server.computeOnServer(s -> player(s).containerMenu == player(s).inventoryMenu);
		check(noMenu, "Practice opened a container on the server");
		close(context);
	}

	/**
	 * The board's options on a practice "Click in order" (Cryptlight, GUI scale 2): the board at its biggest and smallest
	 * size ({@code practice-size-max}, {@code practice-size-min}), and a wrong click on a later number flashing the tile's
	 * edge ({@code practice-wrong-flash}, taken inside the flash). Puts the size back.
	 */
	static void practiceOptions(ClientGameTestContext context) {
		command(context, "dk set theme cryptlight");
		guiScale(context, 2);
		int[] tiles = new int[2];
		String[] sizes = {"250", "75"};
		String[] names = {"max", "min"};
		for (int i = 0; i < 2; i++) {
			command(context, "dk set terminal_helper size " + sizes[i]);
			practice(context, "order");
			tiles[i] = context.computeOnClient(mc -> field(mc.gui.screen(), "layout", BoardLayout.class).tile());
			context.takeScreenshot("practice-size-" + names[i]);
			close(context);
		}
		check(tiles[0] > tiles[1], "Board size changed nothing: " + tiles[0] + " vs " + tiles[1]);
		command(context, "dk set terminal_helper size 150");
		practice(context, "order");
		click(context, Board.Status.TODO);
		boolean flashing = context.computeOnClient(mc -> {
			Object screen = mc.gui.screen();
			BoardFeedback f = field(screen, "feedback", BoardFeedback.class);
			BoardLayout layout = field(screen, "layout", BoardLayout.class);
			long now = System.currentTimeMillis();
			return layout.placed().stream().anyMatch(p -> f.flashing(p.tile().slot(), now));
		});
		context.takeScreenshot("practice-wrong-flash");
		check(flashing, "A wrong click on practice flashed no tile");
		Practice p = context.computeOnClient(mc -> ((TerminalPracticeScreen) mc.gui.screen()).practice());
		check(p.misses() == 1 && p.clicks() == 1, "A wrong click: " + p.misses() + " wrong of " + p.clicks());
		close(context);
	}

	private static void practice(ClientGameTestContext context, String word) {
		command(context, "dk practice " + word);
		context.waitForScreen(TerminalPracticeScreen.class);
		context.getInput().setCursorPos(0, 0);
		context.waitTicks(SETTLE_TICKS);
	}

	/** Moves the mouse to the board's tile to click now and clicks it once. */
	private static void clickNext(ClientGameTestContext context) {
		click(context, Board.Status.NEXT);
	}

	/** Moves the mouse to the first tile of {@code status} and clicks it once. */
	private static void click(ClientGameTestContext context, Board.Status status) {
		double[] at = context.computeOnClient(mc -> {
			BoardLayout layout = field(mc.gui.screen(), "layout", BoardLayout.class);
			Rect r = layout.placed().stream().filter(p -> p.tile().status() == status).findFirst().orElseThrow()
					.rect();
			double scale = mc.getWindow().getGuiScale();
			return new double[] {(r.x() + r.w() / 2.0) * scale, (r.y() + r.h() / 2.0) * scale};
		});
		context.getInput().setCursorPos(at[0], at[1]);
		context.waitTick();
		context.getInput().pressMouse(InputConstants.MOUSE_BUTTON_LEFT);
		context.waitTicks(2);
	}

	private static SimpleContainer open(ClientGameTestContext context, TestServerContext server, String title, int rows,
			String[] items) {
		return open(context, server, title, rows, items, true);
	}

	/** {@code items}: "path" or "path*count" per slot, null for black filler. */
	private static SimpleContainer open(ClientGameTestContext context, TestServerContext server, String title, int rows,
			String[] items, boolean board) {
		SimpleContainer chest = new SimpleContainer(rows * 9);
		server.runOnServer(s -> {
			for (int i = 0; i < items.length && i < rows * 9; i++) {
				String it = items[i] == null ? "black_stained_glass_pane" : items[i];
				int star = it.indexOf('*');
				int count = star < 0 ? 1 : Integer.parseInt(it.substring(star + 1));
				String path = star < 0 ? it : it.substring(0, star);
				chest.setItem(i, new ItemStack(BuiltInRegistries.ITEM.getValue(Identifier.withDefaultNamespace(path)), count));
			}
			MenuType<ChestMenu> type = switch (rows) {
				case 4 -> MenuType.GENERIC_9x4;
				case 5 -> MenuType.GENERIC_9x5;
				default -> MenuType.GENERIC_9x6;
			};
			player(s).openMenu(new SimpleMenuProvider((id, inv, p) -> new ChestMenu(type, id, inv, chest, rows),
					Component.literal(title)));
		});
		if (board) {
			context.waitForScreen(TerminalBoardScreen.class);
		} else {
			context.waitFor(mc -> mc.gui.screen() != null && mc.player.containerMenu instanceof ChestMenu);
		}
		context.getInput().setCursorPos(0, 0);
		context.waitTicks(SETTLE_TICKS);
		return chest;
	}

	private static void close(ClientGameTestContext context) {
		context.getInput().pressKey(InputConstants.KEY_ESCAPE);
		context.waitForScreen(null);
		context.waitTicks(2);
	}

	private static ServerPlayer player(net.minecraft.server.MinecraftServer s) {
		return s.getPlayerList().getPlayers().getFirst();
	}

	/** Pane n in grid place (n * 5) % 14, the first {@code done} lime. */
	private static String[] inOrder(int done) {
		String[] out = new String[36];
		for (int n = 1; n <= 14; n++) {
			out[IN_ORDER[n * 5 % 14]] = (n <= done ? "lime" : "red") + "_stained_glass_pane*" + n;
		}
		return out;
	}

	private static String[] same() {
		String[] out = new String[45];
		int k = 0;
		for (int r = 1; r <= 3; r++) {
			for (int c = 3; c <= 5; c++) out[r * 9 + c] = SAME[k++] + "_stained_glass_pane";
		}
		return out;
	}

	/**
	 * "Click the button on time!": three tracks in rows 1-3 over columns 1-5, track {@code live} live (white panes elsewhere),
	 * its lime pane in column {@code runner}, magenta panes over and under the tracks in column {@code target}, terracotta
	 * buttons in column 7. # source: NoammAddons MelodyTerminal.kt (CC0).
	 */
	private static String[] onTime(int live, int runner, int target) {
		String[] out = new String[54];
		out[target] = "magenta_stained_glass_pane";
		out[36 + target] = "magenta_stained_glass_pane";
		for (int r = 1; r <= 3; r++) {
			for (int c = 1; c <= 5; c++) {
				out[r * 9 + c] = (r != live ? "white" : c == runner ? "lime" : "red") + "_stained_glass_pane";
			}
			out[r * 9 + 7] = r == live ? "lime_terracotta" : "red_terracotta";
		}
		return out;
	}

	private static String[] select() {
		String[] out = new String[54];
		int k = 0;
		for (int r = 1; r <= 4; r++) {
			for (int c = 1; c <= 7; c++) out[r * 9 + c] = SELECT[k++ % SELECT.length];
		}
		return out;
	}

	private static <T> T field(Object owner, String name, Class<T> type) {
		try {
			Field f = owner.getClass().getDeclaredField(name);
			f.setAccessible(true);
			return type.cast(f.get(owner));
		} catch (ReflectiveOperationException e) {
			throw new AssertionError(e);
		}
	}
}
