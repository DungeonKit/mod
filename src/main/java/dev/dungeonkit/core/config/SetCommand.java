package dev.dungeonkit.core.config;

import dev.dungeonkit.core.theme.ThemeRegistry;
import dev.dungeonkit.core.theme.ThemeSpec;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Optional;

/**
 * The logic behind {@code /dk set}: changes one setting from chat. Pure, so the mc command only renders the result.
 * <ul>
 * <li>{@code /dk set <global> <value>}: a global option, e.g. {@code /dk set hudScale 150}</li>
 * <li>{@code /dk set <feature> on} or {@code off}: the feature itself</li>
 * <li>{@code /dk set <feature> <option> <value>}: e.g. {@code /dk set run_alerts volume 50}</li>
 * </ul>
 * Values are read strictly (unlike {@link OptionSpec#coerce}, which falls back to the default): a typo is an error the
 * player sees, never a silent reset. Numbers out of range are clamped and the reply says so. Keys and words are
 * case-insensitive.
 */
public final class SetCommand {
	private SetCommand() {}

	public static final String COMMAND = "/dk set ";
	private static final String ON_OFF = "on or off";

	public sealed interface Result permits Changed, CommandProblem {}

	/**
	 * The option changed (or already had that value). {@code label} is "HUD scale" or "Run alerts · Volume"; values are
	 * display forms without the unit; {@code toggle} means they are "on" or "off"; {@code undo} is the full command that puts the old value back.
	 */
	public record Changed(String label, String before, String after, String unit, boolean clamped, boolean toggle, String undo)
			implements Result {
		public boolean unchanged() {
			return before.equals(after);
		}
	}

	/** Tab completions for the word that starts at {@code start} in the text after {@code /dk set }. */
	public record Completion(int start, List<String> words) {}

	/** Runs {@code input} (the text after {@code /dk set }). */
	public static Result run(Config config, String input) {
		String text = input.strip();
		if (text.isEmpty()) {
			return new CommandProblem("Set what?", "", "/dk set hudScale 150", COMMAND + "hudScale ");
		}
		String[] first = splitFirst(text);
		OptionSpec<?> global = globalSpec(config, first[0]);
		if (global != null) return setOption(config.global(), global, global.name(), global.key(), first[1]);
		Optional<FeatureSettings> feature = config.featureNamed(first[0]);
		if (feature.isEmpty()) {
			return new CommandProblem("No setting called", first[0], "/dk list for names", "/dk list");
		}
		return setOnFeature(feature.get(), first[1].strip());
	}

	/** {@code on}/{@code off} switches the feature itself; anything else names one of its options. */
	private static Result setOnFeature(FeatureSettings f, String rest) {
		String name = f.spec().name();
		String path = COMMAND + f.id() + " ";
		boolean hasOptions = !f.spec().options().isEmpty();
		if (rest.isEmpty()) {
			return hasOptions ? new CommandProblem("Which " + name + " option?", "on, off, " + keys(f.options()), "type one", path)
					: new CommandProblem("Set " + name + " to what?", ON_OFF, "type a value", path);
		}
		Optional<Boolean> on = toggleWord(rest);
		if (on.isPresent()) {
			String before = onOff(f.enabled());
			f.setEnabled(on.get());
			return new Changed(name, before, onOff(f.enabled()), "", false, true, path + before);
		}
		String[] option = splitFirst(rest);
		if (!hasOptions || toggleWord(option[0]).isPresent()) {
			return new CommandProblem(name + " takes " + ON_OFF + ", not", rest, "try again", path);
		}
		OptionSpec<?> spec = optionSpec(f.options(), option[0]);
		if (spec == null) {
			return new CommandProblem(name + " has no option called", option[0], keys(f.options()), path);
		}
		return setOption(f.options(), spec, name + " · " + spec.name(), f.id() + " " + spec.key(), option[1]);
	}

	/** Sets one option; {@code path} is what stands between {@code /dk set } and the value. */
	private static Result setOption(OptionValues values, OptionSpec<?> spec, String label, String path, String valueText) {
		String command = COMMAND + path + " ";
		String raw = valueText.strip();
		if (raw.isEmpty()) return new CommandProblem("Set " + label + " to what?", accepted(spec), "type a value", command);
		Optional<Object> parsed = parse(spec, raw);
		if (parsed.isEmpty()) {
			return new CommandProblem(label + " takes " + accepted(spec) + ", not", raw, "try again", command);
		}
		String before = values.format(spec.key());
		Object stored = values.set(spec.key(), parsed.get());
		return new Changed(label, before, values.format(spec.key()), spec.unit(), !stored.equals(parsed.get()),
				spec instanceof OptionSpec.BoolOption, command + undoWord(before));
	}

	/** The on/off value {@code word} stands for (case-insensitive), or empty. No option key may be one of these words. */
	static Optional<Boolean> toggleWord(String word) {
		return switch (word.toLowerCase(Locale.ROOT)) {
			case "on", "true", "yes" -> Optional.of(true);
			case "off", "false", "no" -> Optional.of(false);
			default -> Optional.empty();
		};
	}

	private static String onOff(boolean on) {
		return on ? "on" : "off";
	}

	/** Completions for the last (possibly empty) word of {@code input}. */
	public static Completion complete(Config config, String input) {
		int start = input.lastIndexOf(' ') + 1;
		String partial = input.substring(start).toLowerCase(Locale.ROOT);
		String[] done = input.substring(0, start).strip().isEmpty() ? new String[0]
				: input.substring(0, start).strip().split("\\s+");
		List<String> all = new ArrayList<>();
		if (done.length == 0) {
			for (OptionSpec<?> s : config.global().specs()) all.add(s.key());
			for (FeatureSettings f : config.features()) all.add(f.id());
		} else {
			OptionSpec<?> global = globalSpec(config, done[0]);
			Optional<FeatureSettings> feature = config.featureNamed(done[0]);
			if (global != null && done.length == 1) {
				all.addAll(valueWords(global));
			} else if (global == null && feature.isPresent()) {
				if (done.length == 1) {
					all.add("on");
					all.add("off");
					for (OptionSpec<?> s : feature.get().options().specs()) all.add(s.key());
				} else if (done.length == 2) {
					OptionSpec<?> spec = optionSpec(feature.get().options(), done[1]);
					if (spec != null) all.addAll(valueWords(spec));
				}
			}
		}
		List<String> out = new ArrayList<>();
		for (String w : all) {
			if (w.toLowerCase(Locale.ROOT).startsWith(partial)) out.add(w);
		}
		return new Completion(start, out);
	}

	/** Strictly parses {@code raw} for {@code spec}; empty when it isn't a valid value. */
	static Optional<Object> parse(OptionSpec<?> spec, String raw) {
		String s = raw.strip();
		return switch (spec) {
			case OptionSpec.BoolOption b -> toggleWord(s).map(Object.class::cast);
			case OptionSpec.IntOption i -> {
				String n = !i.unit().isEmpty() && s.endsWith(i.unit()) ? s.substring(0, s.length() - i.unit().length()).strip()
						: s;
				if (!n.matches("[+-]?[0-9]{1,9}")) yield Optional.empty();
				yield Optional.of(Integer.parseInt(n));
			}
			case OptionSpec.EnumOption<?> e -> {
				String want = s.replace(' ', '_');
				for (Enum<?> c : e.type().getEnumConstants()) {
					if (c.name().equalsIgnoreCase(want)) yield Optional.of(c);
				}
				yield Optional.empty();
			}
			case OptionSpec.ColourOption c -> Optional.<Object>ofNullable(OptionSpec.ColourOption.parseHex(s));
			// Only an installed theme: a typo mustn't be kept as a pack that may come one day.
			case OptionSpec.ThemeOption t -> ThemeRegistry.installed().find(s.replace(' ', '-')).<Object>map(ThemeSpec::id);
		};
	}

	/** Short description of the accepted values, e.g. "50–200 %", "on or off", "Compact or Full width". */
	static String accepted(OptionSpec<?> spec) {
		return switch (spec) {
			case OptionSpec.BoolOption b -> ON_OFF;
			case OptionSpec.IntOption i -> i.min() + "–" + i.max() + (i.unit().isEmpty() ? "" : " " + i.unit());
			case OptionSpec.EnumOption<?> e -> {
				List<String> names = new ArrayList<>();
				for (Enum<?> c : e.type().getEnumConstants()) names.add(formatEnum(e, c));
				yield names.size() <= 1 ? String.join("", names)
						: String.join(", ", names.subList(0, names.size() - 1)) + " or " + names.getLast();
			}
			case OptionSpec.ColourOption c -> "a colour like #5EEAD4";
			case OptionSpec.ThemeOption t -> {
				List<String> names = new ArrayList<>(ThemeRegistry.installed().themes().stream().map(ThemeSpec::name).toList());
				yield names.size() <= 1 ? String.join("", names)
						: String.join(", ", names.subList(0, names.size() - 1)) + " or " + names.getLast();
			}
		};
	}

	/** Words worth suggesting as a value (enum names use '_' so they stay one word). */
	private static List<String> valueWords(OptionSpec<?> spec) {
		return switch (spec) {
			case OptionSpec.BoolOption b -> List.of("on", "off");
			case OptionSpec.IntOption i -> List.of(Integer.toString(i.defaultValue()), Integer.toString(i.min()),
					Integer.toString(i.max()));
			case OptionSpec.EnumOption<?> e -> {
				List<String> out = new ArrayList<>();
				for (Enum<?> c : e.type().getEnumConstants()) out.add(c.name().toLowerCase(Locale.ROOT));
				yield out;
			}
			case OptionSpec.ColourOption c -> List.of(c.format(c.defaultValue()));
			case OptionSpec.ThemeOption t -> t.ids();
		};
	}

	@SuppressWarnings("unchecked")
	private static <E extends Enum<E>> String formatEnum(OptionSpec.EnumOption<E> spec, Enum<?> value) {
		return spec.format((E) value);
	}

	/** A display value as one command word ("Full width" → "full_width"); other forms already parse back. */
	private static String undoWord(String formatted) {
		return formatted.replace(' ', '_');
	}

	private static OptionSpec<?> globalSpec(Config config, String word) {
		return optionSpec(config.global(), word);
	}

	private static OptionSpec<?> optionSpec(OptionValues values, String word) {
		for (OptionSpec<?> s : values.specs()) {
			if (s.key().equalsIgnoreCase(word)) return s;
		}
		return null;
	}

	private static String keys(OptionValues values) {
		List<String> keys = new ArrayList<>();
		for (OptionSpec<?> s : values.specs()) keys.add(s.key());
		return String.join(", ", keys);
	}

	/** {first word, rest} of an already-stripped string; rest keeps inner spaces. */
	private static String[] splitFirst(String text) {
		String t = text.strip();
		int space = t.indexOf(' ');
		return space < 0 ? new String[] {t, ""} : new String[] {t.substring(0, space), t.substring(space + 1)};
	}
}
