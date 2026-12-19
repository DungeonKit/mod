package dev.dungeonkit.ui.config;

import dev.dungeonkit.core.config.OptionSpec;
import dev.dungeonkit.core.config.OptionValues;
import dev.dungeonkit.core.hud.HudScale;
import dev.dungeonkit.core.hud.Rect;
import dev.dungeonkit.ui.Theme;
import java.util.List;

/**
 * What a click, a drag or a key does to one option, shared by both front ends (the classic screen,
 * {@link ConfigScreenModel}, and the ClickGUI, docs/DESIGN.md "ClickGUI"), so the same input changes the same value in
 * both. Pure: no drawing, no Minecraft; it only writes the {@link OptionValues} it is handed.
 */
public final class OptionEdits {
	/** Colours a colour option cycles through (left click forward, right click back). */
	public static final List<Integer> PALETTE = List.of(Theme.ACCENT, Theme.INFO, Theme.SUCCESS, Theme.WARNING,
			Theme.DANGER, Theme.CLASS_HEALER, Theme.CLASS_MAGE, Theme.CLASS_BERSERK, Theme.CLASS_ARCHER, Theme.CLASS_TANK,
			Theme.TEXT_PRIMARY);

	private OptionEdits() {
	}

	/** A click on the option: a switch flips, a choice goes one forward. A slider is dragged instead ({@link #slide}). */
	public static void press(OptionValues options, OptionSpec<?> spec) {
		if (spec instanceof OptionSpec.BoolOption b) options.set(b.key(), !options.bool(b.key()));
		else cycle(options, spec, 1);
	}

	/**
	 * A choice one forward ({@code dir} 1) or back (-1), wrapping: an enum, the theme (every installed one, in the
	 * registry's order) or a colour of {@link #PALETTE} (a colour not in it goes to the palette's first or last).
	 * Switches and sliders don't cycle.
	 */
	public static void cycle(OptionValues options, OptionSpec<?> spec, int dir) {
		switch (spec) {
			case OptionSpec.EnumOption<?> e -> {
				Object[] values = e.type().getEnumConstants();
				int i = ((Enum<?>) options.get(e.key())).ordinal();
				options.set(e.key(), values[Math.floorMod(i + dir, values.length)]);
			}
			case OptionSpec.ThemeOption t -> {
				List<String> ids = t.ids();
				int i = ids.indexOf((String) options.get(t.key()));
				options.set(t.key(), ids.get(i < 0 ? 0 : Math.floorMod(i + dir, ids.size())));
			}
			case OptionSpec.ColourOption col -> {
				int i = PALETTE.indexOf((Integer) options.get(col.key()));
				int next = i < 0 ? (dir > 0 ? 0 : PALETTE.size() - 1) : Math.floorMod(i + dir, PALETTE.size());
				options.set(col.key(), PALETTE.get(next));
			}
			default -> { }
		}
	}

	/**
	 * Sets a slider from a mouse x over its track. A {@code sharpOnly} slider ("HUD scale") stops only where the HUD
	 * is drawn sharp at this GUI scale ({@link HudScale#nearestSharp}).
	 */
	public static void slide(OptionValues options, OptionSpec.IntOption spec, Rect track, double mx, boolean sharpOnly,
			int guiScale) {
		int value = sliderValue(spec, track, mx);
		options.set(spec.key(), sharpOnly ? HudScale.nearestSharp(value, guiScale) : value);
	}

	/** Value for a mouse x over a slider track: the track's ends are min and max, rounded to whole steps. */
	public static int sliderValue(OptionSpec.IntOption spec, Rect track, double mx) {
		double span = Math.max(1, track.w() - 1);
		double t = Math.clamp((mx - track.x()) / span, 0.0, 1.0);
		return (int) Math.round(spec.min() + t * (spec.max() - spec.min()));
	}

	/** Knob position 0..1 for an int option's current value. */
	public static float sliderFraction(OptionSpec.IntOption spec, int value) {
		if (spec.max() == spec.min()) return 1f;
		return Math.clamp((float) (value - spec.min()) / (spec.max() - spec.min()), 0f, 1f);
	}

	/** The option back to its default. */
	public static void reset(OptionValues options, OptionSpec<?> spec) {
		options.reset(spec.key());
	}
}
