package dev.dungeonkit.core.capture;

import dev.dungeonkit.core.menu.ContainerSlots;

/** The container on screen, as {@link CaptureRecorder} reads it. */
public interface CaptureMenu extends ContainerSlots {
	/** The game's menu object: only its identity is used. The same one again is the same window, also after a resize. */
	Object menu();

	String title();

	/** The item in slot {@code i}, or {@code null} when it is empty. Asked only for a slot that changed. */
	MenuSlot read(int i);
}
