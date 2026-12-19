package dev.dungeonkit.ui.config;

import dev.dungeonkit.core.alerts.AlertSounds;
import dev.dungeonkit.core.config.OptionSpec;
import dev.dungeonkit.core.hud.HudScale;
import dev.dungeonkit.ui.config.ConfigScreenModel.Hit;
import java.util.List;
import java.util.function.ToIntFunction;
import java.util.stream.Collectors;

/** What the config screen's tooltips say (docs/DESIGN.md "Screens": everything has one), and the lines of the one shown last. */
final class ConfigTooltips {
	/** Sharp sizes a tooltip lists in full; GUI scale 5 and up have more. */
	private static final int MOST_SIZES = 7;

	private final ToIntFunction<String> textWidth;
	private Hit shownFor;
	private boolean shownKeys;
	private ThemePicker.Sample shownSample;
	private int shownVersion = -1;
	private List<String> lines = List.of();

	ConfigTooltips(ToIntFunction<String> textWidth) {
		this.textWidth = textWidth;
	}

	/**
	 * {@link #text}, wrapped; empty for none. What it says can change while the mouse rests on a control: every such change
	 * raises the model's {@code version}, and only that or another control builds the lines again.
	 */
	List<String> lines(Hit h, boolean keys, ThemePicker.Sample sample, int guiScale, int version) {
		if (h.equals(shownFor) && shownKeys == keys && shownSample == sample && shownVersion == version) return lines;
		shownFor = h;
		shownKeys = keys;
		shownSample = sample;
		shownVersion = version;
		String text = text(h, keys, sample, guiScale);
		lines = text == null ? List.of() : TextFit.wrap(text, ConfigScreenModel.TOOLTIP_WIDTH, textWidth);
		return lines;
	}

	/**
	 * For what is at {@code h}, or {@code null} for nothing; {@code keys}: it has the keyboard focus, so it names keys.
	 * {@code sample}: the theme's sample under the mouse. It gets one short line, because a plate would cover what is compared.
	 */
	private static String text(Hit h, boolean keys, ThemePicker.Sample sample, int guiScale) {
		if (sample != null) {
			String use = h.row().picker.isChosen(sample) ? sample.name() + " is in use" : "Click to use " + sample.name();
			return sample.problems().isEmpty() ? use : use + ". " + problemList(sample);
		}
		return switch (h.kind()) {
			case SIDEBAR -> h.entry().category == null ? "Show every setting" : "Show " + h.entry().label + " settings";
			case SEARCH -> "Type to filter settings by name or description";
			case SEARCH_CLEAR -> "Clear the search";
			case CARD_HEADER -> (h.card().expandedNow ? "Hide" : "Show")
					+ (h.card().feature == null ? " these settings" : " the settings for " + h.card().title);
			case TOGGLE -> h.card().title + " is " + (h.card().feature.enabled() ? "on. " : "off. ")
					+ (keys ? "Press Enter" : "Click") + " to turn it " + (h.card().feature.enabled() ? "off." : "on.");
			case OPTION -> h.row().spec.description() + (h.row().sharpOnly ? sharpHint(h, keys, guiScale)
					: keys ? keyHint(h.row().spec) : mouseHint(h.row().spec));
			case OPTION_RESET -> "Reset to default (" + formatDefault(h.row().spec) + ")";
			case FEATURE_RESET -> "Reset " + h.card().title + " to the defaults";
			case MOVE_HUD, EDIT_HUD -> "Open the HUD editor to move and scale elements";
			case TEST_SOUND -> testSoundTooltip(h.card());
			case DONE -> "Close. Changes are already saved.";
			case CARD -> h.card().description;
			case NONE -> null;
		};
	}

	/** The most problems a sample's tooltip names; {@code /dk theme reload} and the log have all. */
	static final int MAX_PROBLEMS = 4;

	/** "2 problems: colours.accent: ...; panel.padX: ..." with the parent's value taking over each. */
	private static String problemList(ThemePicker.Sample sample) {
		List<dev.dungeonkit.core.theme.ThemeProblem> all = sample.problems();
		String list = all.subList(0, Math.min(MAX_PROBLEMS, all.size())).stream().map(p -> p.key() + " " + p.message())
				.collect(Collectors.joining("; "));
		return sample.note() + ": " + list + (all.size() > MAX_PROBLEMS ? "; +" + (all.size() - MAX_PROBLEMS) + " more in the log" : "");
	}

	private static String testSoundTooltip(Card c) {
		if (!c.options.bool(AlertSounds.SOUND_KEY)) return "Sound is off. Turn on Sound to test it.";
		if (c.options.integer(AlertSounds.VOLUME_KEY) <= 0) return "Volume is 0%. Raise it to test the sound.";
		return "Play the alert sound at " + c.options.format(AlertSounds.VOLUME_KEY) + "% and replay the preview";
	}

	/** Where "HUD scale" stops, and that the value it has is none of these (typed, or saved at another GUI scale). */
	private static String sharpHint(Hit h, boolean keys, int guiScale) {
		List<Integer> sharp = HudScale.sharpPercents(guiScale);
		List<Integer> named = sharp.size() > MOST_SIZES ? sharp.subList(0, MOST_SIZES / 2) : sharp;
		String sizes = named.stream().map(String::valueOf).collect(Collectors.joining(", "))
				+ (named == sharp ? "" : ", ..., " + sharp.getLast()) + "%.";
		int value = h.card().options.integer(h.row().spec.key());
		return (keys ? " Left and Right" : " Drag") + " to set. Sharp at GUI scale " + guiScale + ": " + sizes
				+ (sharp.contains(value) ? "" : " " + value + "% is blurry.");
	}

	private static String mouseHint(OptionSpec<?> spec) {
		return switch (spec) {
			case OptionSpec.IntOption i -> " Drag to set (" + i.min() + i.unit() + "–" + i.max() + i.unit() + ").";
			case OptionSpec.EnumOption<?> e -> " Click to cycle, right-click to go back.";
			case OptionSpec.ThemeOption t -> " Click to cycle, right-click to go back.";
			case OptionSpec.ColourOption c -> " Click to cycle colours, right-click to go back.";
			case OptionSpec.BoolOption b -> " Click to switch.";
		};
	}

	private static String keyHint(OptionSpec<?> spec) {
		return switch (spec) {
			case OptionSpec.IntOption i -> " Left and Right to set (" + i.min() + i.unit() + "–" + i.max() + i.unit()
					+ "), with Ctrl in bigger steps.";
			case OptionSpec.EnumOption<?> e -> " Left and Right to change.";
			case OptionSpec.ColourOption c -> " Left and Right to change the colour.";
			case OptionSpec.ThemeOption t -> " Left and Right to change.";
			case OptionSpec.BoolOption b -> " Press Enter to switch.";
		};
	}

	@SuppressWarnings("unchecked")
	private static <T> String formatDefault(OptionSpec<T> spec) {
		return spec.format(spec.defaultValue()) + spec.unit();
	}
}
