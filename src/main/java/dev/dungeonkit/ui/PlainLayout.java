package dev.dungeonkit.ui;

import java.util.function.ToIntFunction;

/**
 * A {@link Panel}'s content as a plain {@link Look} shows it (docs/DESIGN.md "Themes", Competitive): lines of text and nothing else.
 * The first is {@code Title: value status unit}, then one {@code Label: value note} per row. A panel with a
 * {@link Panel#columnName} is a table, the one place with columns.
 * A toast is the same without labels: its title and its body.
 */
public final class PlainLayout {
	private PlainLayout() {}

	/** Where the texts of a panel go; coordinates are relative to the panel. */
	@FunctionalInterface
	public interface TextSink {
		void text(String text, int x, int y, int argb);
	}

	static final int PAD_X = 3, PAD_Y = 2;
	/** Between the parts of a line. */
	static final int GAP = Theme.NOTE_GAP;
	/** The font's own line, which a line is at least as high as. */
	private static final int TEXT_HEIGHT = 9;
	/**
	 * A table has its title line more than the panel it stands in for. With closer lines it is only 2 or 3 px taller, which fits the gap to
	 * the panel below; with 10 px it would have to go somewhere else for as long as it is up.
	 */
	private static final int TABLE_LINE = TEXT_HEIGHT;

	/** Width of a toast whose widest line is {@code textWidth} px. */
	static int toastWidth(int textWidth) {
		return PAD_X * 2 + textWidth;
	}

	static int toastHeight(boolean hasBody) {
		return PAD_Y * 2 + TEXT_HEIGHT + (hasBody ? Theme.LINE_HEIGHT : 0);
	}

	/** Title and body ({@code null} for none) of a toast in {@code colour}, relative to its corner. Only the title has the colour. */
	public static void toast(String title, String body, int colour, Look look, TextSink out) {
		out.text(title, PAD_X, PAD_Y, look.text(colour));
		if (body != null && !body.isEmpty()) out.text(body, PAD_X, PAD_Y + Theme.LINE_HEIGHT, look.text(Theme.TEXT_SECONDARY));
	}

	private static boolean table(Panel p) {
		return p.columnName() != null;
	}

	/** A table needs its title line for the name of the column. */
	private static boolean firstLine(Panel p) {
		return table(p) || p.hero() != null || p.title() != null && (!p.isTitleImplied() || p.rowCount() == 0);
	}

	/** Width of the widest line; measures everything {@link #texts} needs. */
	static int contentWidth(Panel p, ToIntFunction<String> textWidth) {
		int content = 0, label = 0, column = 0, tail = 0;
		for (int i = 0; i < p.rowCount(); i++) {
			Panel.Row r = p.rowAt(i);
			if (r.isBar()) continue;
			content = Math.max(content, r.measurePlain(textWidth, !table(p)));
			label = Math.max(label, r.labelWidth());
			column = Math.max(column, r.measureColumn(textWidth));
			tail = Math.max(tail, r.tail());
		}
		if (table(p)) {
			p.measureHeader(textWidth, false);
			label = Math.max(label, p.titleWidth());
			column = Math.max(column, p.columnNameWidth());
			p.widestTail(tail);
			return label + Theme.LABEL_GAP + column + Theme.LABEL_GAP + tail;
		}
		if (!firstLine(p)) return content;
		p.measureHeader(textWidth, true);
		int first = p.titleWidth();
		Panel.Row hero = p.hero();
		if (hero != null) {
			hero.measurePlain(textWidth, false);
			first = after(first) + hero.valueRoom();
		}
		if (p.status() != null) first = after(first) + p.statusWidth();
		if (hero != null && hero.label() != null) first = after(first) + hero.labelWidth();
		return Math.max(content, first);
	}

	/** Where the next part starts, when the line is {@code x} long so far. */
	private static int after(int x) {
		return x == 0 ? 0 : x + GAP;
	}

	private static int lineHeight(Panel p) {
		return table(p) ? TABLE_LINE : Theme.LINE_HEIGHT;
	}

	/** The last line has no gap after it. */
	static int height(Panel p) {
		int lines = firstLine(p) ? 1 : 0;
		for (int i = 0; i < p.rowCount(); i++) if (!p.rowAt(i).isBar()) lines++;
		return PAD_Y * 2 + (lines == 0 ? 0 : (lines - 1) * lineHeight(p) + TEXT_HEIGHT);
	}

	/** Height with {@code rows} rows, and a big number or not. */
	static int keptHeight(Panel p, int rows, boolean hero) {
		int lines = rows + (hero || p.title() != null && !p.isTitleImplied() ? 1 : 0);
		return PAD_Y * 2 + (lines - 1) * Theme.LINE_HEIGHT + TEXT_HEIGHT;
	}

	/** Every text of {@code p}, which is laid out. */
	static void texts(Panel p, TextSink out) {
		Look look = p.look();
		int y = PAD_Y, line = lineHeight(p);
		if (table(p)) {
			out.text(p.title(), PAD_X, y, look.title(p.gold()));
			out.text(p.columnName(), columnRight(p) - p.columnNameWidth(), y, look.text(Theme.TEXT_SECONDARY));
			y += line;
		} else if (firstLine(p)) {
			firstLine(p, look, y, out);
			y += line;
		}
		for (int i = 0; i < p.rowCount(); i++) {
			Panel.Row r = p.rowAt(i);
			if (r.isBar()) continue;
			if (table(p)) tableRow(p, r, look, y, out);
			else row(r, look, y, out);
			y += line;
		}
	}

	private static void firstLine(Panel p, Look look, int y, TextSink out) {
		int x = PAD_X;
		if (p.title() != null) x = part(p.plainTitle(), p.titleWidth(), x, y, look.title(p.gold()), out);
		Panel.Row hero = p.hero();
		if (hero != null) x = part(hero.shownValue(), hero.valueWidth(), x, y, look.text(hero.shownColour()), out);
		if (p.status() != null) x = part(p.status(), p.statusWidth(), x, y, look.text(p.statusColour()), out);
		if (hero != null && hero.label() != null) part(hero.label(), hero.labelWidth(), x, y, look.text(hero.labelColour()), out);
	}

	private static void row(Panel.Row r, Look look, int y, TextSink out) {
		int x = PAD_X;
		if (r.labelWidth() > 0) x = part(r.plainLabel(), r.labelWidth(), x, y, labelColour(r, look), out);
		x = part(r.shownValue(), r.valueWidth(), x, y, look.text(r.shownColour()), out);
		if (r.note() != null) part(r.note(), r.noteWidth(), x, y, look.text(r.noteColour()), out);
	}

	private static void tableRow(Panel p, Panel.Row r, Look look, int y, TextSink out) {
		int right = p.width() - PAD_X, value = right - r.valueWidth();
		if (r.labelWidth() > 0) out.text(r.label(), PAD_X, y, labelColour(r, look));
		out.text(r.shownValue(), value, y, look.text(r.shownColour()));
		if (r.note() != null) out.text(r.note(), value - GAP - r.noteWidth(), y, look.text(r.noteColour()));
		if (r.column() != null) out.text(r.column(), columnRight(p) - r.columnWidth(), y, look.text(r.columnColour()));
	}

	private static int part(String text, int width, int x, int y, int argb, TextSink out) {
		out.text(text, x, y, argb);
		return x + width + GAP;
	}

	private static int columnRight(Panel p) {
		return p.width() - PAD_X - p.widestTail() - Theme.LABEL_GAP;
	}

	/**
	 * The name has the colour its dot has in Cryptlight, unless the feature gave the name one (muted: dead, offline). An unknown
	 * class has a muted dot; its name stays a plain label, or a living player would look dead.
	 */
	private static int labelColour(Panel.Row r, Look look) {
		boolean own = r.labelColour() != Theme.TEXT_SECONDARY;
		if (!own && r.dot() != 0 && r.dot() != Theme.TEXT_MUTED) return r.dot();
		return look.text(r.labelColour());
	}
}
