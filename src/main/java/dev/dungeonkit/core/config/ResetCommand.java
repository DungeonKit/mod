package dev.dungeonkit.core.config;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Optional;

/**
 * The logic behind {@code /dk reset}: one feature, the general settings or everything back to defaults, with one undo.
 * <ul>
 * <li>{@code /dk reset <feature>}, {@code /dk reset general}, {@code /dk reset all}</li>
 * <li>{@code /dk reset undo}: puts back what the last reset changed, except settings changed again since</li>
 * </ul>
 * A reset asks nothing first: undo covers a slip and never gets in the way. It lasts until the next reset that changes
 * something, or until the game closes. HUD positions are not touched (the HUD editor has its own "Reset all" and undo).
 */
public final class ResetCommand {
	public static final String COMMAND = "/dk reset ";
	public static final String UNDO_COMMAND = COMMAND + "undo";
	/** What "everything" is called in replies. */
	public static final String ALL_LABEL = "All settings";

	private static final String ALL = "all";
	private static final String GENERAL = "general";
	private static final String UNDO = "undo";
	/** Words with a meaning here; {@link Config#register} refuses them as feature ids. */
	static final List<String> WORDS = List.of(ALL, GENERAL, UNDO);

	public sealed interface Result permits Done, Undone, CommandProblem {}

	/** {@code label} is at its defaults; {@code changed} is false if it already was. {@code feature} is set for one feature. */
	public record Done(String label, boolean changed, Optional<FeatureSettings> feature) implements Result {}

	/** The reset of {@code label} was undone. */
	public record Undone(String label) implements Result {}

	private final Config config;
	private String undoLabel;
	private List<Runnable> undo = List.of();

	public ResetCommand(Config config) {
		this.config = config;
	}

	public boolean canUndo() {
		return !undo.isEmpty();
	}

	/** Runs {@code input} (the text after {@code /dk reset }). */
	public Result run(String input) {
		String word = input.strip();
		switch (word.toLowerCase(Locale.ROOT)) {
			case "" -> {
				return new CommandProblem("Reset what?", "a feature, general or all", "type one", COMMAND);
			}
			case ALL -> {
				return reset(ALL_LABEL, true, List.copyOf(config.features()), Optional.empty());
			}
			case GENERAL -> {
				return reset(Config.GLOBAL_NAME, true, List.of(), Optional.empty());
			}
			case UNDO -> {
				return undo();
			}
			default -> {
				Optional<FeatureSettings> f = config.featureNamed(word);
				if (f.isEmpty()) return new CommandProblem("No feature called", word, "/dk list for names", "/dk list");
				return reset(f.get().spec().name(), false, List.of(f.get()), f);
			}
		}
	}

	/** Words that can complete {@code input}; undo only while there is something to undo. */
	public List<String> complete(String input) {
		List<String> all = new ArrayList<>(List.of(ALL, GENERAL));
		if (canUndo()) all.add(UNDO);
		for (FeatureSettings f : config.features()) all.add(f.id());
		String partial = input.toLowerCase(Locale.ROOT);
		all.removeIf(w -> !w.startsWith(partial));
		return all;
	}

	private Result reset(String label, boolean general, List<FeatureSettings> features, Optional<FeatureSettings> one) {
		List<Runnable> restore = new ArrayList<>();
		if (general) rememberOptions(config.global(), restore);
		for (FeatureSettings f : features) {
			if (f.enabled() != f.spec().enabledByDefault()) {
				boolean was = f.enabled();
				restore.add(() -> f.setEnabled(was));
			}
			rememberOptions(f.options(), restore);
		}
		if (restore.isEmpty()) return new Done(label, false, one);
		config.beginBatch();
		try {
			if (general) config.global().reset();
			for (FeatureSettings f : features) f.reset();
		} finally {
			config.endBatch();
		}
		undoLabel = label;
		undo = restore;
		return new Done(label, true, one);
	}

	private static void rememberOptions(OptionValues values, List<Runnable> restore) {
		for (OptionSpec<?> spec : values.specs()) {
			String key = spec.key();
			if (values.isDefault(key)) continue;
			Object was = values.get(key);
			restore.add(() -> {
				if (values.isDefault(key)) values.set(key, was); // set again since the reset: the newer value wins
			});
		}
	}

	private Result undo() {
		if (!canUndo()) return new CommandProblem("No reset to undo", "", "/dk for settings", "/dk");
		List<Runnable> restore = undo;
		undo = List.of();
		config.beginBatch();
		try {
			restore.forEach(Runnable::run);
		} finally {
			config.endBatch();
		}
		return new Undone(undoLabel);
	}
}
