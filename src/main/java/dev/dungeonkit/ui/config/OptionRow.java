package dev.dungeonkit.ui.config;

import dev.dungeonkit.core.config.OptionSpec;
import dev.dungeonkit.core.config.OptionValues;
import dev.dungeonkit.core.hud.Rect;
import dev.dungeonkit.ui.Tween;
import dev.dungeonkit.ui.UiPrefs;

/** One option inside a card. Layout fields are valid while the card is expanded. */
public final class OptionRow {
	final OptionSpec<?> spec;
	private final OptionValues options;
	final Tween knob;
	String label;
	int y;
	Rect control;
	Rect reset;
	Rect track;
	Rect switchRect;
	/** Samples to click instead of a value that cycles ("Theme"), {@code null} for every other option. */
	ThemePicker picker;
	/** A slider that stops only where the HUD is drawn sharp ("HUD scale", {@link dev.dungeonkit.core.hud.HudScale}). */
	boolean sharpOnly;
	private Object cachedValue;
	private String cachedText;

	OptionRow(OptionSpec<?> spec, OptionValues options, UiPrefs prefs) {
		this.spec = spec;
		this.options = options;
		this.knob = spec instanceof OptionSpec.BoolOption ? new Tween(prefs, options.bool(spec.key()) ? 1 : 0) : null;
	}

	/** A row for another front end (the ClickGUI, docs/DESIGN.md "ClickGUI") over the same option values. */
	public static OptionRow of(OptionSpec<?> spec, OptionValues options, UiPrefs prefs) {
		return new OptionRow(spec, options, prefs);
	}

	public OptionSpec<?> spec() {
		return spec;
	}

	/** Display text of the value (no unit: draw {@code spec().unit()} after it in muted), cached until it changes. */
	public String valueText() {
		Object v = options.get(spec.key());
		if (!v.equals(cachedValue)) {
			cachedValue = v;
			cachedText = options.format(spec.key());
		}
		return cachedText;
	}

	/** Switch knob position 0 (off) .. 1 (on), eased with frame time; 0 for an option that is no switch. */
	public float switchPosition(long nowMs) {
		return knob == null ? 0f : knob.towards(options.bool(spec.key()), nowMs);
	}

	/** Whether (mx, my) is on what changes the option: its control, or one of the samples. */
	boolean controlAt(double mx, double my) {
		return picker != null ? picker.at(mx, my) != null : control.contains(mx, my);
	}

	/** The samples that stand below the option's name instead of a control beside it, or {@code null}. */
	public ThemePicker picker() {
		return picker;
	}

	public String label() {
		return label;
	}

	public int y() {
		return y;
	}

	/** The control; of an option with a {@link #picker()} the chosen sample, which is where the focus stands. */
	public Rect control() {
		return control;
	}

	public Rect reset() {
		return reset;
	}

	/** Switch drawn at the right of the control (on/off options only), or {@code null}. */
	public Rect switchRect() {
		return switchRect;
	}

	/** Slider track (int options only), or {@code null}. */
	public Rect track() {
		return track;
	}
}
