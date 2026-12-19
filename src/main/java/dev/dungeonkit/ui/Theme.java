package dev.dungeonkit.ui;

import dev.dungeonkit.core.model.DungeonClass;
import java.util.Locale;

/**
 * Design tokens from docs/DESIGN.md ("Identity", "Colour", "Type and spacing"). Every colour and spacing value a feature uses comes from here. Colours are ARGB.
 * Pure Java (no Minecraft imports) so the mappings are unit-tested.
 */
public final class Theme {
	private Theme() {}

	// Deepslate (docs/DESIGN.md "Identity": Cryptlight, deepslate and soul fire)
	public static final int BG_PANEL = argb(0.86f, 0x15171A);
	public static final int BG_RAISED = argb(0.95f, 0x1C1E22);
	/** The one 1 px edge of every slab: opaque, nothing lit above it or shaded below it. */
	public static final int BORDER = 0xFF3A3D44;
	/** The 1 px line under a header: halfway from the border to the raised surface ({@link #rule}). */
	public static final int RULE = rule(BORDER, BG_RAISED);
	/** The outline of sigils and the shadow of big numbers. */
	public static final int SHADE = argb(0.80f, 0x08090B);

	// Soul fire
	/** On, chosen, focus, progress. Nothing else (docs/DESIGN.md "Identity"). */
	public static final int ACCENT = 0xFF4CC2B8;
	/** The fill of a switch that is on, a slider's groove up to its knob. */
	public static final int ACCENT_DEEP = 0xFF1F7A73;
	/** Earned, and only that: a personal best, S+, a finished room. The only warm colour in the chrome. */
	public static final int GOLD = 0xFFFFD54A;
	public static final int GOLD_DEEP = 0xFFA8681A;
	/** The one wash: under the mouse, the accent at 11%. */
	public static final float HOVER_ALPHA = 0.11f;

	// Text: bone
	public static final int TEXT_PRIMARY = 0xFFECE6D8;
	public static final int TEXT_SECONDARY = 0xFFADA799;
	public static final int TEXT_MUTED = 0xFF8E887B;

	// Competitive (docs/DESIGN.md "Themes"): what a plain panel stands on, and its whites
	public static final int PLAIN_BG = argb(0.80f, 0x000000);
	public static final int PLAIN_PRIMARY = 0xFFFFFFFF;
	public static final int PLAIN_SECONDARY = 0xFFC8CCD2;
	public static final int PLAIN_MUTED = 0xFF9AA0A8;

	// Orbit (docs/DESIGN.md "Themes" → "Orbit, the space theme"): ink navy and starlight, Cryptlight's layout
	public static final int ORBIT_BG = argb(0.86f, 0x0F1422);
	public static final int ORBIT_RAISED = argb(0.95f, 0x161C2E);
	public static final int ORBIT_BORDER = 0xFF2C3552;
	public static final int ORBIT_SHADE = argb(0.80f, 0x05070E);
	/** Starlight: lighter and greyer than {@link #INFO} and the Mage's blue, and never violet. */
	public static final int ORBIT_ACCENT = 0xFFA9BCFF;
	public static final int ORBIT_ACCENT_DEEP = 0xFF3E4C80;
	public static final int ORBIT_PRIMARY = 0xFFE6EBF5;
	public static final int ORBIT_SECONDARY = 0xFFA7B0C4;
	public static final int ORBIT_MUTED = 0xFF848DA3;
	/** Orbit's dotted header rule ({@link #dottedRule}). */
	public static final int ORBIT_RULE = dottedRule(ORBIT_BORDER, ORBIT_MUTED);

	// Semantic
	public static final int SUCCESS = 0xFF3FB950;
	public static final int WARNING = 0xFFE3B341;
	public static final int DANGER = 0xFFF85149;
	public static final int INFO = 0xFF58A6FF;

	// Colourblind swaps (docs/DESIGN.md "Colour"): success → blue, danger → orange, plus a glyph so meaning never rides on colour.
	public static final int SUCCESS_CB = 0xFF58A6FF;
	public static final int DANGER_CB = 0xFFFF9F43;
	public static final String GLYPH_GOOD = "▲";
	public static final String GLYPH_BAD = "▼";

	// Class colours
	public static final int CLASS_HEALER = 0xFFFF7AB6;
	public static final int CLASS_MAGE = 0xFF4FC3F7;
	public static final int CLASS_BERSERK = 0xFFFF7A45;
	public static final int CLASS_ARCHER = 0xFFFFC857;
	public static final int CLASS_TANK = 0xFF7BD88F;

	// The M7 dragons, by the game's colours for them (red, orange, green, blue, purple); the purple lightened to read on a panel.
	private static final int[] DRAGONS = {0xFFFF5555, 0xFFFFAA00, 0xFF55FF55, 0xFF55FFFF, 0xFFC77DFF};

	/** Dragon {@code i} in the order Power, Flame, Apex, Ice, Soul: the dot of its row. */
	public static int dragon(int i) {
		return DRAGONS[i];
	}

	// Score tiers
	public static final int TIER_S_PLUS = GOLD;
	public static final int TIER_S = TEXT_PRIMARY;
	public static final int TIER_A = INFO;
	public static final int TIER_B = SUCCESS;
	public static final int TIER_LOW = TEXT_SECONDARY;

	/**
	 * Series colours, for things that only need telling apart (puzzle pairs 1, 2, 3, ...): existing tokens that are
	 * not success/danger, so they never read as right/wrong. Meaning never rests on them alone: pair with a number.
	 */
	private static final int[] SERIES = {ACCENT, WARNING, CLASS_HEALER, INFO, CLASS_BERSERK, CLASS_TANK};

	// Component fills
	/** Track of the scrollbar and of progress bars, and slots of a preview: white @ 10%. */
	public static final int TRACK = argb(0.10f, 0xFFFFFF);
	/** Pill / badge background alpha: the pill's colour at 20%. */
	public static final float TINT_ALPHA = 0.20f;
	/** World highlight fill alpha (the outline is full colour). */
	public static final float HIGHLIGHT_FILL_ALPHA = 0.12f;
	/** Scrim behind the HUD editor and the config screen: black @ 50%. */
	public static final int SCRIM = argb(0.50f, 0x000000);
	/** The HUD editor's grid: the stone's edge colour, faint, so that a guide stands out from it. */
	public static final int GRID_LINE = argb(0.22f, BORDER);
	/**
	 * Button fill, on every screen: one step darker than the raised surface it sits on ({@link #BG_PANEL}), so a
	 * button stands out whether it is on a window, a card or the scrim. Border {@link #BORDER}, or
	 * {@link #ACCENT} with the {@link #hover} wash while hovered. The confirming button ("Done") has its label in accent.
	 */
	public static final int BUTTON_FILL = BG_PANEL;
	/** Hovered card or field outline (docs/DESIGN.md "Controls" feedback). */
	public static final int BORDER_HOVER = TEXT_MUTED;

	/** Stands for the world behind the two samples of the theme picker: light enough to show a plain panel's background on it. */
	public static final int SAMPLE_WORLD = 0xFF3A3D45;

	// Type and spacing
	public static final int LINE_HEIGHT = 10;
	public static final int PAD_X = 6;
	public static final int PAD_Y = 4;
	public static final int ROW_GAP = 2;
	public static final int SECTION_GAP = 6;

	/** Minimum space between a row's label and its right-aligned value, and between a header title and status. */
	public static final int LABEL_GAP = 8;
	/** Space between a row's note (e.g. a PB delta) and its value. */
	public static final int NOTE_GAP = 4;
	/** Size of a sigil. */
	public static final int SIGIL = 16;
	/** Space left and right of a sigil beside text (editor list, settings sidebar, toasts). */
	public static final int SIGIL_GAP = 4;
	/** Height of a panel's header, from the slab's top edge down to the seam below it. */
	public static final int LINTEL_HEIGHT = 14;
	/** Room for a big number and its shadow: one line at {@link #DISPLAY_SCALE}. */
	public static final int HERO_HEIGHT = 18;
	/** Width of the edge that says "on" or "earned" (docs/DESIGN.md "Identity"): a card, module or button that is on, a gold panel. */
	public static final int ACCENT_BAR = 2;
	/** Horizontal padding inside a pill. */
	public static final int PILL_PAD_X = 3;
	/** Class-colour dot before a row label: size, and the gap after it. */
	public static final int DOT = 4;
	public static final int DOT_GAP = 3;
	/** Height of a progress bar. */
	public static final int BAR_HEIGHT = 3;
	/** Gap between the mouse pointer and a tooltip plate. */
	public static final int TOOLTIP_OFFSET = 8;
	/** Display text size (big alerts). */
	public static final float DISPLAY_SCALE = 2.0f;
	/** Shown for a value that isn't known yet (docs/DESIGN.md "Preview"), in {@link #TEXT_MUTED}. */
	public static final String UNKNOWN = "—";

	// Motion (docs/DESIGN.md "Motion"), milliseconds. What appears fades and slides at most MOTION_SLIDE px, ease-out; nothing overshoots.
	/** Appear: the fade-in of an alert or toast, and the close of a screen. */
	public static final int MOTION_ENTER_MS = 120;
	/** Value changes: count-up, switches, eased heights of panels. */
	public static final int MOTION_MOVE_MS = 200;
	/** Disappear: alert/toast fade-out. */
	public static final int MOTION_EXIT_MS = 250;
	/** A screen opening: fade and a {@link #MOTION_SLIDE} px rise. */
	public static final int MOTION_OPEN_MS = 160;
	/** The most anything slides while it fades in (a screen, an alert, a toast), in px. Never past its place. */
	public static final int MOTION_SLIDE = 2;

	/** Chat prefix shown before every DungeonKit message, drawn in {@link #ACCENT}. */
	public static final String CHAT_PREFIX = "[DK]";

	/** Opaque RGB part of an ARGB colour, for APIs that take 0xRRGGBB. */
	public static int rgb(int argb) {
		return argb & 0xFFFFFF;
	}

	/** {@code rgb} with the given alpha (0–1, clamped, rounded to the nearest of 0–255). */
	public static int argb(float alpha, int rgb) {
		int a = Math.round(Math.clamp(alpha, 0f, 1f) * 255);
		return (a << 24) | (rgb & 0xFFFFFF);
	}

	/** {@code argb} with its own alpha multiplied by {@code factor} (0–1, clamped): for fading an element in or out. */
	public static int fade(int argb, float factor) {
		float f = Math.clamp(factor, 0f, 1f);
		int a = Math.round((argb >>> 24) * f);
		return (a << 24) | (argb & 0xFFFFFF);
	}

	/**
	 * Straight blend from {@code from} to {@code to} per ARGB channel, {@code t} 0..1 (clamped), rounded: for colours
	 * that ease between two tokens (a hover outline fading in).
	 */
	public static int mix(int from, int to, float t) {
		float f = Math.clamp(t, 0f, 1f);
		int out = 0;
		for (int shift = 0; shift <= 24; shift += 8) {
			int a = (from >>> shift) & 0xFF;
			int b = (to >>> shift) & 0xFF;
			out |= Math.round(a + (b - a) * f) << shift;
		}
		return out;
	}

	/** One ARGB colour that looks like {@code top} drawn over {@code bottom}, for parts that have to be a single fill. */
	public static int over(int top, int bottom) {
		float a = (top >>> 24) / 255f, b = (bottom >>> 24) / 255f * (1 - a), sum = a + b;
		if (sum <= 0f) return 0;
		return argb(sum, mix(bottom, top, a / sum));
	}

	/** The line under a header on a slab with {@code border} on {@code raised}: halfway between the two, opaque. */
	public static int rule(int border, int raised) {
		return 0xFF000000 | rgb(mix(border, raised, 0.5f));
	}

	/**
	 * A dotted header rule (Orbit's orbit): three eighths of the way from {@code border} to {@code borderHover}, opaque. Half its
	 * pixels are missing, so it is lighter than a solid {@link #rule} to part a header as clearly.
	 */
	public static int dottedRule(int border, int borderHover) {
		return 0xFF000000 | rgb(mix(border, borderHover, 0.375f));
	}

	/** The hover wash in {@code accent} ({@link #HOVER_ALPHA}). */
	public static int hover(int accent) {
		return argb(HOVER_ALPHA, accent);
	}

	/** The colour at {@link #TINT_ALPHA}, for pill backgrounds. */
	public static int tint(int argb) {
		return argb(TINT_ALPHA, argb);
	}

	/** {@link #SUCCESS}, or its colourblind swap. */
	public static int success(boolean colourblind) {
		return colourblind ? SUCCESS_CB : SUCCESS;
	}

	/** {@link #DANGER}, or its colourblind swap. */
	public static int danger(boolean colourblind) {
		return colourblind ? DANGER_CB : DANGER;
	}

	/** Good/bad colour for a comparison (ahead of PB, correct answer, ...). */
	public static int verdict(boolean good, boolean colourblind) {
		return good ? success(colourblind) : danger(colourblind);
	}

	/** Up to this far behind a best is a warning, farther is danger. */
	private static final long DELTA_WARN_MS = 5_000;

	/**
	 * Colour of a time against the best: success at or ahead of it, then warning, then danger. Judged on the tenth that is
	 * shown, so a delta that reads {@code 0.0} is never coloured as behind.
	 */
	public static int delta(long deltaMs, boolean colourblind) {
		if (deltaMs < 50) return success(colourblind);
		return deltaMs < DELTA_WARN_MS + 50 ? WARNING : danger(colourblind);
	}

	/**
	 * What goes before a good/bad value or note, everywhere: the glyph and one space ("▲ 5", "▼ +3.4") in colourblind
	 * mode, nothing otherwise. Constant strings, so building a value allocates no extra prefix.
	 */
	public static String verdictPrefix(boolean good, boolean colourblind) {
		if (!colourblind) return "";
		return good ? GLYPH_GOOD_PREFIX : GLYPH_BAD_PREFIX;
	}

	private static final String GLYPH_GOOD_PREFIX = GLYPH_GOOD + " ";
	private static final String GLYPH_BAD_PREFIX = GLYPH_BAD + " ";

	/** Class colour (docs/DESIGN.md "Colour"); {@link #TEXT_MUTED} when the class is unknown. */
	public static int classColour(DungeonClass c) {
		if (c == null) return TEXT_MUTED;
		return switch (c) {
			case HEALER -> CLASS_HEALER;
			case MAGE -> CLASS_MAGE;
			case BERSERK -> CLASS_BERSERK;
			case ARCHER -> CLASS_ARCHER;
			case TANK -> CLASS_TANK;
		};
	}

	/** Colour of series item {@code n} (1-based), repeating after {@link #seriesSize()}. */
	public static int series(int n) {
		return SERIES[Math.floorMod(n - 1, SERIES.length)];
	}

	public static int seriesSize() {
		return SERIES.length;
	}

	/** Score-tier colour for a rank as Hypixel prints it ("S+", "S", "A", ...); {@link #TEXT_MUTED} if unknown. */
	public static int tierColour(String rank) {
		if (rank == null) return TEXT_MUTED;
		return switch (rank.strip().toUpperCase(Locale.ROOT)) {
			case "S+" -> TIER_S_PLUS;
			case "S" -> TIER_S;
			case "A" -> TIER_A;
			case "B" -> TIER_B;
			case "C", "D" -> TIER_LOW;
			default -> TEXT_MUTED;
		};
	}
}
