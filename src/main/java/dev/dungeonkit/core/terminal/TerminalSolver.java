package dev.dungeonkit.core.terminal;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;

/**
 * Which slots of an open terminal the player still has to click. Pure: slots in, marks out. Never clicks anything;
 * the {@code mc} layer only draws the marks.
 *
 * <p>Item rules as in NoammAddons (features/impl/floor7/terminals/impl): in "Click in order!" the open panes are red with the number as stack
 * count and turn lime once clicked; "Correct all the panes!" shows red (wrong) and lime (right) panes; in the
 * starts-with and colour terminals a clicked item gets the enchantment glint, and black stained glass panes are
 * the GUI filler, never an answer.
 */
public final class TerminalSolver {
	private TerminalSolver() {}

	/** Most "Click in order!" panes ever marked ahead. */
	public static final int MAX_AHEAD = 3;

	static final String FILLER = "black_stained_glass_pane";
	static final String RED_PANE = "red_stained_glass_pane";

	/**
	 * A slot to mark. {@code rank} 0 is the one to click now; for "Click in order!" 1 and 2 are the next ones (drawn
	 * fainter). Every mark of the other kinds is rank 0.
	 */
	public record Mark(int index, int rank) {}

	private static final Comparator<TerminalSlot> BY_COUNT = Comparator.comparingInt(TerminalSlot::count)
			.thenComparingInt(TerminalSlot::index);

	/**
	 * Marks for {@code slots} (container slots only, not the player's inventory) under {@code title}, in slot order
	 * except for "Click in order!", which lists rank 0 first. "Click the button on time!" marks its live button only while
	 * the server's slots show the moving pane in the target column. Empty for "Change all to same color!", which needs to
	 * remember its target: see {@link SameColourTarget}.
	 *
	 * @param ahead how many "Click in order!" panes to mark, 1–{@link #MAX_AHEAD} (clamped)
	 */
	public static List<Mark> solve(TerminalTitle title, List<TerminalSlot> slots, int ahead) {
		List<Mark> out = new ArrayList<>();
		switch (title.kind()) {
			case IN_ORDER -> inOrder(slots, Math.max(1, Math.min(MAX_AHEAD, ahead)), out);
			case STARTS_WITH -> {
				String letter = title.letter().toLowerCase(Locale.ROOT);
				for (TerminalSlot s : slots) {
					if (answer(s) && s.name().strip().toLowerCase(Locale.ROOT).startsWith(letter)) {
						out.add(new Mark(s.index(), 0));
					}
				}
			}
			case SELECT_COLOUR -> {
				if (title.colour().isEmpty()) break;
				TerminalColour want = title.colour().get();
				for (TerminalSlot s : slots) {
					if (answer(s) && TerminalColour.ofItem(s.itemId(), s.name()).filter(want::equals).isPresent()) {
						out.add(new Mark(s.index(), 0));
					}
				}
			}
			case PANES -> {
				for (TerminalSlot s : slots) {
					if (s.path().equals(RED_PANE)) out.add(new Mark(s.index(), 0));
				}
			}
			case ON_TIME -> {
				OnTimeLane lane = OnTimeLane.of(slots);
				if (lane.now()) out.add(new Mark(lane.button(), 0));
			}
			default -> {}
		}
		return out;
	}

	/** An item that could be an answer and hasn't been clicked: not empty, not filler, no glint. */
	private static boolean answer(TerminalSlot s) {
		return !s.empty() && !s.path().equals(FILLER) && !s.glint();
	}

	private static void inOrder(List<TerminalSlot> slots, int ahead, List<Mark> out) {
		List<TerminalSlot> open = new ArrayList<>();
		for (TerminalSlot s : slots) {
			if (s.path().equals(RED_PANE) && s.count() > 0) open.add(s);
		}
		open.sort(BY_COUNT);
		for (int i = 0; i < open.size() && i < ahead; i++) out.add(new Mark(open.get(i).index(), i));
	}
}
