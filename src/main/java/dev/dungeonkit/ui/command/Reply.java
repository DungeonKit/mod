package dev.dungeonkit.ui.command;

import java.util.List;
import java.util.stream.Collectors;

/** What a {@code /dk} command answers in the player's own chat. */
public record Reply(Kind kind, List<ChatLine> lines) {
	public enum Kind {
		/** Information. The same answer within 2 s is shown once, as a whole: never half a list. */
		INFO,
		/**
		 * Confirms a change. Always shown: on, off, on within 2 s gives the same text twice, but the state did change
		 * each time.
		 */
		CONFIRM,
		/** Nothing was done. Repeats collapse like {@link #INFO}. */
		ERROR
	}

	public Reply {
		lines = List.copyOf(lines);
	}

	static Reply info(List<ChatLine> lines) {
		return new Reply(Kind.INFO, lines);
	}

	static Reply confirm(ChatLine line) {
		return new Reply(Kind.CONFIRM, List.of(line));
	}

	static Reply error(ChatLine line) {
		return new Reply(Kind.ERROR, List.of(line));
	}

	/** Whether the same reply shortly after may be dropped. */
	public boolean collapses() {
		return kind != Kind.CONFIRM;
	}

	/** Every line's text (what counts as "the same answer"). */
	public String plain() {
		return lines.stream().map(ChatLine::plain).collect(Collectors.joining("\n"));
	}
}
