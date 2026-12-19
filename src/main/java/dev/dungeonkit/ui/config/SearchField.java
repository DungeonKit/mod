package dev.dungeonkit.ui.config;

/**
 * The config screen's search text and its cursor, without any drawing: typing inserts at the cursor, Backspace and
 * Delete remove a character (a word with Ctrl), Left/Right move by a character (a word with Ctrl), Home/End jump to
 * the ends, paste inserts what fits. The cursor never splits a surrogate pair. Text is at most {@code maxLength}
 * UTF-16 units and never starts with whitespace.
 *
 * <p>Every method returns whether the text or cursor changed, so the screen can tell "handled" from "pass it on".
 * {@link #version()} goes up on every change.
 */
public final class SearchField {
	private final int maxLength;
	private String text = "";
	private int cursor;
	private int version;

	public SearchField(int maxLength) {
		this.maxLength = maxLength;
	}

	public String text() {
		return text;
	}

	/** Cursor position as a UTF-16 index into {@link #text()}, 0..length. */
	public int cursor() {
		return cursor;
	}

	public boolean isEmpty() {
		return text.isEmpty();
	}

	/** Goes up whenever the text or the cursor changes. */
	public int version() {
		return version;
	}

	/** Inserts one printable character at the cursor (rejects controls, overflow and leading whitespace). */
	public boolean type(int codepoint) {
		if (!Character.isValidCodePoint(codepoint) || Character.isISOControl(codepoint)) return false;
		return insert(Character.toString(codepoint));
	}

	/**
	 * Inserts pasted text at the cursor: line breaks and other controls become spaces, runs of whitespace collapse to
	 * one, and it is cut (on a character boundary) to what still fits.
	 */
	public boolean paste(String s) {
		if (s == null || s.isEmpty()) return false;
		StringBuilder clean = new StringBuilder();
		boolean space = false;
		for (int i = 0; i < s.length(); ) {
			int cp = s.codePointAt(i);
			i += Character.charCount(cp);
			if (Character.isISOControl(cp) || Character.isWhitespace(cp)) {
				space = true;
				continue;
			}
			if (space && !clean.isEmpty()) clean.append(' ');
			space = false;
			clean.appendCodePoint(cp);
		}
		if (space && !clean.isEmpty() && cursor < text.length()) clean.append(' ');
		int room = maxLength - text.length();
		if (clean.length() > room) {
			int cut = room;
			if (cut > 0 && Character.isLowSurrogate(clean.charAt(cut))) cut--;
			clean.setLength(Math.max(0, cut));
		}
		return insert(clean.toString());
	}

	private boolean insert(String s) {
		if (s.isEmpty() || text.length() + s.length() > maxLength) return false;
		if (cursor == 0 && Character.isWhitespace(s.codePointAt(0))) return false;
		set(text.substring(0, cursor) + s + text.substring(cursor), cursor + s.length());
		return true;
	}

	/** Deletes the character before the cursor, or with {@code word} back to the start of the word. */
	public boolean backspace(boolean word) {
		if (cursor == 0) return false;
		int from = word ? wordLeft(cursor) : text.offsetByCodePoints(cursor, -1);
		set(text.substring(0, from) + text.substring(cursor), from);
		return true;
	}

	/** Deletes the character after the cursor, or with {@code word} up to the end of the word. */
	public boolean delete(boolean word) {
		if (cursor == text.length()) return false;
		int to = word ? wordRight(cursor) : text.offsetByCodePoints(cursor, 1);
		set(text.substring(0, cursor) + text.substring(to), cursor);
		return true;
	}

	public boolean left(boolean word) {
		if (cursor == 0) return false;
		return moveTo(word ? wordLeft(cursor) : text.offsetByCodePoints(cursor, -1));
	}

	public boolean right(boolean word) {
		if (cursor == text.length()) return false;
		return moveTo(word ? wordRight(cursor) : text.offsetByCodePoints(cursor, 1));
	}

	public boolean home() {
		return moveTo(0);
	}

	public boolean end() {
		return moveTo(text.length());
	}

	/** Empties the field. */
	public boolean clear() {
		if (text.isEmpty()) return false;
		set("", 0);
		return true;
	}

	/** Start of the word before {@code i}: skip spaces backwards, then non-spaces. */
	private int wordLeft(int i) {
		while (i > 0 && text.charAt(i - 1) == ' ') i--;
		while (i > 0 && text.charAt(i - 1) != ' ') i--;
		return i;
	}

	/** End of the word after {@code i}: skip spaces forwards, then non-spaces. */
	private int wordRight(int i) {
		int n = text.length();
		while (i < n && text.charAt(i) == ' ') i++;
		while (i < n && text.charAt(i) != ' ') i++;
		return i;
	}

	private boolean moveTo(int i) {
		if (i == cursor) return false;
		cursor = i;
		version++;
		return true;
	}

	private void set(String t, int c) {
		// Removing the first word can leave a leading space; the field never starts with one.
		int lead = 0;
		while (lead < t.length() && t.charAt(lead) == ' ') lead++;
		text = t.substring(lead);
		cursor = Math.max(0, c - lead);
		version++;
	}
}
