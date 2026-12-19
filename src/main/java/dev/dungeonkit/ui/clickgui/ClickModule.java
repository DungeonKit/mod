package dev.dungeonkit.ui.clickgui;

import dev.dungeonkit.core.config.Category;
import dev.dungeonkit.core.config.Config;
import dev.dungeonkit.core.config.FeatureSettings;
import dev.dungeonkit.core.config.OptionSpec;
import dev.dungeonkit.core.config.OptionValues;
import dev.dungeonkit.ui.Theme;
import dev.dungeonkit.ui.Tween;
import dev.dungeonkit.ui.UiPrefs;
import dev.dungeonkit.ui.config.OptionRow;
import dev.dungeonkit.ui.config.SettingsSearch;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * One module of a ClickGUI panel (docs/DESIGN.md "ClickGUI"): a feature, or the global options ("General settings",
 * no switch). Its option rows are {@link OptionRow}s over the same {@link OptionValues} the classic screen edits, so
 * both front ends read and write one config.
 */
public final class ClickModule {
	private final String id;
	private final String title;
	private final String description;
	private final Category category;
	private final FeatureSettings feature;
	private final OptionValues options;
	private final List<OptionRow> rows;
	private final int rowsHeight;
	private final String haystack;
	boolean expanded;
	/** 0 closed to 1 open, eased over {@link Theme#MOTION_OPEN_MS} (instant without motion: {@code motion}). */
	private final Tween opening;
	/** How much of the option rows shows now, in GUI pixels. */
	private int openRows;

	ClickModule(String id, String title, String description, Category category, FeatureSettings feature,
			OptionValues options, UiPrefs prefs, UiPrefs motion) {
		this.opening = new Tween(motion, Theme.MOTION_OPEN_MS, 0);
		this.id = id;
		this.title = title;
		this.description = description;
		this.category = category;
		this.feature = feature;
		this.options = options;
		List<OptionRow> made = new ArrayList<>();
		int h = 0;
		for (OptionSpec<?> spec : options.specs()) {
			made.add(OptionRow.of(spec, options, prefs));
			h += ClickGuiLayout.rowHeight(spec);
		}
		this.rows = Collections.unmodifiableList(made);
		this.rowsHeight = h;
		this.haystack = SettingsSearch.haystack(title, description, category, options.specs());
	}

	public String id() {
		return id;
	}

	public String title() {
		return title;
	}

	public String description() {
		return description;
	}

	public Category category() {
		return category;
	}

	/** The feature, or {@code null} for the global options. */
	public FeatureSettings feature() {
		return feature;
	}

	/** Has an on/off switch (every module but the global options). */
	public boolean switchable() {
		return feature != null;
	}

	/** The values the rows edit (the feature's options, or the global ones). */
	public OptionValues options() {
		return options;
	}

	/** The option differs from its default, so its row shows the reset glyph. */
	public boolean changed(OptionRow row) {
		return !options.isDefault(row.spec().key());
	}

	/** "HUD scale" of the global options: a slider that stops only where the HUD is drawn sharp. */
	public boolean sharpOnly(OptionRow row) {
		return feature == null && row.spec().key().equals(Config.HUD_SCALE);
	}

	/** On: a feature that is enabled; the global options always count as on. */
	public boolean on() {
		return feature == null || feature.enabled();
	}

	/** Every option of the module, in the order the classic screen shows them. */
	public List<OptionRow> rows() {
		return rows;
	}

	public boolean expanded() {
		return expanded;
	}

	/**
	 * Height in GUI pixels as drawn now: its own row, plus the part of its option rows ({@link ClickGuiLayout#rowHeight})
	 * that the open or close ease has uncovered. Hit testing uses the same number, so a press hits what is drawn.
	 */
	public int height() {
		return ClickGuiLayout.MODULE_H + openRows;
	}

	/** Some of the option rows show (open, or still closing). */
	public boolean showsRows() {
		return openRows > 0;
	}

	/** Follows {@link #expanded} at {@code nowMs}. */
	void tick(long nowMs) {
		opening.target(expanded ? 1 : 0, nowMs);
		openRows = (int) Math.round(opening.value(nowMs) * rowsHeight);
	}

	boolean matches(String normalisedQuery) {
		return SettingsSearch.matches(haystack, normalisedQuery);
	}
}
