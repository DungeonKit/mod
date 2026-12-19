package dev.dungeonkit.core.theme;

import dev.dungeonkit.core.config.ThemeDefaults;
import dev.dungeonkit.core.hud.HudTheme;
import dev.dungeonkit.core.theme.ThemeSpec.Background;
import dev.dungeonkit.core.theme.ThemeSpec.Corner;
import dev.dungeonkit.core.theme.ThemeSpec.Icons;
import dev.dungeonkit.core.theme.ThemeSpec.Motion;
import dev.dungeonkit.core.theme.ThemeSpec.PanelStyle;
import dev.dungeonkit.core.theme.ThemeSpec.Rule;
import java.util.EnumMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;

/**
 * The four themes that ship (docs/DESIGN.md "Themes") as {@link ThemeSpec}s, the roots every pack extends. Their colours are
 * {@code ui.Theme}'s, written out again because {@code core} can't see {@code ui}; {@code ui.Look} draws from these, and {@code ui.BuiltinThemesMatchTest} keeps them equal to {@code Theme}'s constants, which the rest of {@code ui} still uses.
 */
public final class BuiltinThemes {
	private BuiltinThemes() {}

	/** The theme a pack extends when it names none, and the one used when a chosen pack is gone or broken. */
	public static final String DEFAULT = "cryptlight";

	public static final ThemeSpec CRYPTLIGHT = new ThemeSpec("cryptlight", "Cryptlight",
			"Deepslate slabs and soul fire: sigils, big numbers and motion.", null,
			PanelStyle.SLAB, Corner.CUT, Rule.SOLID, false, Background.ALWAYS, 6, 4, 2, 2, Motion.FULL, Icons.SIGILS,
			stone(0xFFECE6D8, 0xFFADA799, 0xFF8E887B, 0xDB15171A, 0xFF4CC2B8, 0xFFECE6D8),
			ThemeDefaults.overrides(HudTheme.CRYPTLIGHT));

	/**
	 * Orbit (docs/DESIGN.md "Themes" → "Orbit, the space theme"): Cryptlight's layout and motion in ink
	 * navy and starlight, square corners and a dotted header rule.
	 */
	public static final ThemeSpec ORBIT = new ThemeSpec("orbit", "Orbit",
			"Ink navy and starlight: square plates, a dotted orbit under each title, sigils and big numbers.", null,
			PanelStyle.SLAB, Corner.SQUARE, Rule.DOTTED, false, Background.ALWAYS, 6, 4, 2, 2, Motion.FULL,
			Icons.ORBIT, colours(0xFFE6EBF5, 0xFFA7B0C4, 0xFF848DA3, 0xDB0F1422, 0xFFA9BCFF, 0xFFE6EBF5, Material.ORBIT),
			ThemeDefaults.overrides(HudTheme.ORBIT));

	public static final ThemeSpec VIGIL = new ThemeSpec("vigil", "Vigil",
			"Flat panels with an accent edge: a slim header, big numbers and aligned rows.", null,
			PanelStyle.SLAB, Corner.SQUARE, Rule.SOLID, true, Background.ALWAYS, 6, 4, 2, 2, Motion.ALERTS, Icons.SIGILS,
			stone(0xFFFFFFFF, 0xFFC8CCD2, 0xFF9AA0A8, 0xCC000000, 0xFFFFFFFF, 0xFF4CC2B8),
			ThemeDefaults.overrides(HudTheme.VIGIL));

	public static final ThemeSpec COMPETITIVE = new ThemeSpec("competitive", "Competitive",
			"Plain lines of text, nothing that moves: the information and nothing else.", null,
			PanelStyle.LINES, Corner.SQUARE, Rule.SOLID, false, Background.SWITCHABLE, 3, 2, 0, 1, Motion.NONE,
			Icons.NONE, stone(0xFFFFFFFF, 0xFFC8CCD2, 0xFF9AA0A8, 0xCC000000, 0xFFFFFFFF, 0xFFC8CCD2),
			ThemeDefaults.overrides(HudTheme.COMPETITIVE));

	/** In the picker's order: from the most decorated to the plainest. */
	public static final List<ThemeSpec> ALL = List.of(CRYPTLIGHT, ORBIT, VIGIL, COMPETITIVE);

	/** The built-in theme {@code theme} names. */
	public static ThemeSpec of(HudTheme theme) {
		return switch (theme) {
			case CRYPTLIGHT -> CRYPTLIGHT;
			case ORBIT -> ORBIT;
			case VIGIL -> VIGIL;
			case COMPETITIVE -> COMPETITIVE;
		};
	}

	/** The built-in {@code spec} is, or empty for a pack. */
	public static Optional<HudTheme> hudTheme(ThemeSpec spec) {
		for (HudTheme t : HudTheme.values()) if (of(t) == spec) return Optional.of(t);
		return Optional.empty();
	}

	/** The built-in theme with {@code id}, ignoring case. */
	public static Optional<ThemeSpec> byId(String id) {
		String k = id.toLowerCase(Locale.ROOT);
		return ALL.stream().filter(t -> t.id().equals(k)).findFirst();
	}

	/**
	 * What a theme's menus and edges are made of: Cryptlight's deepslate and soul fire (Vigil and Competitive share it), or Orbit's
	 * ink navy and starlight. States, gold and classes are the same in every material.
	 */
	private record Material(int raised, int inset, int border, int borderHover, int shade, int accent, int accentDeep) {
		static final Material DEEPSLATE = new Material(0xF21C1E22, 0xDB15171A, 0xFF3A3D44, 0xFF8E887B, 0xCC08090B, 0xFF4CC2B8,
				0xFF1F7A73);
		static final Material ORBIT = new Material(0xF2161C2E, 0xDB0F1422, 0xFF2C3552, 0xFF848DA3, 0xCC05070E, 0xFFA9BCFF,
				0xFF3E4C80);
	}

	/** Deepslate with what differs between Cryptlight, Vigil and Competitive. */
	private static Map<ColourRole, Integer> stone(int primary, int secondary, int muted, int surface, int accentText, int title) {
		return colours(primary, secondary, muted, surface, accentText, title, Material.DEEPSLATE);
	}

	/** Every colour of a built-in: its texts, surface and title on {@code m}, and the states, gold and classes all share. */
	private static Map<ColourRole, Integer> colours(int primary, int secondary, int muted, int surface, int accentText, int title,
			Material m) {
		Map<ColourRole, Integer> c = new EnumMap<>(ColourRole.class);
		c.put(ColourRole.SURFACE, surface);
		c.put(ColourRole.RAISED, m.raised());
		c.put(ColourRole.INSET, m.inset());
		c.put(ColourRole.BORDER, m.border());
		c.put(ColourRole.BORDER_HOVER, m.borderHover());
		c.put(ColourRole.EDGE_LIT, 0x00000000); // drawn nowhere; kept so old packs parse
		c.put(ColourRole.SHADE, m.shade());
		c.put(ColourRole.ACCENT, m.accent());
		c.put(ColourRole.ACCENT_DEEP, m.accentDeep());
		c.put(ColourRole.ACCENT_TEXT, accentText);
		c.put(ColourRole.GOLD, 0xFFFFD54A);
		c.put(ColourRole.GOLD_DEEP, 0xFFA8681A);
		c.put(ColourRole.TEXT_PRIMARY, primary);
		c.put(ColourRole.TEXT_SECONDARY, secondary);
		c.put(ColourRole.TEXT_MUTED, muted);
		c.put(ColourRole.TITLE, title);
		c.put(ColourRole.SUCCESS, 0xFF3FB950);
		c.put(ColourRole.WARNING, 0xFFE3B341);
		c.put(ColourRole.DANGER, 0xFFF85149);
		c.put(ColourRole.INFO, 0xFF58A6FF);
		c.put(ColourRole.SUCCESS_COLOURBLIND, 0xFF58A6FF);
		c.put(ColourRole.DANGER_COLOURBLIND, 0xFFFF9F43);
		c.put(ColourRole.HEALER, 0xFFFF7AB6);
		c.put(ColourRole.MAGE, 0xFF4FC3F7);
		c.put(ColourRole.BERSERK, 0xFFFF7A45);
		c.put(ColourRole.ARCHER, 0xFFFFC857);
		c.put(ColourRole.TANK, 0xFF7BD88F);
		c.put(ColourRole.TRACK, 0x1AFFFFFF);
		c.put(ColourRole.SCRIM, 0x80000000);
		c.put(ColourRole.CHAT_PREFIX, m.accent());
		return c;
	}
}
