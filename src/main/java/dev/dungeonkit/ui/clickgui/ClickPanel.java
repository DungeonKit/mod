package dev.dungeonkit.ui.clickgui;

import dev.dungeonkit.core.config.Category;
import dev.dungeonkit.core.hud.Rect;
import dev.dungeonkit.ui.Theme;
import dev.dungeonkit.ui.Tween;
import dev.dungeonkit.ui.UiPrefs;
import dev.dungeonkit.ui.config.OptionRow;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * One column of the ClickGUI: a {@link Category} with its modules. A header to drag it by (right click folds it to
 * the header), the modules under it; its height follows the expanded modules and stops at {@link #maxHeight}, past
 * which the modules scroll inside the panel. Layout fields are valid after {@link ClickGuiModel#layout}.
 */
public final class ClickPanel {
	private final Category category;
	private final List<ClickModule> modules;
	/** The modules the search leaves (all of them without a search). */
	final List<ClickModule> shown = new ArrayList<>();
	private final List<ClickModule> shownView = Collections.unmodifiableList(shown);

	int x;
	int y;
	int w;
	/** Tallest it may be: to the bottom of the room it stands in. */
	int maxHeight;
	boolean folded;
	int scroll;
	/** Moved by the player (or restored from a place): the start layout no longer decides where it is. */
	boolean placed;
	/** Its column in the start layout (0 = left), for the staggered entrance. */
	int column;
	/** 1 open to 0 folded, eased like a module. */
	private final Tween unfold;
	private float openness = 1f;

	ClickPanel(Category category, List<ClickModule> modules, UiPrefs motion) {
		this.category = category;
		this.unfold = new Tween(motion, Theme.MOTION_OPEN_MS, 1);
		this.modules = Collections.unmodifiableList(new ArrayList<>(modules));
		this.shown.addAll(modules);
	}

	public Category category() {
		return category;
	}

	public String title() {
		return category.label();
	}

	/** Every module of the category. */
	public List<ClickModule> modules() {
		return modules;
	}

	/** The modules shown now (the search's matches). */
	public List<ClickModule> shown() {
		return shownView;
	}

	public boolean folded() {
		return folded;
	}

	/** Pixels the modules are scrolled up inside the panel. */
	public int scroll() {
		return scroll;
	}

	/** Height of all shown modules, as if nothing were cut off. */
	public int contentHeight() {
		int h = 0;
		for (ClickModule m : shown) h += m.height();
		return h;
	}

	/** How much of the modules shows below the header: up to the room left, eased to none as it folds. */
	public int bodyHeight() {
		if (openness <= 0f) return 0;
		int full = fullBodyHeight();
		return openness >= 1f ? full : Math.round(full * openness);
	}

	private int fullBodyHeight() {
		return Math.max(0, Math.min(contentHeight(), maxHeight - ClickGuiLayout.HEADER_H));
	}

	public int maxScroll() {
		return folded ? 0 : Math.max(0, contentHeight() - fullBodyHeight());
	}

	/** Follows {@link #folded} and the modules' ease at {@code nowMs}. */
	void tick(long nowMs) {
		unfold.target(folded ? 0 : 1, nowMs);
		openness = (float) unfold.value(nowMs);
		for (ClickModule m : modules) m.tick(nowMs);
		clampScroll();
	}

	/** Folded or unfolded at once, with no ease (a restored or reset layout). */
	void snapFold() {
		unfold.snap(folded ? 0 : 1);
		openness = folded ? 0f : 1f;
	}

	public Rect header() {
		return new Rect(x, y, w, ClickGuiLayout.HEADER_H);
	}

	/** The panel's box: header and the part of the modules that shows. */
	public Rect box() {
		return new Rect(x, y, w, ClickGuiLayout.HEADER_H + bodyHeight());
	}

	/** Where a shown module's own row is drawn (may lie outside {@link #body()} while scrolled away). */
	public Rect moduleRow(ClickModule m) {
		int top = y + ClickGuiLayout.HEADER_H - scroll;
		for (ClickModule s : shown) {
			if (s == m) return new Rect(x, top, w, ClickGuiLayout.MODULE_H);
			top += s.height();
		}
		return null;
	}

	/** Where an option row of an expanded shown module is drawn (scrolled like the modules), or {@code null}. */
	public Rect optionRow(ClickModule m, OptionRow row) {
		Rect mr = moduleRow(m);
		if (mr == null || !m.showsRows()) return null;
		int top = mr.bottom();
		for (OptionRow r : m.rows()) {
			int h = ClickGuiLayout.rowHeight(r.spec());
			if (r == row) return new Rect(x, top, w, h);
			top += h;
		}
		return null;
	}

	/** The area the modules are clipped to. */
	public Rect body() {
		return new Rect(x, y + ClickGuiLayout.HEADER_H, w, bodyHeight());
	}

	void clampScroll() {
		scroll = Math.clamp(scroll, 0, maxScroll());
	}
}
