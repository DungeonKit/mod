package dev.dungeonkit.core.theme;

import com.google.gson.GsonBuilder;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParseException;
import com.google.gson.JsonParser;
import com.google.gson.JsonPrimitive;
import dev.dungeonkit.core.text.HexColour;
import dev.dungeonkit.core.theme.ThemeSpec.Background;
import dev.dungeonkit.core.theme.ThemeSpec.Choice;
import dev.dungeonkit.core.theme.ThemeSpec.Corner;
import dev.dungeonkit.core.theme.ThemeSpec.Icons;
import dev.dungeonkit.core.theme.ThemeSpec.Motion;
import dev.dungeonkit.core.theme.ThemeSpec.PanelStyle;
import dev.dungeonkit.core.theme.ThemeSpec.Rule;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.EnumMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

/**
 * Reads one {@code theme.json} (docs/DESIGN.md "Theme packs", {@code docs/THEMES.md}). Nothing in it can stop the game: a key that is
 * unknown or has a bad value is reported ({@link ThemeProblem}) and left to the parent; only a file that isn't a JSON object at
 * all gives no draft. Gson reads leniently, so {@code //} and block comments are fine (a trailing comma is not: the error names its line).
 */
public final class ThemeFile {
	private ThemeFile() {}

	/** The format this version writes and reads; a higher one is read as far as it is understood. */
	public static final int FORMAT = 1;
	/** Longest id (a pack folder's name) and name; the picker's sample is 156 px wide. */
	public static final int MAX_ID = 32;
	public static final int MAX_NAME = 24;
	public static final int MAX_DESCRIPTION = 120;

	private static final Pattern ID = Pattern.compile("[a-z0-9_-]{1," + MAX_ID + "}");
	private static final Pattern SETTING = Pattern.compile("[a-z0-9_]+(\\.[a-z0-9_]+)?");

	/** What {@link #parse} found: the draft ({@code null} if the file is unreadable) and every problem in it, in file order. */
	public record Parsed(ThemeDraft draft, List<ThemeProblem> problems) {
		public Parsed {
			problems = List.copyOf(problems);
		}

		/** Unreadable as a whole: the picker lists the pack with its problem, and it can't be picked. */
		public boolean broken() {
			return draft == null;
		}
	}

	/**
	 * The id of the pack in folder or zip {@code fileName}: its name without ".zip", lower case, spaces as "-". Empty when that
	 * leaves something other than letters, digits, "-" and "_", or more than {@link #MAX_ID} of them.
	 */
	public static Optional<String> idFor(String fileName) {
		String n = fileName.trim();
		if (n.toLowerCase(Locale.ROOT).endsWith(".zip")) n = n.substring(0, n.length() - 4);
		n = n.trim().toLowerCase(Locale.ROOT).replace(' ', '-');
		return ID.matcher(n).matches() ? Optional.of(n) : Optional.empty();
	}

	/** {@code id} can be a theme's id as it stands: lower-case letters, digits, "-" and "_", at most {@link #MAX_ID}. */
	public static boolean isId(String id) {
		return id != null && ID.matcher(id).matches();
	}

	public static Parsed parse(String id, String text) {
		List<ThemeProblem> problems = new ArrayList<>();
		JsonObject root;
		try {
			String t = text != null && !text.isEmpty() && text.charAt(0) == '\uFEFF' ? text.substring(1) : text;
			if (t == null || t.isBlank()) throw new JsonParseException("the file is empty");
			JsonElement e = JsonParser.parseString(t);
			if (!e.isJsonObject()) throw new JsonParseException("it is not a { ... } object");
			root = e.getAsJsonObject();
		} catch (JsonParseException | IllegalStateException e) {
			problems.add(new ThemeProblem(id, "theme.json", "can't be read (" + reason(e) + "); the pack is left out"));
			return new Parsed(null, problems);
		}
		return new Parsed(new Reader(id, problems).read(root), problems);
	}

	/**
	 * {@code spec} as a whole {@code theme.json}: every key, written out, so that the file says everything even where it matches
	 * {@code extendsId}. {@link #parse} reads it back without a problem, and over {@code extendsId} it makes the same theme
	 * ({@code /dk theme export}). The description is left out when empty (an empty one is a problem when read).
	 */
	public static String write(ThemeSpec spec, String extendsId) {
		JsonObject root = new JsonObject();
		root.addProperty("format", FORMAT);
		root.addProperty("name", spec.name());
		if (!spec.description().isBlank()) root.addProperty("description", spec.description());
		root.addProperty("extends", extendsId);
		JsonObject panel = new JsonObject();
		panel.addProperty("style", spec.panel().key());
		panel.addProperty("corner", spec.corner().key());
		panel.addProperty("rule", spec.rule().key());
		panel.addProperty("edge", spec.edge());
		panel.addProperty("background", spec.background().key());
		panel.addProperty("padX", spec.padX());
		panel.addProperty("padY", spec.padY());
		panel.addProperty("lineGap", spec.lineGap());
		panel.addProperty("bigNumber", spec.bigNumber());
		root.add("panel", panel);
		root.addProperty("motion", spec.motion().key());
		root.addProperty("icons", spec.icons().key());
		JsonObject colours = new JsonObject();
		for (ColourRole r : ColourRole.values()) colours.addProperty(r.key(), HexColour.format(spec.colour(r)));
		root.add("colours", colours);
		JsonObject defaults = new JsonObject();
		spec.defaults().forEach((k, v) -> {
			switch (v) {
				case Boolean b -> defaults.addProperty(k, b);
				case Number n -> defaults.addProperty(k, n);
				case Enum<?> e -> defaults.addProperty(k, e.name().toLowerCase(Locale.ROOT));
				default -> defaults.addProperty(k, String.valueOf(v));
			}
		});
		root.add("defaults", defaults);
		return new GsonBuilder().setPrettyPrinting().disableHtmlEscaping().create().toJson(root) + "\n";
	}

	private static String reason(Exception e) {
		String m = e.getMessage();
		if (m == null) return "not JSON";
		// Gson's message ends with a link to its troubleshooting page: keep the part a player can use.
		int see = m.indexOf("\nSee ");
		// and a Java class name in front ("java.io.EOFException: ") means nothing to a player.
		return (see >= 0 ? m.substring(0, see) : m).replaceAll("[a-z][\\w.]*\\.[A-Z]\\w*(Exception|Error): ", "").strip();
	}

	private static final class Reader {
		private final String id;
		private final List<ThemeProblem> problems;

		Reader(String id, List<ThemeProblem> problems) {
			this.id = id;
			this.problems = problems;
		}

		ThemeDraft read(JsonObject root) {
			String name = null, description = null, parent = null;
			PanelStyle panel = null;
			Corner corner = null;
			Rule rule = null;
			Boolean edge = null;
			Background background = null;
			Integer padX = null, padY = null, lineGap = null, bigNumber = null;
			Motion motion = null;
			Icons icons = null;
			Map<ColourRole, Integer> colours = new EnumMap<>(ColourRole.class);
			Map<String, Object> defaults = new LinkedHashMap<>();
			boolean coloursSeen = false;

			for (Map.Entry<String, JsonElement> e : root.entrySet()) {
				String key = e.getKey();
				JsonElement v = e.getValue();
				switch (key) {
					case "format" -> format(v);
					case "name" -> name = text(key, v, MAX_NAME);
					case "description" -> description = text(key, v, MAX_DESCRIPTION);
					case "extends" -> parent = parent(v);
					case "panel" -> {
						JsonObject o = object(key, v);
						if (o == null) break;
						for (Map.Entry<String, JsonElement> p : o.entrySet()) {
							String k = "panel." + p.getKey();
							JsonElement pv = p.getValue();
							switch (p.getKey()) {
								case "style" -> panel = choice(k, pv, PanelStyle.class);
								case "corner" -> corner = choice(k, pv, Corner.class);
								case "rule" -> rule = choice(k, pv, Rule.class);
								case "edge" -> edge = bool(k, pv);
								case "background" -> background = choice(k, pv, Background.class);
								case "padX" -> padX = number(k, pv, 0, ThemeSpec.MAX_PAD_X);
								case "padY" -> padY = number(k, pv, 0, ThemeSpec.MAX_PAD_Y);
								case "lineGap" -> lineGap = number(k, pv, 0, ThemeSpec.MAX_LINE_GAP);
								case "bigNumber" -> bigNumber = number(k, pv, ThemeSpec.MIN_BIG_NUMBER, ThemeSpec.MAX_BIG_NUMBER);
								default -> unknown(k, "style, corner, rule, edge, background, padX, padY, lineGap, bigNumber");
							}
						}
					}
					// Alerts once had a style (sigil, line or plain); every alert is its title alone, so an old pack's
					// "alert" loads and changes nothing.
					case "alert" -> { }
					case "motion" -> motion = choice(key, v, Motion.class);
					case "icons" -> icons = choice(key, v, Icons.class);
					case "colours", "colors" -> {
						if (coloursSeen) {
							problem(key, "\"colours\" and \"colors\" are the same; both are read, the later one wins where they overlap");
						}
						coloursSeen = true;
						JsonObject o = object(key, v);
						if (o != null) colours(key, o, colours);
					}
					case "defaults" -> {
						JsonObject o = object(key, v);
						if (o != null) defaults(o, defaults);
					}
					default -> unknown(key, "format, name, description, extends, panel, motion, icons, colours, defaults");
				}
			}
			return new ThemeDraft(id, name, description, parent, panel, corner, rule, edge, background, padX, padY, lineGap,
					bigNumber, motion, icons, colours, defaults);
		}

		private void format(JsonElement v) {
			Integer f = number("format", v, 1, Integer.MAX_VALUE);
			if (f != null && f > FORMAT) {
				problem("format", "made for a newer DungeonKit (format " + f + ", this one reads " + FORMAT
						+ "); what this one doesn't know comes from the parent");
			}
		}

		private String text(String key, JsonElement v, int max) {
			String s = string(key, v);
			if (s == null) return null;
			s = s.strip();
			if (s.isEmpty()) {
				problem(key, "is empty; the parent's is used");
				return null;
			}
			if (s.codePointCount(0, s.length()) > max) {
				problem(key, "is longer than " + max + " letters; it is cut there");
				s = s.substring(0, s.offsetByCodePoints(0, max));
			}
			return s;
		}

		private String parent(JsonElement v) {
			String s = string("extends", v);
			if (s == null) return null;
			String p = s.strip().toLowerCase(Locale.ROOT);
			if (!ID.matcher(p).matches()) {
				problem("extends", "\"" + s + "\" isn't a theme's id; extends cryptlight");
				return null;
			}
			return p;
		}

		private void colours(String key, JsonObject o, Map<ColourRole, Integer> out) {
			for (Map.Entry<String, JsonElement> c : o.entrySet()) {
				String k = key + "." + c.getKey();
				Optional<ColourRole> role = ColourRole.byKey(c.getKey());
				if (role.isEmpty()) {
					unknown(k, "see docs/THEMES.md for the list");
					continue;
				}
				String s = string(k, c.getValue());
				if (s == null) continue;
				Integer argb = HexColour.parse(s);
				if (argb == null) {
					problem(k, "\"" + s + "\" isn't a colour (#RRGGBB or #AARRGGBB); the parent's is used");
					continue;
				}
				out.put(role.get(), argb);
			}
		}

		private void defaults(JsonObject o, Map<String, Object> out) {
			for (Map.Entry<String, JsonElement> d : o.entrySet()) {
				String k = "defaults." + d.getKey();
				if (!SETTING.matcher(d.getKey()).matches()) {
					problem(k, "isn't a setting (feature or feature.option, as /dk set names them); left out");
					continue;
				}
				JsonElement v = d.getValue();
				if (!v.isJsonPrimitive()) {
					problem(k, "needs a single value (true, a number or a word); left out");
					continue;
				}
				JsonPrimitive p = v.getAsJsonPrimitive();
				Object value;
				if (p.isBoolean()) value = p.getAsBoolean();
				else if (p.isNumber()) {
					double n = p.getAsDouble();
					value = n == Math.rint(n) && Math.abs(n) <= Integer.MAX_VALUE ? (Object) (int) n : (Object) n;
				} else value = p.getAsString();
				out.put(d.getKey(), value);
			}
		}

		private JsonObject object(String key, JsonElement v) {
			if (v.isJsonObject()) return v.getAsJsonObject();
			problem(key, "needs { ... }; the parent's is used");
			return null;
		}

		private String string(String key, JsonElement v) {
			if (v.isJsonPrimitive() && v.getAsJsonPrimitive().isString()) return v.getAsString();
			problem(key, "needs text in quotes; the parent's is used");
			return null;
		}

		private Boolean bool(String key, JsonElement v) {
			if (v.isJsonPrimitive() && v.getAsJsonPrimitive().isBoolean()) return v.getAsBoolean();
			problem(key, "needs true or false; the parent's is used");
			return null;
		}

		private Integer number(String key, JsonElement v, int min, int max) {
			if (v.isJsonPrimitive() && v.getAsJsonPrimitive().isNumber()) {
				double d = v.getAsDouble();
				if (d == Math.rint(d) && d >= min && d <= max) return (int) d;
			}
			problem(key, (max == Integer.MAX_VALUE ? "needs a whole number from " + min
					: "needs a whole number from " + min + " to " + max) + "; the parent's is used");
			return null;
		}

		private <E extends Enum<E> & Choice> E choice(String key, JsonElement v, Class<E> type) {
			String options = Arrays.stream(type.getEnumConstants()).map(Choice::key).collect(Collectors.joining(", "));
			if (v.isJsonPrimitive() && v.getAsJsonPrimitive().isString()) {
				Optional<E> e = ThemeSpec.choice(type, v.getAsString());
				if (e.isPresent()) return e.get();
			}
			problem(key, "needs one of " + options + "; the parent's is used");
			return null;
		}

		private void unknown(String key, String known) {
			problem(key, "isn't a key this version knows (" + known + "); ignored");
		}

		private void problem(String key, String message) {
			problems.add(new ThemeProblem(id, key, message));
		}
	}
}
