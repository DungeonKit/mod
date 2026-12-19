package dev.dungeonkit.core.terminal;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/**
 * "Change all to same color!": every pane steps through {@link #CYCLE}, forward on a left click, back on a right click.
 * Pure maths over one board; {@link SameColourTarget} remembers which colour was picked.
 *
 * <p>Only stained glass panes in a cycle colour are part of the puzzle; anything else (the black filler) is ignored.
 */
public final class SameColour {
	private SameColour() {}

	/** The order a left click steps through, wrapping round. As in NoammAddons (RubixTerminal.kt). */
	public static final List<TerminalColour> CYCLE = List.of(TerminalColour.RED, TerminalColour.ORANGE, TerminalColour.YELLOW,
			TerminalColour.GREEN, TerminalColour.BLUE);

	/** What the pane in slot {@code index} still needs: {@code clicks} left clicks, or that many right clicks if negative. */
	public record Clicks(int index, int clicks) {}

	/** Signed clicks from one cycle colour to another, the shorter way round (left clicks if both are as long). */
	static int clicks(TerminalColour from, TerminalColour to) {
		int n = CYCLE.size();
		int forward = Math.floorMod(CYCLE.indexOf(to) - CYCLE.indexOf(from), n);
		return forward <= n - forward ? forward : forward - n;
	}

	/** The pane's cycle colour; empty when the slot isn't part of the puzzle. */
	static Optional<TerminalColour> colour(TerminalSlot s) {
		if (s.empty() || !s.pane()) return Optional.empty();
		return TerminalColour.ofItem(s.itemId(), s.name()).filter(CYCLE::contains);
	}

	/**
	 * The colour that takes the fewest clicks in total. Ties go to {@code preferred} ({@code null} for none), then to
	 * the first in the cycle. Empty without puzzle panes.
	 */
	static Optional<TerminalColour> cheapest(List<TerminalSlot> slots, TerminalColour preferred) {
		List<TerminalColour> panes = slots.stream().map(SameColour::colour).flatMap(Optional::stream).toList();
		if (panes.isEmpty()) return Optional.empty();
		TerminalColour best = null;
		int bestCost = Integer.MAX_VALUE;
		for (TerminalColour to : CYCLE) {
			int cost = 0;
			for (TerminalColour from : panes) cost += Math.abs(clicks(from, to));
			if (cost < bestCost || cost == bestCost && to == preferred) {
				best = to;
				bestCost = cost;
			}
		}
		return Optional.of(best);
	}

	/** Clicks each pane needs to reach {@code target}, in slot order; panes already there are left out. */
	static List<Clicks> toward(TerminalColour target, List<TerminalSlot> slots) {
		List<Clicks> out = new ArrayList<>();
		for (TerminalSlot s : slots) {
			Optional<TerminalColour> c = colour(s);
			if (c.isPresent() && c.get() != target) out.add(new Clicks(s.index(), clicks(c.get(), target)));
		}
		return out;
	}
}
