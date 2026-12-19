package dev.dungeonkit.core.config;

import java.util.List;
import java.util.Objects;

/**
 * What a feature registers at startup: a stable id (used in the JSON file and {@code /dk toggle}), a sentence-case name,
 * a one-line description, its category, whether it is on by default, and its extra options.
 */
public record FeatureSpec(String id, String name, String description, Category category, boolean enabledByDefault,
		List<OptionSpec<?>> options) {
	public FeatureSpec {
		if (id == null || !id.matches("[a-z][a-z0-9_]*")) {
			throw new IllegalArgumentException("Feature id must be lower_snake_case: " + id);
		}
		Objects.requireNonNull(name);
		Objects.requireNonNull(description);
		Objects.requireNonNull(category);
		options = List.copyOf(options);
		for (OptionSpec<?> o : options) {
			if (SetCommand.toggleWord(o.key()).isPresent()) {
				throw new IllegalArgumentException("Option key means on or off in /dk set: " + id + "." + o.key());
			}
		}
	}

	public static FeatureSpec of(String id, String name, String description, Category category, boolean enabledByDefault,
			OptionSpec<?>... options) {
		return new FeatureSpec(id, name, description, category, enabledByDefault, List.of(options));
	}
}
