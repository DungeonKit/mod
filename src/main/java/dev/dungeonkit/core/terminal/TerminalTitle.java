package dev.dungeonkit.core.terminal;

import dev.dungeonkit.core.text.Text;
import java.util.Locale;
import java.util.Optional;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * A terminal identified from its container title. Titles as in other dungeon mods (sources in the
 * fixture); matching ignores formatting codes and surrounding spaces.
 *
 * @param letter the starts-with letter(s), upper case; empty for other kinds
 * @param colour the colour asked for by the select terminal; empty for other kinds
 */
public record TerminalTitle(TerminalKind kind, String letter, Optional<TerminalColour> colour) {
	private static final Pattern STARTS_WITH = Pattern.compile("^What starts with: ?'([^']+)'\\?$");
	private static final Pattern SELECT = Pattern.compile("^Select all the (.+?) items!?$");

	public TerminalTitle {
		letter = letter == null ? "" : letter;
		colour = colour == null ? Optional.empty() : colour;
	}

	static TerminalTitle of(TerminalKind kind) {
		return new TerminalTitle(kind, "", Optional.empty());
	}

	/** The terminal this title belongs to; empty for any other container (and for a colour word we don't know). */
	public static Optional<TerminalTitle> parse(String rawTitle) {
		if (rawTitle == null) return Optional.empty();
		String t = Text.stripFormatting(rawTitle).strip();
		switch (t) {
			case "Click in order!":
				return Optional.of(of(TerminalKind.IN_ORDER));
			case "Correct all the panes!":
				return Optional.of(of(TerminalKind.PANES));
			case "Change all to same color!":
				return Optional.of(of(TerminalKind.SAME_COLOUR));
			case "Click the button on time!":
				return Optional.of(of(TerminalKind.ON_TIME));
			default:
				break;
		}
		Matcher m = STARTS_WITH.matcher(t);
		if (m.matches()) {
			String letter = m.group(1).strip().toUpperCase(Locale.ROOT);
			if (letter.isEmpty()) return Optional.empty();
			return Optional.of(new TerminalTitle(TerminalKind.STARTS_WITH, letter, Optional.empty()));
		}
		m = SELECT.matcher(t);
		if (m.matches()) {
			Optional<TerminalColour> c = TerminalColour.fromWords(m.group(1));
			if (c.isEmpty()) return Optional.empty();
			return Optional.of(new TerminalTitle(TerminalKind.SELECT_COLOUR, "", c));
		}
		return Optional.empty();
	}
}
