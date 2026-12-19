package dev.dungeonkit.feature.terminal;

import dev.dungeonkit.core.terminal.TerminalSlot;
import dev.dungeonkit.core.terminal.TerminalSlots;
import dev.dungeonkit.core.terminal.TerminalTitle;
import dev.dungeonkit.ui.SlotHighlight;
import java.util.ArrayList;
import java.util.List;

/**
 * One terminal on screen. Asked for its marks every frame, it solves again only when a slot or the cursor changed, so an
 * unchanged frame allocates nothing.
 */
public final class OpenTerminal {
	private final TerminalHelperFeature feature;
	private final TerminalTitle title;
	private final TerminalSlots slots;
	/** What was last solved. The menu's state id isn't used: a server may not advance it. */
	private final Object[] seen;
	private final int[] seenCount;
	private boolean seenCarrying;
	private List<SlotHighlight> marks = List.of();

	OpenTerminal(TerminalHelperFeature feature, TerminalTitle title, TerminalSlots slots) {
		this.feature = feature;
		this.title = title;
		this.slots = slots;
		this.seen = new Object[slots.size()];
		this.seenCount = new int[seen.length];
	}

	/** What to draw this frame; empty while the feature is off. */
	public List<SlotHighlight> marks() {
		if (!feature.enabled()) return List.of();
		if (changed()) marks = feature.highlights(title, read(), seenCarrying);
		return marks;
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

	private List<TerminalSlot> read() {
		List<TerminalSlot> out = new ArrayList<>(seen.length);
		for (int i = 0; i < seen.length; i++) {
			TerminalSlot s = slots.read(i);
			if (s != null) out.add(s);
		}
		return out;
	}
}
