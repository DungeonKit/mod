package dev.dungeonkit.core.terminal;

import java.util.Locale;
import java.util.Optional;

/**
 * The sixteen dye colours as the "Select all the X items!" terminal uses them. Matched from an item's registry path
 * ({@code light_blue_wool}, {@code red_dye}) first, its name second, and a few dyes that carry no colour word in either
 * ({@code lapis_lazuli}, {@code ink_sac}, {@code cocoa_beans}, {@code bone_meal}). The title's "SILVER" is the old name
 * of light gray, and "GREY" is read as gray.
 */
public enum TerminalColour {
	// Two-word colours first, so "light_blue_wool" is never read as blue.
	LIGHT_BLUE("light_blue"),
	LIGHT_GRAY("light_gray"),
	WHITE("white"),
	ORANGE("orange"),
	MAGENTA("magenta"),
	YELLOW("yellow"),
	LIME("lime"),
	PINK("pink"),
	GRAY("gray"),
	CYAN("cyan"),
	PURPLE("purple"),
	BLUE("blue"),
	BROWN("brown"),
	GREEN("green"),
	RED("red"),
	BLACK("black");

	private final String id;

	TerminalColour(String id) {
		this.id = id;
	}

	/** Registry-path prefix, e.g. {@code light_blue}. */
	public String id() {
		return id;
	}

	/** A colour named in words ("RED", "LIGHT BLUE", "silver", "light grey"); empty when it isn't one. */
	public static Optional<TerminalColour> fromWords(String words) {
		if (words == null) return Optional.empty();
		String key = words.strip().toLowerCase(Locale.ROOT).replace('-', ' ').replaceAll("\\s+", "_")
				.replace("grey", "gray");
		if (key.equals("silver")) return Optional.of(LIGHT_GRAY);
		for (TerminalColour c : values()) {
			if (c.id.equals(key)) return Optional.of(c);
		}
		return Optional.empty();
	}

	/**
	 * The colour of an item: from its registry path ({@code light_blue_stained_glass}), the colourless dyes, then the
	 * leading words of its name ("Light Blue Wool", "Silver Dye"). Empty when neither says.
	 */
	public static Optional<TerminalColour> ofItem(String itemId, String name) {
		if (itemId != null && !itemId.isEmpty()) {
			String path = itemId.substring(itemId.indexOf(':') + 1);
			switch (path) {
				case "lapis_lazuli":
					return Optional.of(BLUE);
				case "ink_sac":
					return Optional.of(BLACK);
				case "cocoa_beans":
					return Optional.of(BROWN);
				case "bone_meal":
					return Optional.of(WHITE);
				default:
					break;
			}
			for (TerminalColour c : values()) {
				if (path.startsWith(c.id + "_")) return Optional.of(c);
			}
		}
		if (name != null) {
			String n = name.strip().toLowerCase(Locale.ROOT).replace("grey", "gray");
			if (n.startsWith("silver ")) return Optional.of(LIGHT_GRAY);
			for (TerminalColour c : values()) {
				if (n.startsWith(c.id.replace('_', ' ') + " ")) return Optional.of(c);
			}
		}
		return Optional.empty();
	}
}
