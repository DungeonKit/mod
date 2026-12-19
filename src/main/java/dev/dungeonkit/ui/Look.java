package dev.dungeonkit.ui;

import dev.dungeonkit.core.alerts.Subtitle;
import dev.dungeonkit.core.config.Config;
import dev.dungeonkit.core.hud.HudTheme;
import dev.dungeonkit.core.theme.BuiltinThemes;
import dev.dungeonkit.core.theme.ColourRole;
import dev.dungeonkit.core.theme.ThemeRegistry;
import dev.dungeonkit.core.theme.ThemeSpec;
import dev.dungeonkit.core.theme.ThemeSpec.Background;
import dev.dungeonkit.core.theme.ThemeSpec.Motion;
import dev.dungeonkit.core.theme.ThemeSpec.PanelStyle;
import java.util.Objects;
import java.util.function.BooleanSupplier;
import java.util.function.Supplier;

/**
 * How the HUD is drawn right now: a theme ({@link ThemeSpec}, docs/DESIGN.md "Theme packs") with what the player's "Panel
 * background" makes of it. Only the components in {@code ui} ask for it; a feature says what there is to show and never knows
 * the theme. Every answer comes from the spec, so a pack draws like a built-in.
 *
 * <p>Read live like {@link UiPrefs}, so a change applies on the next frame. It is one for the whole HUD and not handed to each
 * panel, because a panel that was forgotten would keep the old theme. Render thread only.
 *
 * <p>Looks are compared by identity ({@code Panel} lays out again when its look is another one): the four built-in looks are
 * constants, and {@link #of(ThemeSpec, boolean)} gives the same object for the same spec and switch as long as that spec is in use.
 */
public final class Look {
	public static final Look CRYPTLIGHT = new Look(BuiltinThemes.CRYPTLIGHT, true, "CRYPTLIGHT");
	/** Cryptlight's layout in ink navy and starlight, square, with a dotted header rule (docs/DESIGN.md "Themes", Orbit). */
	public static final Look ORBIT = new Look(BuiltinThemes.ORBIT, true, "ORBIT");
	/** Competitive's lines on its rectangle, with a slim accent edge and the title in the accent (docs/DESIGN.md "Themes", Vigil). */
	public static final Look VIGIL = new Look(BuiltinThemes.VIGIL, true, "VIGIL");
	public static final Look COMPETITIVE = new Look(BuiltinThemes.COMPETITIVE, true, "COMPETITIVE");
	/** Competitive with "Panel background" off: nothing but the text, with the game's shadow. */
	public static final Look COMPETITIVE_BARE = new Look(BuiltinThemes.COMPETITIVE, false, "COMPETITIVE_BARE");

	private static Supplier<Look> source = () -> CRYPTLIGHT;
	/** The player's "Colourblind mode", for the one blue that is info or colourblind success ({@link #state}). */
	private static BooleanSupplier colourblind = () -> false;
	/** The last pack's two looks (background on, off), so that a pack drawn every frame is one object. */
	/** A pack's looks by spec (identity), so asking every frame makes nothing new; emptied when a reload left too many. */
	private static final java.util.Map<ThemeSpec, Look> PACKS_ON = new java.util.IdentityHashMap<>();
	private static final java.util.Map<ThemeSpec, Look> PACKS_OFF = new java.util.IdentityHashMap<>();
	private static final int MOST_KEPT = 32;

	private final ThemeSpec spec;
	private final boolean background;
	private final String name;

	private Look(ThemeSpec spec, boolean switchOn, String name) {
		this.spec = Objects.requireNonNull(spec);
		this.background = switch (spec.background()) {
			case ALWAYS -> true;
			case NEVER -> false;
			case SWITCHABLE -> switchOn;
		};
		this.name = name;
	}

	public static Look current() {
		return source.get();
	}

	/** From now on the look is what {@code config} says. */
	public static void follow(Config config) {
		source = () -> of(ThemeRegistry.installed().byId(config.global().themeId(Config.THEME)),
				config.global().bool(Config.PANEL_BACKGROUND));
		colourblind = () -> config.global().bool(Config.COLOURBLIND);
	}

	/** Whether {@link #state} reads the blue as colourblind success, for tests; whoever sets it puts {@code () -> false} back. */
	public static void colourblind(BooleanSupplier on) {
		colourblind = Objects.requireNonNull(on);
	}

	/** A fixed look, for tests; whoever sets one puts {@link #CRYPTLIGHT} back. */
	public static void use(Look look) {
		source = () -> look;
	}

	/** What {@code theme} looks like with "Panel background" on or off, also if it isn't the chosen one. */
	public static Look of(HudTheme theme, boolean background) {
		return of(BuiltinThemes.of(theme), background);
	}

	/**
	 * What {@code spec} looks like with "Panel background" on or off. A built-in gives its constant; a pack the same object for
	 * the same spec each call (the picker shows several packs at once), so asking every frame makes nothing new.
	 */
	public static synchronized Look of(ThemeSpec spec, boolean background) {
		if (spec == BuiltinThemes.CRYPTLIGHT) return CRYPTLIGHT;
		if (spec == BuiltinThemes.ORBIT) return ORBIT;
		if (spec == BuiltinThemes.VIGIL) return VIGIL;
		if (spec == BuiltinThemes.COMPETITIVE) return background ? COMPETITIVE : COMPETITIVE_BARE;
		boolean on = background || spec.background() != Background.SWITCHABLE;
		java.util.Map<ThemeSpec, Look> kept = on ? PACKS_ON : PACKS_OFF;
		Look look = kept.get(spec);
		if (look != null) return look;
		if (kept.size() >= MOST_KEPT) kept.clear();
		look = new Look(spec, on, spec.id());
		kept.put(spec, look);
		return look;
	}

	/** The theme this look draws. */
	public ThemeSpec spec() {
		return spec;
	}

	/** The built-in look's constant name, a pack's id; for messages and test names. */
	public String name() {
		return name;
	}

	@Override
	public String toString() {
		return name;
	}

	/** The theme's colour for {@code role}. */
	public int colour(ColourRole role) {
		return spec.colour(role);
	}

	/** What a panel, toast and world label stand on: the slab in Cryptlight, the flat rectangle in a lines theme. */
	public int surface() {
		return spec.colour(ColourRole.SURFACE);
	}

	/** Lines of text ({@link PlainLayout}) instead of a slab with header, sigil, big number, dots and bars. */
	public boolean plain() {
		return spec.panel() == PanelStyle.LINES;
	}

	/** Whether a plain panel's text stands on its {@link #surface}; without it the text has a shadow. */
	public boolean background() {
		return background;
	}

	/**
	 * A 1 px edge down the left of a panel or toast in its colour, and a panel's title in the accent (gold once earned): Vigil's
	 * mark, on a slab ({@link #flat}) or on plain lines (a pack's).
	 */
	public boolean edge() {
		return spec.edge();
	}

	/**
	 * Vigil: the slab's layout (header with sigil and title, big number, label left and value right) drawn flat: the
	 * surface without border, the {@link #edge} down the left, the header rule, flat bars, toasts and world labels on the
	 * flat plate.
	 */
	public boolean flat() {
		return !plain() && spec.edge();
	}

	/**
	 * The colour of a plain panel's title: the theme's {@link ColourRole#TITLE}, gold once earned where the title has the
	 * {@link #edge} (in Competitive it is a label's grey and stays so).
	 */
	public int title(boolean gold) {
		return gold && edge() ? spec.colour(ColourRole.GOLD) : spec.colour(ColourRole.TITLE);
	}

	/** Whether anything on the HUD moves; the menus go by {@link UiPrefs#reduceMotion} alone. */
	public boolean motion() {
		return spec.motion() == Motion.FULL;
	}

	/**
	 * Whether an alert has Vigil's entry (a 2 px slide and a 120 ms fade-in, {@link Alerts#dropAt}), without a fade-out: the one thing
	 * that moves in that theme. Not {@link #motion}, or its panels would start easing, too.
	 */
	public boolean alertEntry() {
		return spec.motion() == Motion.ALERTS;
	}

	/**
	 * What a feature's text colour is in this look: the three text tokens and the accent are names of roles here
	 * ({@code textPrimary}, {@code textSecondary}, {@code textMuted}, {@code accentText}), and so is every colour that means
	 * something ({@link #state}). In a lines theme the accent is white, because it is the brand there and means nothing.
	 */
	public int text(int argb) {
		return switch (argb) {
			case Theme.TEXT_PRIMARY -> spec.colour(ColourRole.TEXT_PRIMARY);
			case Theme.ACCENT -> spec.colour(ColourRole.ACCENT_TEXT);
			case Theme.TEXT_SECONDARY -> spec.colour(ColourRole.TEXT_SECONDARY);
			case Theme.TEXT_MUTED -> spec.colour(ColourRole.TEXT_MUTED);
			default -> state(argb);
		};
	}

	/**
	 * What an edge, bar, dot or the colour of an alert or toast is in this look: {@link Theme#ACCENT} and
	 * {@link Theme#ACCENT_DEEP} are the theme's {@code accent} and {@code accentDeep} (never the text accent), everything
	 * else as {@link #state}.
	 */
	public int paint(int argb) {
		return switch (argb) {
			case Theme.ACCENT -> spec.colour(ColourRole.ACCENT);
			case Theme.ACCENT_DEEP -> spec.colour(ColourRole.ACCENT_DEEP);
			default -> state(argb);
		};
	}

	/**
	 * The theme's colour for a token that means something (docs/DESIGN.md "Theme packs" step 4): success, warning, danger, info,
	 * the colourblind danger, gold and its foot, the five classes and the track; anything else stays. Features hand these
	 * tokens to the components as plain ARGB, so they are mapped here, at draw time. The one blue is both {@link Theme#INFO}
	 * and {@link Theme#SUCCESS_CB}: with "Colourblind mode" on it is the theme's {@code successColourblind} (good must read
	 * as good there), otherwise its {@code info}. Built-ins give every token back unchanged.
	 */
	public int state(int argb) {
		return switch (argb) {
			case Theme.SUCCESS -> spec.colour(ColourRole.SUCCESS);
			case Theme.WARNING -> spec.colour(ColourRole.WARNING);
			case Theme.DANGER -> spec.colour(ColourRole.DANGER);
			case Theme.INFO -> spec.colour(colourblind.getAsBoolean() ? ColourRole.SUCCESS_COLOURBLIND : ColourRole.INFO);
			case Theme.DANGER_CB -> spec.colour(ColourRole.DANGER_COLOURBLIND);
			case Theme.GOLD -> spec.colour(ColourRole.GOLD);
			case Theme.GOLD_DEEP -> spec.colour(ColourRole.GOLD_DEEP);
			case Theme.CLASS_HEALER -> spec.colour(ColourRole.HEALER);
			case Theme.CLASS_MAGE -> spec.colour(ColourRole.MAGE);
			case Theme.CLASS_BERSERK -> spec.colour(ColourRole.BERSERK);
			case Theme.CLASS_ARCHER -> spec.colour(ColourRole.ARCHER);
			case Theme.CLASS_TANK -> spec.colour(ColourRole.TANK);
			default -> argb == Theme.TRACK ? spec.colour(ColourRole.TRACK) : argb;
		};
	}

	/** The 1 px line under a header on this look's slabs ({@link Theme#rule}, or {@link Theme#dottedRule} where it is {@link #dotted}). */
	public int rule() {
		return dotted() ? Theme.dottedRule(spec.colour(ColourRole.BORDER), spec.colour(ColourRole.BORDER_HOVER))
				: Theme.rule(spec.colour(ColourRole.BORDER), spec.colour(ColourRole.RAISED));
	}

	/** Whether the line under a header is dotted, a pixel on and a pixel off (Orbit's orbit), instead of solid. */
	public boolean dotted() {
		return spec.rule() == ThemeSpec.Rule.DOTTED;
	}

	/**
	 * Whether the settings screen's and the ClickGUI's backdrop has {@link Starfield}'s stars: Orbit, and a pack that extends it.
	 * Never the HUD.
	 */
	public boolean stars() {
		return "orbit".equals(spec.id()) || "orbit".equals(spec.parent());
	}

	/** Whether a slab's corners are square (Orbit) instead of cut by 1 px like the game's tooltip (Cryptlight). */
	public boolean square() {
		return spec.corner() == ThemeSpec.Corner.SQUARE;
	}

	/**
	 * A colour inside one of the mod's chat lines: the accent and every state, class and gold token are the theme's
	 * ({@link #paint}: chat stands on the game's own dark background, so the accent is the fill colour, not a lines theme's
	 * white {@code accentText}); the four text tokens stay Cryptlight's, as in the menus (docs/DESIGN.md "Theme packs" step 4).
	 * Built-ins give every token back unchanged.
	 */
	public int chat(int argb) {
		return paint(argb);
	}

	/** {@link #text} for a label in the world: there {@link Theme#ACCENT} is never the brand but the first {@link Theme#series}. */
	public int label(int argb) {
		return argb == Theme.ACCENT ? argb : text(argb);
	}

	/** {@link #label} of a see-through colour (a box's fill, a slot's): the opaque token mapped, its own alpha kept. */
	public int labelTint(int argb) {
		return (argb & 0xFF000000) | Theme.rgb(label(argb | 0xFF000000));
	}

	/** What an alert's small line reads, {@code null} for none: a plain look leaves out one that only explains the title. */
	public String subtitle(Subtitle subtitle) {
		return subtitle == null || plain() && subtitle.explains() ? null : subtitle.text();
	}
}
