package dev.dungeonkit.ui.config;

import dev.dungeonkit.core.config.Category;
import dev.dungeonkit.core.hud.Rect;
import dev.dungeonkit.ui.Sigil;

/** Sidebar row: a category ({@code null} = All), its label and sigil, and how many cards it holds. */
public final class SidebarEntry {
	final Category category;
	final String label;
	final Sigil sigil;
	int count;
	Rect rect;

	SidebarEntry(Category category, String label) {
		this.category = category;
		this.label = label;
		this.sigil = category == null ? Sigil.MARK : Sigil.of(category);
	}

	public Category category() {
		return category;
	}

	public String label() {
		return label;
	}

	public int count() {
		return count;
	}

	public Sigil sigil() {
		return sigil;
	}

	public Rect rect() {
		return rect;
	}
}
