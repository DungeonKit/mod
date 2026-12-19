package dev.dungeonkit.core.theme;

import java.util.Collections;
import java.util.EnumMap;
import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;

/**
 * A whole theme as data (docs/DESIGN.md "Theme packs"): every token set, nothing left to a parent. Built-in themes are made in
 * {@link BuiltinThemes}, packs come from {@link ThemeFile} through {@link ThemeResolver}. Pure data: it never runs code.
 *
 * @param id          lower case, the folder's name for a pack ("cryptlight" for a built-in)
 * @param name        what the picker shows
 * @param description one sentence for the picker's tooltip, may be empty
 * @param parent      the theme it extends, {@code null} for a built-in
 * @param rule        how the line under a header is drawn
 * @param colours     every {@link ColourRole}, ARGB
 * @param defaults    settings this theme sets differently from the registered defaults ({@code feature} or {@code feature.option}
 *                    to a Boolean, Integer, Double or String as written), offered on a switch, never applied unasked
 */
public record ThemeSpec(String id, String name, String description, String parent, PanelStyle panel, Corner corner,
		Rule rule, boolean edge, Background background, int padX, int padY, int lineGap, int bigNumber, Motion motion,
		Icons icons, Map<ColourRole, Integer> colours, Map<String, Object> defaults) {

	/** Bounds for the numbers (docs/DESIGN.md "Theme packs"): beyond them a panel stops fitting its column at GUI scale 4. */
	public static final int MAX_PAD_X = 8;
	public static final int MAX_PAD_Y = 6;
	public static final int MAX_LINE_GAP = 4;
	/** The main value's size: 1 (as every other line) or 2 (Cryptlight's big number); in between blurs. */
	public static final int MIN_BIG_NUMBER = 1;
	public static final int MAX_BIG_NUMBER = 2;

	public ThemeSpec {
		Objects.requireNonNull(id);
		Objects.requireNonNull(name);
		Objects.requireNonNull(description);
		Objects.requireNonNull(panel);
		Objects.requireNonNull(corner);
		Objects.requireNonNull(rule);
		Objects.requireNonNull(background);
		Objects.requireNonNull(motion);
		Objects.requireNonNull(icons);
		EnumMap<ColourRole, Integer> all = new EnumMap<>(ColourRole.class);
		all.putAll(colours);
		for (ColourRole r : ColourRole.values()) {
			if (!all.containsKey(r)) throw new IllegalArgumentException("Theme " + id + " has no colour " + r.key());
		}
		colours = Collections.unmodifiableMap(all);
		defaults = Collections.unmodifiableMap(new LinkedHashMap<>(defaults));
	}

	public int colour(ColourRole role) {
		return colours.get(role);
	}

	/** This theme with other own defaults (a pack's after they were checked against the settings). */
	public ThemeSpec withDefaults(Map<String, Object> newDefaults) {
		return new ThemeSpec(id, name, description, parent, panel, corner, rule, edge, background, padX, padY, lineGap, bigNumber,
				motion, icons, colours, newDefaults);
	}

	/** This theme as a new pack: {@code newId} and {@code newName}, extending {@code newParent}, every value the same. */
	public ThemeSpec renamed(String newId, String newName, String newParent) {
		return new ThemeSpec(newId, newName, description, newParent, panel, corner, rule, edge, background, padX, padY, lineGap,
				bigNumber, motion, icons, colours, defaults);
	}

	/** A built-in theme, which has no parent. */
	public boolean builtIn() {
		return parent == null;
	}

	/** One of the theme's choices, as {@code theme.json} writes it: its lower-case name. */
	public interface Choice {
		String name();

		default String key() {
			return name().toLowerCase(Locale.ROOT);
		}
	}

	/** {@code SLAB}: Cryptlight's stone with lintel, sigil, flame, big number, dots and bars. {@code LINES}: Competitive's lines of text. */
	public enum PanelStyle implements Choice { SLAB, LINES }

	/** A slab's corners cut by 2 px, or square. */
	public enum Corner implements Choice { CUT, SQUARE }

	/** The 1 px line under a header: solid, or dotted (a pixel on, a pixel off: Orbit's orbit). */
	public enum Rule implements Choice { SOLID, DOTTED }

	/** Whether a lines panel stands on its surface: always, as the player's "Panel background" says, or never (text with shadow). */
	public enum Background implements Choice { ALWAYS, SWITCHABLE, NEVER }

	/** What moves on the HUD: everything (§6), only an alert's short entry, nothing. Menus go by Reduce motion in every theme. */
	public enum Motion implements Choice { FULL, ALERTS, NONE }

	/** Sigils: the built-in ones, the pack's own ({@code textures/sigils/<name>.png}, missing ones built-in), or none. */
	/** {@code SIGILS}: the built-in set; {@code ORBIT}: Orbit's (a planet, rocket, satellite and comet, starlight text); {@code PACK}: the pack's own. */
	public enum Icons implements Choice { SIGILS, ORBIT, PACK, NONE }

	/** The choice of {@code type} that {@code key} names, ignoring case and spaces at the ends. */
	static <E extends Enum<E> & Choice> Optional<E> choice(Class<E> type, String key) {
		String k = key.trim().toLowerCase(Locale.ROOT);
		for (E e : type.getEnumConstants()) {
			if (e.key().equals(k)) return Optional.of(e);
		}
		return Optional.empty();
	}
}
