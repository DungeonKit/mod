package dev.dungeonkit.mc;

import com.mojang.blaze3d.platform.InputConstants;
import dev.dungeonkit.DungeonKit;
import dev.dungeonkit.core.terminal.TerminalKind;
import dev.dungeonkit.core.terminal.board.Board;
import dev.dungeonkit.core.terminal.board.BoardClicks;
import dev.dungeonkit.core.terminal.practice.Practice;
import dev.dungeonkit.core.terminal.practice.PracticeBests;
import dev.dungeonkit.core.text.TimeFormat;
import dev.dungeonkit.feature.terminal.TerminalBoardSession;
import dev.dungeonkit.feature.terminal.TerminalHelperFeature;
import dev.dungeonkit.ui.Look;
import dev.dungeonkit.ui.Theme;
import dev.dungeonkit.ui.draw.UiDraw;
import dev.dungeonkit.ui.terminal.BoardFeedback;
import dev.dungeonkit.ui.terminal.BoardLayout;
import dev.dungeonkit.ui.terminal.BoardPaint;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.OptionalLong;
import java.util.Random;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;

/**
 * {@code /dk practice}: a terminal board on a local container (docs/DESIGN.md "Terminal board", practice). The board, its
 * solver and its click rules are those of a real terminal ({@link TerminalHelperFeature#practice}), but the clicks go to a
 * {@link Practice}, which changes its slots as the server would: no container is open, no menu exists, and nothing is
 * ever sent. A plain {@link Screen}, so the menu the player has open is never touched.
 *
 * <p>The clock runs from the first click on a tile until the terminal is solved; the best per kind is kept in {@link
 * PracticeBestsFile}. R or Space deals again, Tab the next kind, Esc closes.
 */
public final class TerminalPracticeScreen extends Screen {
	/** Room kept under the board for the clock and the keys, and as much above, so the board stays centred. */
	static final int FOOTER = 26;
	/** The footer's plate: its distance under the board, its padding, and the step between its two lines. */
	static final int PLATE_GAP = 2, PLATE_PAD = 3, LINE = 10;

	private final TerminalHelperFeature feature;
	private final Random random = new Random();
	private TerminalKind kind;
	private Practice practice;
	private TerminalBoardSession session;
	private final BoardFeedback feedback = new BoardFeedback();
	private Look look;
	private BoardLayout layout;
	private double size;
	private boolean recorded;
	private boolean newBest;
	/** The best before this deal, shown beside the time. */
	private OptionalLong bestBefore = OptionalLong.empty();

	/** @param kind the kind to practise; empty for a random one */
	public TerminalPracticeScreen(TerminalHelperFeature feature, Optional<TerminalKind> kind) {
		super(Component.literal("Terminal practice"));
		this.feature = feature;
		this.kind = kind.orElseGet(() -> Practice.KINDS.get(random.nextInt(Practice.KINDS.size())));
		deal();
	}

	/** A new terminal of {@link #kind}, its clock not yet running. */
	private void deal() {
		Practice p = Practice.deal(kind, random);
		practice = p;
		// The practice's own container: the click changes it as the server would, and goes nowhere else.
		session = feature.practice(p.title(), (slot, button) -> p.click(slot, button, System.currentTimeMillis()));
		long now = System.currentTimeMillis();
		feedback.reset();
		session.update(p.slots(), false, now).ifPresent(b -> feedback.seen(b, now, animates()));
		bestBefore = PracticeBestsFile.get().bests().best(kind);
		recorded = false;
		newBest = false;
		layout = null;
	}

	/** The practice being played, for the game test. */
	public Practice practice() {
		return practice;
	}

	@Override
	protected void init() {
		layout = null;
	}

	@Override
	public boolean isPauseScreen() {
		return false;
	}

	@Override
	public boolean isInGameUi() {
		return true;
	}

	@Override
	public void tick() {
		long now = System.currentTimeMillis();
		if (session.waiting(now)) refresh(now);
	}

	private boolean animates() {
		return feature.animates(look == null ? Look.current() : look, DungeonKit.UI);
	}

	private void refresh(long now) {
		session.update(practice.slots(), false, now).ifPresent(b -> feedback.seen(b, now, animates()));
		layout = null;
		if (practice.solved() && !recorded) {
			recorded = true;
			PracticeBests bests = PracticeBestsFile.get().bests();
			newBest = bests.record(kind, practice.elapsed(now));
			if (newBest) PracticeBestsFile.get().save();
		}
	}

	private void layOut() {
		Look now = Look.current();
		if (now != look) {
			look = now;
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
			layout = BoardLayout.of(b, look, width, height - 2 * FOOTER, size, headerW)
					.moved(0, FOOTER);
		}
	}

	@Override
	public void extractRenderState(GuiGraphicsExtractor g, int mouseX, int mouseY, float a) {
		layOut();
		Optional<Board> board = session.board();
		if (board.isEmpty() || layout == null) return;
		Board.Tile hover = practice.solved() ? null : layout.tileAt(mouseX, mouseY).orElse(null);
		long now = System.currentTimeMillis();
		UiDraw.terminalBoard(g, font, look, board.get(), layout, hover, feature.view(look, DungeonKit.UI, feedback, now));
		footer(g, layout.frame().bottom() + PLATE_GAP, status(now), keys());
	}

	/**
	 * The clock and the keys, centred under the board on a plate in the theme, so the hotbar and hearts under it at GUI scale
	 * 4 don't show through. It stays inside the {@link #FOOTER} kept free under the board.
	 */
	private void footer(GuiGraphicsExtractor g, int top, List<Span> status, List<Span> keys) {
		int w = Math.max(width(status), width(keys)) + 2 * PLATE_PAD;
		int h = 2 * PLATE_PAD + LINE + 8;
		UiDraw.plate(g, look, (width - w) / 2, top, w, h);
		centred(g, status, top + PLATE_PAD + 1);
		centred(g, keys, top + PLATE_PAD + 1 + LINE);
	}

	/** The clock line: how to start, the running time, or the result; with the best beside it. */
	private List<Span> status(long now) {
		List<Span> out = new ArrayList<>();
		String best = bestBefore.isPresent() ? "best " + TimeFormat.clock(bestBefore.getAsLong()) : "";
		if (practice.solved()) {
			out.add(new Span("Solved in " + TimeFormat.clock(practice.elapsed(now)), Theme.TEXT_PRIMARY));
			if (newBest) out.add(new Span(bestBefore.isPresent() ? " · new best" : " · first best", Theme.GOLD));
			else if (!best.isEmpty()) out.add(new Span(" · " + best, Theme.TEXT_SECONDARY));
			int misses = practice.misses();
			if (misses > 0) out.add(new Span(" · " + misses + " wrong", Theme.WARNING));
		} else if (practice.started()) {
			out.add(new Span(TimeFormat.clock(practice.elapsed(now)), Theme.TEXT_PRIMARY));
			if (!best.isEmpty()) out.add(new Span(" · " + best, Theme.TEXT_SECONDARY));
		} else {
			out.add(new Span("Click a tile to start", Theme.TEXT_SECONDARY));
			if (!best.isEmpty()) out.add(new Span(" · " + best, Theme.TEXT_SECONDARY));
		}
		return out;
	}

	private static List<Span> keys() {
		return List.of(new Span("R", Theme.ACCENT), new Span(" again  ", Theme.TEXT_MUTED), new Span("Tab", Theme.ACCENT),
				new Span(" next kind  ", Theme.TEXT_MUTED), new Span("Esc", Theme.ACCENT), new Span(" close", Theme.TEXT_MUTED));
	}

	private record Span(String text, int token) {}

	private static int width(List<Span> spans) {
		int w = 0;
		for (Span s : spans) w += UiDraw.width(s.text());
		return w;
	}

	private void centred(GuiGraphicsExtractor g, List<Span> spans, int y) {
		int x = (width - width(spans)) / 2;
		for (Span s : spans) {
			UiDraw.text(g, font, s.text(), x, y, look.text(s.token()));
			x += UiDraw.width(s.text());
		}
	}

	@Override
	public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
		if (layout == null || practice.solved()) return true;
		long now = System.currentTimeMillis();
		Optional<Board.Tile> tile = layout.tileAt(event.x(), event.y());
		int button = BoardClicks.button(event.button());
		BoardClicks.Outcome outcome = session.press(tile, button, now);
		if (feedback.clicked(tile, button, outcome, now)) {
			if (feature.clickSound()) BoardClickSound.play();
			refresh(now);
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

	/** R or Space deals again, Tab the next kind (Shift+Tab the one before), Esc and the inventory key close. */
	@Override
	public boolean keyPressed(KeyEvent event) {
		int key = event.key();
		if (key == InputConstants.KEY_R || key == InputConstants.KEY_SPACE) {
			deal();
			return true;
		}
		if (key == InputConstants.KEY_TAB) {
			int i = Practice.KINDS.indexOf(kind);
			kind = Practice.KINDS.get(Math.floorMod(i + (event.hasShiftDown() ? -1 : 1), Practice.KINDS.size()));
			deal();
			return true;
		}
		if ((event.isEscape() && shouldCloseOnEsc()) || minecraft.options.keyInventory.matches(event)) {
			onClose();
			return true;
		}
		return false;
	}
}
