package dev.dungeonkit.mc;

import dev.dungeonkit.core.terminal.TerminalSlot;
import dev.dungeonkit.core.terminal.board.Board;
import dev.dungeonkit.core.terminal.board.BoardClicks;
import dev.dungeonkit.DungeonKit;
import dev.dungeonkit.feature.terminal.TerminalBoardSession;
import dev.dungeonkit.feature.terminal.TerminalHelperFeature;
import dev.dungeonkit.ui.Look;
import dev.dungeonkit.ui.draw.UiDraw;
import dev.dungeonkit.ui.terminal.BoardFeedback;
import dev.dungeonkit.ui.terminal.BoardLayout;
import dev.dungeonkit.ui.terminal.BoardPaint;
import java.lang.ref.WeakReference;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.inventory.ContainerScreen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.ChestMenu;
import net.minecraft.world.inventory.ContainerInput;

/**
 * A recognised terminal as our own board (docs/DESIGN.md "Terminal board") instead of the chest. It is still the chest's
 * screen to the game: the same {@link ChestMenu} stays the player's open container and keeps getting the server's slots,
 * closing it (Esc, the inventory key, death) closes the container as the chest does, and every other mod sees a {@link
 * ContainerScreen}.
 *
 * <p>The one input it acts on is a mouse click, and that only through {@link TerminalBoardSession#press}: at most one
 * normal click on that tile's slot, the very click the chest screen sends ({@link #slotClicked} with pickup). Drags,
 * releases, the wheel and the chest's keys (hotbar swap, drop, pick) do nothing here.
 *
 * <p>Until the items arrive it shows only the dimmed world; a container whose slots the board doesn't know, or that stays
 * empty for {@link #WAIT_TICKS}, goes back to the vanilla chest (with the slot marks), and stays there.
 */
public final class TerminalBoardScreen extends ContainerScreen {
	/** How long an empty container may take to fill before the chest is shown instead: a second. */
	static final int WAIT_TICKS = 20;

	private static TerminalHelperFeature feature;
	/** The last menu that went back to the chest: it is not turned into a board again. Weak, like the feature's. */
	private static WeakReference<ChestMenu> chestKept = new WeakReference<>(null);

	private final TerminalBoardSession session;
	private final TerminalOverlay.MenuSlots slots;
	private final Object[] seen;
	private final int[] seenCount;
	private boolean seenCarrying;
	private int ticks;
	private final BoardFeedback feedback = new BoardFeedback();
	private Look look;
	private BoardLayout layout;
	private double size;

	private TerminalBoardScreen(ChestMenu menu, Inventory inventory, Component title, TerminalHelperFeature feature) {
		super(menu, inventory, title);
		this.slots = new TerminalOverlay.MenuSlots(menu);
		// The only click this screen sends: what the chest screen sends for a left or right click on the slot.
		this.session = feature.boardFor(title.getString(),
				(slot, button) -> slotClicked(menu.slots.get(slot), slot, button, ContainerInput.PICKUP)).orElseThrow();
		this.seen = new Object[slots.size()];
		this.seenCount = new int[seen.length];
	}

	/** Called once at start. */
	public static void install(TerminalHelperFeature terminals) {
		feature = terminals;
	}

	/**
	 * The screen the game is about to show, or our board in its place: only a plain chest screen whose title is a terminal
	 * the board knows, with the board on. From the {@code Gui.setScreen} mixin.
	 */
	public static Screen replace(Screen screen) {
		if (feature == null || screen == null || screen.getClass() != ContainerScreen.class) return screen;
		ContainerScreen chest = (ContainerScreen) screen;
		ChestMenu menu = chest.getMenu();
		Minecraft mc = Minecraft.getInstance();
		if (chestKept.get() == menu || mc.player == null || !feature.board()
				|| feature.boardFor(screen.getTitle().getString(), (s, b) -> {}).isEmpty()) {
			return screen;
		}
		return new TerminalBoardScreen(menu, mc.player.getInventory(), screen.getTitle(), feature);
	}

	@Override
	protected void init() {
		super.init();
		layout = null;
		refresh(true);
	}

	@Override
	protected void containerTick() {
		ticks++;
		long now = System.currentTimeMillis();
		refresh(changed() || session.waiting(now));
		Optional<Board> board = session.board();
		if (board.isEmpty() && (anyItem() || ticks >= WAIT_TICKS)) toChest();
	}

	/** Builds the board again if {@code changed}, and its layout if the board, the look or the window changed. */
	private void refresh(boolean changed) {
		Look now = Look.current();
		if (now != look) {
			look = now;
			layout = null;
		}
		if (changed) {
			long ms = System.currentTimeMillis();
			session.update(read(), slots.carrying(), ms).ifPresent(b -> feedback.seen(b, ms, feature.animates(look, DungeonKit.UI)));
			layout = null;
		}
		if (feature.size() != size) {
			size = feature.size();
			layout = null;
		}
		Optional<Board> board = session.board();
		if (layout == null && board.isPresent()) {
			Board b = board.get();
			int headerW = BoardPaint.headerWidth(UiDraw.width(b.heading()), UiDraw.width(b.progress()));
			layout = BoardLayout.of(b, look, width, height, size, headerW);
		}
	}

	@Override
	public void extractBackground(GuiGraphicsExtractor g, int mouseX, int mouseY, float a) {
		extractTransparentBackground(g);
	}

	@Override
	public void extractRenderState(GuiGraphicsExtractor g, int mouseX, int mouseY, float a) {
		refresh(false);
		Optional<Board> board = session.board();
		if (board.isEmpty() || layout == null) return;
		UiDraw.terminalBoard(g, font, look, board.get(), layout, layout.tileAt(mouseX, mouseY).orElse(null),
				feature.view(look, DungeonKit.UI, feedback, System.currentTimeMillis()));
	}

	@Override
	public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
		if (layout == null) return true;
		long now = System.currentTimeMillis();
		Optional<Board.Tile> tile = layout.tileAt(event.x(), event.y());
		int button = BoardClicks.button(event.button());
		BoardClicks.Outcome outcome = session.press(tile, button, now);
		if (feedback.clicked(tile, button, outcome, now)) {
			if (feature.clickSound()) BoardClickSound.play();
			refresh(true);
		}
		return true;
	}

	@Override
	public boolean mouseReleased(MouseButtonEvent event) {
		return true;
	}

	@Override
	public boolean mouseDragged(MouseButtonEvent event, double dx, double dy) {
		return true;
	}

	@Override
	public boolean mouseScrolled(double x, double y, double scrollX, double scrollY) {
		return true;
	}

	/** Esc and the inventory key close the terminal as the chest does ({@link #onClose}); no other key does anything. */
	@Override
	public boolean keyPressed(KeyEvent event) {
		if ((event.isEscape() && shouldCloseOnEsc()) || minecraft.options.keyInventory.matches(event)) {
			onClose();
			return true;
		}
		return false;
	}

	/** The chest screen for this same container, which stays open on the server. */
	private void toChest() {
		chestKept = new WeakReference<>(menu);
		minecraft.gui.setScreen(new ContainerScreen(menu, minecraft.player.getInventory(), title));
	}

	private boolean changed() {
		boolean carrying = slots.carrying();
		boolean changed = carrying != seenCarrying;
		seenCarrying = carrying;
		for (int i = 0; i < seen.length; i++) {
			Object stack = slots.stack(i);
			int count = slots.count(i);
			if (stack != seen[i] || count != seenCount[i]) {
				seen[i] = stack;
				seenCount[i] = count;
				changed = true;
			}
		}
		return changed;
	}

	private boolean anyItem() {
		for (int i = 0; i < seen.length; i++) {
			if (!slots.stack(i).isEmpty()) return true;
		}
		return false;
	}

	private List<TerminalSlot> read() {
		List<TerminalSlot> out = new ArrayList<>(seen.length);
		for (int i = 0; i < seen.length; i++) {
			TerminalSlot s = slots.read(i);
			if (s != null) out.add(s);
		}
		return out;
	}
}
