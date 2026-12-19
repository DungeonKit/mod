package dev.dungeonkit.ui;

import dev.dungeonkit.core.theme.ColourRole;
import dev.dungeonkit.core.theme.ThemeSpec;

/**
 * The colours of the menus (settings screen, ClickGUI, HUD editor, tooltips) in a theme (docs/DESIGN.md "Theme packs" step 4), by
 * role, with what is worked out from them (the hover wash is the accent at 11%, the header rule halfway from the border to the
 * raised surface). Every built-in gives exactly the {@link Theme} constants ({@code MenuColoursTest}); a pack changes them with
 * {@code raised}, {@code inset}, {@code border}, {@code borderHover}, {@code shade}, {@code scrim}, {@code accent} and
 * {@code accentDeep}. Text in the menus is the theme's text roles where the menus stand on a material of the theme's own
 * (its {@code raised} isn't Cryptlight's stone: Orbit, a pack that recolours {@code raised}); on Cryptlight's stone it stays
 * Cryptlight's bone, whatever the theme's HUD text is (Vigil and Competitive have white HUD text and stone menus).
 *
 * @param raised      windows, the editor's bars, tooltips, ClickGUI panels
 * @param inset       text boxes, buttons, grooves, cards, a switch that is off
 * @param border      a slab's one edge
 * @param borderHover a control's edge under the mouse
 * @param rule        the 1 px line under a header ({@link Theme#rule})
 * @param shade       the outline of sigils, the slider's knob edge
 * @param scrim       behind the settings screen and the editor
 * @param accent      on, chosen, focus: the 2 px edge, selection, brackets, guides
 * @param accentDeep  a switch that is on, a slider's groove up to its knob
 * @param accentTint  the accent at {@link Theme#TINT_ALPHA}: a guide's halo
 * @param hover       the one wash, under the mouse ({@link Theme#hover})
 * @param gridLine    the HUD editor's grid: the border at 22%
 * @param dotted      whether {@code rule} is drawn dotted (Orbit), a pixel on and a pixel off
 * @param square      whether slabs have square corners (Orbit) instead of Cryptlight's cut ones
 * @param textPrimary   names, values, what is chosen or under the mouse
 * @param textSecondary labels, descriptions, hints
 * @param textMuted     what is off, empty or a placeholder
 */
public record MenuColours(int raised, int inset, int border, int borderHover, int rule, int shade, int scrim, int accent,
		int accentDeep, int accentTint, int hover, int gridLine, boolean dotted, boolean square, int textPrimary, int textSecondary,
		int textMuted) {

	private static ThemeSpec lastSpec;
	private static MenuColours last;

	/** The menus in {@code spec}. */
	public static MenuColours of(ThemeSpec spec) {
		int accent = spec.colour(ColourRole.ACCENT);
		int border = spec.colour(ColourRole.BORDER);
		int raised = spec.colour(ColourRole.RAISED);
		int borderHover = spec.colour(ColourRole.BORDER_HOVER);
		boolean dotted = spec.rule() == ThemeSpec.Rule.DOTTED;
		boolean own = raised != Theme.BG_RAISED;
		return new MenuColours(raised, spec.colour(ColourRole.INSET), border, borderHover,
				dotted ? Theme.dottedRule(border, borderHover) : Theme.rule(border, raised), spec.colour(ColourRole.SHADE),
				spec.colour(ColourRole.SCRIM), accent, spec.colour(ColourRole.ACCENT_DEEP), Theme.tint(accent), Theme.hover(accent),
				Theme.argb(0.22f, border), dotted, spec.corner() == ThemeSpec.Corner.SQUARE,
				own ? spec.colour(ColourRole.TEXT_PRIMARY) : Theme.TEXT_PRIMARY,
				own ? spec.colour(ColourRole.TEXT_SECONDARY) : Theme.TEXT_SECONDARY,
				own ? spec.colour(ColourRole.TEXT_MUTED) : Theme.TEXT_MUTED);
	}
	/**
	 * A text token ({@link Theme#TEXT_PRIMARY}, {@link Theme#TEXT_SECONDARY}, {@link Theme#TEXT_MUTED}) as the menus draw it;
	 * any other colour stays.
	 */
	public int text(int token) {
		return switch (token) {
			case Theme.TEXT_PRIMARY -> textPrimary;
			case Theme.TEXT_SECONDARY -> textSecondary;
			case Theme.TEXT_MUTED -> textMuted;
			default -> token;
		};
	}

	/** The menus in {@code look}'s theme. */
	public static MenuColours of(Look look) {
		return of(look.spec());
	}

	/** The menus in the theme drawn now ({@link Look#current()}); the same object while the theme stays. Render thread. */
	public static MenuColours current() {
		ThemeSpec spec = Look.current().spec();
		if (spec != lastSpec || last == null) {
			last = of(spec);
			lastSpec = spec;
		}
		return last;
	}
}
