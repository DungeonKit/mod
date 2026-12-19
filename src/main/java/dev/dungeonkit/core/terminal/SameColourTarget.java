package dev.dungeonkit.core.terminal;

import dev.dungeonkit.core.terminal.SameColour.Clicks;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * The colour picked for the "Change all to same color!" terminal in play. It never changes once the board is known,
 * even if wrong clicks make another colour cheaper: a target that flips halfway costs more than it saves.
 *
 * <p>Two things need care. A container can open before its items arrive, so the colour is picked again while new panes
 * keep turning up. And a server may answer each click by opening the GUI again, so a newly opened board that matches
 * the last one in all but one pane is the same terminal, and keeps its target.
 */
public final class SameColourTarget {
	/** Panes that may differ in a reopened board: the one just clicked. */
	private static final int CLICKED = 1;

	/** Every puzzle pane of this terminal by slot, with its last known colour. */
	private final Map<Integer, TerminalColour> board = new HashMap<>();
	private TerminalColour target;
	/** Whether a container opened and it isn't settled yet whether it is the last terminal or another one. */
	private boolean opened;

	/** A terminal container opened (not merely resized). */
	public void opened() {
		opened = true;
	}

	/**
	 * The clicks still needed on the board as it is now; call when the slots changed.
	 *
	 * @param carrying whether an item hangs on the cursor. A click that lands before the server has put the last pane
	 *     back can drop that pane on the filler, so until the cursor is empty a pane in a new slot isn't part of the puzzle.
	 */
	public List<Clicks> update(List<TerminalSlot> slots, boolean carrying) {
		Map<Integer, TerminalColour> now = new HashMap<>();
		for (TerminalSlot s : slots) SameColour.colour(s).ifPresent(c -> now.put(s.index(), c));
		if (now.isEmpty()) return List.of();

		if (carrying && !opened) {
			return SameColour.toward(target, slots.stream().filter(s -> board.containsKey(s.index())).toList());
		}
		if (opened) {
			if (!sameTerminal(now)) {
				board.clear();
				target = null;
				opened = false;
			} else if (now.size() == board.size()) {
				opened = false;
			}
		}
		boolean grew = !board.keySet().containsAll(now.keySet());
		// Until a reopened board is whole, it is still compared with the one before.
		if (!opened) board.putAll(now);
		if (grew) target = SameColour.cheapest(slots, target).orElseThrow();
		return SameColour.toward(target, slots);
	}

	/** The colour being aimed for; empty before any pane was seen. */
	Optional<TerminalColour> target() {
		return Optional.ofNullable(target);
	}

	private boolean sameTerminal(Map<Integer, TerminalColour> now) {
		int changed = 0;
		for (Map.Entry<Integer, TerminalColour> e : now.entrySet()) {
			TerminalColour before = board.get(e.getKey());
			if (before == null) return false;
			if (before != e.getValue()) changed++;
		}
		return changed <= CLICKED;
	}
}
