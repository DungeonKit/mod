package dev.dungeonkit.core.terminal;

import dev.dungeonkit.core.menu.ContainerSlots;

/** An open terminal's own slots. */
public interface TerminalSlots extends ContainerSlots {
	/** Slot {@code i} as plain data, or {@code null} when it is empty. Asked only after something changed. */
	TerminalSlot read(int i);
}
