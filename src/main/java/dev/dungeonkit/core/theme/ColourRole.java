package dev.dungeonkit.core.theme;

import java.util.Optional;

/**
 * The colours a theme sets (docs/DESIGN.md "Theme packs"), by what they are for, not by how they look. A feature names a role; the
 * theme says what it is. Colours made from these (a lintel's light is the accent at 38%) are worked out, never set on their own.
 * Keys are what {@code theme.json} calls them under {@code "colours"}.
 */
public enum ColourRole {
	/** What a panel, toast and label plate stand on: the slab in Cryptlight, the flat rectangle in a lines theme. */
	SURFACE("surface"),
	/** Windows of the menus, the HUD editor's bars, tooltips. */
	RAISED("raised"),
	/** What is cut into the menus: text boxes, buttons, slider grooves, a switch that is off, a card. */
	INSET("inset"),
	/** A slab's 1 px edge, seams. */
	BORDER("border"),
	/** A menu control's edge under the mouse (a text box, a slider's groove, a switch). */
	BORDER_HOVER("borderHover"),
	/** The lit line inside a slab's top edge. */
	EDGE_LIT("edgeLit"),
	/** The dark line inside a slab's bottom edge, the outline of sigils, the shadow of big numbers. */
	SHADE("shade"),
	/** The brand: sigils, the flame, Vigil's edge and title, selection, the chat prefix's default. */
	ACCENT("accent"),
	/** The foot of the flame, a switch that is on. */
	ACCENT_DEEP("accentDeep"),
	/** What HUD text a feature gives the accent turns into: the accent itself where it is the brand, a white where it means nothing. */
	ACCENT_TEXT("accentText"),
	/** Earned, and only that. */
	GOLD("gold"),
	GOLD_DEEP("goldDeep"),
	TEXT_PRIMARY("textPrimary"),
	TEXT_SECONDARY("textSecondary"),
	TEXT_MUTED("textMuted"),
	/** A lines panel's title at the start of its first line (gold once earned, whatever this is). */
	TITLE("title"),
	SUCCESS("success"),
	WARNING("warning"),
	DANGER("danger"),
	INFO("info"),
	/** Colourblind mode's success and danger (docs/DESIGN.md "Colour"). */
	SUCCESS_COLOURBLIND("successColourblind"),
	DANGER_COLOURBLIND("dangerColourblind"),
	HEALER("healer"),
	MAGE("mage"),
	BERSERK("berserk"),
	ARCHER("archer"),
	TANK("tank"),
	/** Tracks of bars and scrollbars, empty slots of a preview. */
	TRACK("track"),
	/** Behind the HUD editor and the settings screen. */
	SCRIM("scrim"),
	/** The "[DK]" before the mod's chat lines. */
	CHAT_PREFIX("chatPrefix");

	private final String key;

	ColourRole(String key) {
		this.key = key;
	}

	/** The name in {@code theme.json}. */
	public String key() {
		return key;
	}

	/** The role {@code theme.json} means by {@code key} (exactly as written, camel case). */
	public static Optional<ColourRole> byKey(String key) {
		for (ColourRole r : values()) {
			if (r.key.equals(key)) return Optional.of(r);
		}
		return Optional.empty();
	}
}
