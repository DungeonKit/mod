package dev.dungeonkit.ui.config;

import dev.dungeonkit.core.config.OptionValues;

/** Gives a settings card its feature's alert to preview (docs/DESIGN.md "Screens"). */
@FunctionalInterface
public interface AlertPreview {
	/**
	 * @param option key of an option: the alert it switches on, or {@code null} if it is off or has none. {@code null}:
	 *     the first alert that is on, or {@code null} if none is
	 */
	AlertSample sample(String option);

	/** Whether the alert that {@code key} switches on is the one to show for {@code option}, as far as options go. */
	static boolean shows(OptionValues options, String key, String option) {
		return (option == null || option.equals(key)) && options.bool(key);
	}
}
