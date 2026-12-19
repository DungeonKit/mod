package dev.dungeonkit.ui;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.function.ToIntFunction;

/**
 * Layout model of a HUD panel (docs/DESIGN.md "Panel"): a slab (border and title gold once earned), an optional header
 * (title left, status right; no picture), an optional big number, and rows of label … right-aligned value. Width is the widest content seen since the last {@link #resetWidth()}, so a panel never
 * shrinks while values change (no jitter). Text is measured by an injected function (the font on the client, a fixed
 * width in tests).
 *
 * <p>Built for the render path: rows are reused objects, and each string is re-measured only when a different string
 * instance is set, so a frame with unchanged (cached) strings allocates nothing and measures nothing.
 * Only {@link #layout()} measures: features fill their previews while the mod starts, before the game has a font. After
 * a {@link FontVersion} change it measures everything again.
 */
public final class Panel {
	private final ToIntFunction<String> textWidth;
	private final List<Row> rows = new ArrayList<>();
	private int rowCount;

	private String title;
	private String status;
	/** What the small form says after the title, set by the feature after the header ({@link #small}); {@code null}: the usual rule. */
	private String smallValue;
	private int smallColour;
	private int statusColour = Theme.TEXT_SECONDARY;
	private final Measured titleW = new Measured();
	private final Measured statusW = new Measured();
	/** Counted header status ({@link #headerCount}); reuses a row's count-up logic, the title is its subject. */
	private final Row statusRow = new Row(this);
	private String columnName;
	private final Measured columnNameW = new Measured();
	private boolean titleImplied;
	/** The title as a plain look writes it. */
	private final Colon plainTitle = new Colon();
	private Sigil sigil = Sigil.MARK;
	private boolean gold;
	/** Drawn instead of the slab and its rows when set: a form of its own (the target card). */
	private TargetCard card;
	/** The big number ({@link #hero}); its label is the unit. Kept between builds, so that it can count. */
	private final Row heroRow = new Row(this);
	private boolean heroShown;

	private int widestContent;
	/** Room kept for what may come ({@link #reserve}, {@link #reserveHero}); the first {@link #reservedMeasured} are in the width. */
	private final List<Reserved> reserved = new ArrayList<>();
	private int reservedMeasured;
	private Object font = FontVersion.current();
	/** The look of the last {@link #layout()}, which is also the one to draw. */
	private Look look = Look.CRYPTLIGHT;
	/** Widest note and value of any row (with a {@link #columnName}, status too): where the extra column ends. */
	private int widestTail;
	private int width;
	private int height;
	/** The most rows this panel will have ({@link #keepRows}), 0 for as many as it has, and whether a big number stands above them. */
	private int keptRows;
	private boolean keptHero;
	private int roomHeight;
	/** Eases {@link #height} when rows come and go; {@code null} until the first layout with {@link #motion}. */
	private Tween heightTween;
	private long laidOut;

	/** Count-up motion (docs/DESIGN.md "Motion"); {@code null} = counted values jump straight to their target. */
	private UiPrefs motion;
	private long now;
	/** Set by {@link #resetWidth()}: the next counted values are new content, so they jump instead of counting. */
	private boolean snapCounts;

	/** A panel that wasn't laid out for this long was hidden: it comes back at its height instead of easing to it. */
	static final int AWAY_MS = 250;

	public Panel(ToIntFunction<String> textWidth) {
		this.textWidth = textWidth;
	}

	/** How this panel measures text; a panel made from it (its small form) measures the same way. */
	public ToIntFunction<String> textWidth() {
		return textWidth;
	}

	/** Header title ({@code null} for no header) and an optional small status on the right ({@code null} for none). */
	public Panel header(String title, String status, int statusColour) {
		this.title = title;
		this.status = status;
		this.statusColour = statusColour;
		statusRow.counting = false;
		smallValue = null;
		return this;
	}

	/**
	 * Header whose status is a number that counts like {@link Row#count} ("278 S", "4/5 alive"): eases from the last
	 * counted status to {@code n}, width reserved for the final text, jumps when the status was not counted last build
	 * (unknown → known), the title changed, after {@link #resetWidth()}, or without {@link #motion}.
	 */
	public Panel headerCount(String title, int n, String prefix, String suffix, int statusColour) {
		statusRow.sameSubject = statusRow.counting && Objects.equals(statusRow.label, title);
		statusRow.label = title;
		statusRow.count(n, prefix, suffix);
		this.title = title;
		this.status = statusRow.value;
		this.statusColour = statusColour;
		smallValue = null;
		return this;
	}

	/**
	 * What the panel's small form ({@code ui.hud.SmallForms}) says after the title, instead of the big number or the status:
	 * "Splits -2.8", "Score 278 S". Set after {@link #header}, which clears it; {@code null} for the usual rule.
	 */
	public Panel small(String value, int colour) {
		this.smallValue = value;
		this.smallColour = colour;
		return this;
	}

	/** {@link #small}'s value, or {@code null} when the small form follows the usual rule. */
	public String smallValue() {
		return smallValue;
	}

	public int smallColour() {
		return smallColour;
	}

	/**
	 * Name of the rows' extra column ({@link Row#column}), in the header line above it, so a table is no taller
	 * than the same rows without the column; {@code null} for none. Needs a header title.
	 */
	public Panel columnName(String name) {
		this.columnName = name;
		return this;
	}

	/**
	 * The rows say by themselves what the panel is about, and the status only repeats another panel: a look that writes the
	 * title as a line of its own leaves that line out. Not while there are no rows: then the title is all there is.
	 */
	public Panel titleImplied() {
		this.titleImplied = true;
		return this;
	}

	boolean isTitleImplied() {
		return titleImplied;
	}

	/** The panel's picture in the HUD editor's list (not on the HUD); {@link Sigil#MARK} until it is set. */
	public Panel sigil(Sigil sigil) {
		this.sigil = sigil;
		return this;
	}

	/** Gold sigil, border and edge, for something earned (docs/DESIGN.md "Identity"); stays until it is set again. */
	public Panel gold(boolean gold) {
		this.gold = gold;
		return this;
	}

	/**
	 * Draws {@code card} in the panel's place instead of the slab and its rows ({@code null}: the usual panel). The rows stay
	 * what the panel says in words (tests, the plain text); size and drawing are the card's.
	 */
	public Panel card(TargetCard card) {
		this.card = card;
		return this;
	}

	/** The form drawn instead of the slab, or {@code null}. */
	public TargetCard card() {
		return card;
	}

	/**
	 * Lets {@link Row#count counted} values ease from their old number to the new one, and the panel's height when rows
	 * come and go ({@link Theme#MOTION_MOVE_MS}, instant with Reduce motion). Without it (previews, tests) both jump. Call
	 * {@link #now} every frame.
	 */
	public Panel motion(UiPrefs prefs) {
		this.motion = UiPrefs.hud(prefs);
		return this;
	}

	/** The frame time in milliseconds; call every frame before rebuilding rows or {@link #layout()}. */
	public Panel now(long nowMs) {
		this.now = nowMs;
		return this;
	}

	/** Starts new content; call before {@link #hero} and {@link #row} each time the content is rebuilt. */
	public Panel clearRows() {
		// Its numbers are from before it was hidden or switched off, maybe from another run.
		if (motion != null && now - laidOut > AWAY_MS) snapCounts = true;
		// What wasn't there last time has no old number to count from.
		for (int i = rowCount; i < rows.size(); i++) rows.get(i).counting = rows.get(i).bar = false;
		rowCount = 0;
		if (!heroShown) heroRow.counting = false;
		heroShown = false;
		return this;
	}

	/**
	 * The one value the panel is about, at {@link Theme#DISPLAY_SCALE} above the rows, with its {@code unit} small beside it
	 * ({@code null} for none). A {@code null} value shows {@link Theme#UNKNOWN} in muted. Returns it for styling and
	 * counting, like a row (also when the unit changes: the number is still the same one); notes, dots and columns are not
	 * drawn.
	 */
	public Row hero(String value, String unit) {
		heroShown = true;
		boolean counted = heroRow.counting;
		heroRow.start(unit, value);
		heroRow.sameSubject = counted;
		return heroRow;
	}

	/** Appends a row; a {@code null} value shows {@link Theme#UNKNOWN} in muted. Returns the row for styling. */
	public Row row(String label, String value) {
		if (rowCount == rows.size()) rows.add(new Row(this));
		Row r = rows.get(rowCount++);
		r.start(label, value);
		return r;
	}

	/**
	 * Appends a progress bar over the whole content width, {@code fraction} (0..1, clamped) of it burning in {@code colour}.
	 * With {@link #motion} the fill eases from where it was; it jumps when there was no bar in this place last build, or
	 * after {@link #resetWidth()}. Returns it as a row, which has no text.
	 */
	public Row bar(double fraction, int colour) {
		Row r = row("", "");
		r.startBar(Math.clamp(fraction, 0.0, 1.0), colour);
		return r;
	}

	/** Measures everything and updates width/height. Call once after setting content, before drawing. */
	public Panel layout() {
		return layout(Look.current());
	}

	/** {@link #layout()} in a look that need not be the chosen one: a sample of a theme. */
	public Panel layout(Look wanted) {
		if (font != FontVersion.current()) {
			font = FontVersion.current();
			widestContent = 0;
			reservedMeasured = 0;
		}
		if (look != wanted) {
			look = wanted;
			widestContent = 0;
			reservedMeasured = 0;
			snapCounts = true;
		}
		if (card != null) {
			card.layout(look);
			width = card.width();
			height = roomHeight = card.height();
			snapCounts = false;
			return this;
		}
		int content = 0;
		while (reservedMeasured < reserved.size()) {
			content = Math.max(content, reserved.get(reservedMeasured++).width(textWidth, look));
		}
		for (int i = 0; i < rowCount; i++) rows.get(i).refreshCount();
		if (statusRow.counting) {
			statusRow.refreshCount();
			status = statusRow.value;
		}
		if (heroShown) heroRow.refreshCount();
		if (look.plain()) {
			widestContent = Math.max(widestContent, Math.max(content, PlainLayout.contentWidth(this, textWidth)));
			width = PlainLayout.PAD_X * 2 + widestContent;
		} else {
			widestContent = Math.max(widestContent, Math.max(content, slabContent()));
			width = Theme.ACCENT_BAR + Theme.PAD_X * 2 + widestContent;
		}
		height = easedHeight(look.plain() ? PlainLayout.height(this) : contentHeight());
		roomHeight = keptRows == 0 ? height : Math.max(height, look.plain() ? PlainLayout.keptHeight(this, keptRows, keptHero) : keptHeight());
		snapCounts = false;
		return this;
	}

	/** Measures everything for the slab; returns the width of the widest content. */
	private int slabContent() {
		int content = 0;
		if (heroShown) {
			heroRow.measure(textWidth);
			int hw = (int) Theme.DISPLAY_SCALE * heroRow.valueRoom;
			if (heroRow.label != null) hw += Theme.NOTE_GAP + heroRow.labelEnd;
			content = Math.max(content, hw);
		}
		if (title != null) {
			int w = titleW.of(title, textWidth);
			if (status != null) {
				int sw = statusW.of(status, textWidth);
				if (statusRow.counting) sw = Math.max(sw, statusRow.reserveW.of(statusRow.finalText, textWidth));
				w += Theme.LABEL_GAP + sw;
			}
			content = Math.max(content, w);
		}
		int widestLabel = 0, widestColumn = 0;
		widestTail = 0;
		for (int i = 0; i < rowCount; i++) {
			Row r = rows.get(i);
			content = Math.max(content, r.measure(textWidth));
			widestLabel = Math.max(widestLabel, r.labelEnd);
			widestTail = Math.max(widestTail, r.tail);
			if (r.column != null) widestColumn = Math.max(widestColumn, r.columnW.of(r.column, textWidth));
		}
		if (columnName != null) {
			widestTail = Math.max(widestTail, statusWidth());
			content = Math.max(content, titleW.of(title, textWidth) + Theme.LABEL_GAP
					+ columnNameW.of(columnName, textWidth) + Theme.LABEL_GAP + widestTail);
		}
		if (widestColumn > 0) {
			content = Math.max(content, widestLabel + Theme.LABEL_GAP + widestColumn + Theme.LABEL_GAP + widestTail);
		}
		return content;
	}

	/** Height of the whole content on a slab. */
	private int contentHeight() {
		if (rowCount > 0) return rowY(rowCount - 1) + rows.get(rowCount - 1).height() + Theme.PAD_Y;
		if (heroShown) return heroY() + Theme.HERO_HEIGHT + Theme.PAD_Y;
		return title != null ? seamY() + 1 + SLAB_FOOT : Theme.PAD_Y * 2;
	}

	private int keptHeight() {
		return heroY() + (keptHero ? Theme.HERO_HEIGHT + Theme.PAD_Y : 0) + keptRows * (Theme.LINE_HEIGHT + Theme.ROW_GAP)
				- Theme.ROW_GAP + Theme.PAD_Y;
	}

	/** {@code full}, or where the panel is on its way there. */
	private int easedHeight(int full) {
		if (motion == null) return full;
		if (heightTween == null) heightTween = new Tween(motion, full);
		else if (snapCounts || now - laidOut > AWAY_MS) heightTween.snap(full);
		else heightTween.target(full, now);
		laidOut = now;
		return (int) Math.round(heightTween.value(now));
	}

	/**
	 * How much of row {@code i} to show, 0..1 (valid after {@link #layout()}): below 1 only while the panel is still growing
	 * towards it. It starts when half of the row has room, because from then on its text ends above the stone's edge.
	 */
	public float rowShown(int i) {
		int rowHeight = rows.get(i).height();
		float room = (height - Theme.PAD_Y - rowY(i)) / (float) rowHeight;
		return Math.clamp(2 * room - 1, 0f, 1f);
	}

	/** How much of the big number to show, like {@link #rowShown}: nothing until the stone reaches below it. */
	public float heroShown() {
		return Math.clamp((height - heroY() - Theme.HERO_HEIGHT) / (float) Theme.PAD_Y, 0f, 1f);
	}

	/**
	 * Lets the panel shrink to its current content on the next {@link #layout()} (new run, preview, reset). That content is
	 * new: its height and its counted values are there at once instead of moving on from the old run's.
	 */
	public void resetWidth() {
		widestContent = 0;
		reserved.clear();
		reservedMeasured = 0;
		snapCounts = true;
	}

	/**
	 * Keeps room for a row that isn't there yet (docs/DESIGN.md "Principles"): the panel is at least as wide as this label,
	 * note ({@code null} for none) and value need, until the next {@link #resetWidth()}. Call it when the content is
	 * rebuilt, not every frame.
	 */
	public Panel reserve(String label, String note, String value) {
		return reserve(0, label, note, value);
	}

	private Panel reserve(int labelOffset, String label, String note, String value) {
		ReservedRow r = new ReservedRow(labelOffset, label, note, value);
		if (!reserved.contains(r)) reserved.add(r);
		return this;
	}

	/**
	 * Says how many rows this panel will have later in the run, and whether a big number above them. It isn't drawn any taller for it, but
	 * gets its spot as if it were ({@link #roomHeight}), so that it stands where it has room for all of them from the start.
	 */
	public Panel keepRows(int rows, boolean hero) {
		keptRows = rows;
		keptHero = hero;
		return this;
	}

	/**
	 * Keeps room for a longer {@link #hero} of this panel ("10:00" with "Clear" beside it), like {@link #reserve}.
	 *
	 * @param status the header's status: a plain look has title, number, status and unit on one line; {@code null} for none
	 */
	public Panel reserveHero(String title, String value, String status, String unit) {
		ReservedHero r = new ReservedHero(title, value, status, unit);
		if (!reserved.contains(r)) reserved.add(r);
		return this;
	}

	/** Something that isn't there yet; kept as text, because it is measured later and again with another font. */
	private sealed interface Reserved {
		int width(ToIntFunction<String> textWidth, Look look);
	}

	private record ReservedHero(String title, String value, String status, String unit) implements Reserved {
		@Override
		public int width(ToIntFunction<String> textWidth, Look look) {
			int w = textWidth.applyAsInt(value), u = textWidth.applyAsInt(unit);
			if (!look.plain()) return (int) Theme.DISPLAY_SCALE * w + Theme.NOTE_GAP + u;
			w += textWidth.applyAsInt(title + ":") + PlainLayout.GAP * 2 + u;
			return status == null ? w : w + PlainLayout.GAP + textWidth.applyAsInt(status);
		}
	}

	private record ReservedRow(int labelOffset, String label, String note, String value) implements Reserved {
		@Override
		public int width(ToIntFunction<String> textWidth, Look look) {
			if (look.plain()) {
				int w = textWidth.applyAsInt(label + ":") + PlainLayout.GAP + textWidth.applyAsInt(value);
				return note == null ? w : w + PlainLayout.GAP + textWidth.applyAsInt(note);
			}
			int w = labelOffset + textWidth.applyAsInt(label) + Theme.LABEL_GAP + textWidth.applyAsInt(value);
			return note == null ? w : w + textWidth.applyAsInt(note) + Theme.NOTE_GAP;
		}
	}

	/** {@link #reserve} for a row with a class-colour dot ({@link Row#dot}) and no note. */
	public Panel reserveDotted(String label, String value) {
		return reserveDotted(label, null, value);
	}

	/** {@link #reserve} for a row with a class-colour dot ({@link Row#dot}); {@code note} is {@code null} for none. */
	public Panel reserveDotted(String label, String note, String value) {
		return reserve(Theme.DOT + Theme.DOT_GAP, label, note, value);
	}

	/** Whether a counted value or a bar is still moving at the last {@link #now} (the HUD keeps redrawing anyway). */
	public boolean counting() {
		if (statusRow.counting && statusRow.tween.animating(now)) return true;
		if (heroShown && heroRow.counting && heroRow.tween.animating(now)) return true;
		for (int i = 0; i < rowCount; i++) {
			Row r = rows.get(i);
			if (r.counting && r.tween != null && r.tween.animating(now)) return true;
			if (r.bar && r.barTween.animating(now)) return true;
		}
		return false;
	}

	/** How this panel is laid out; everything below about slab, header, flame, big number and rows is for {@link Look#CRYPTLIGHT}. */
	public Look look() {
		return look;
	}

	/** Every text of a panel in a {@link Look#plain} look (valid after {@link #layout()}). */
	public void texts(PlainLayout.TextSink out) {
		PlainLayout.texts(this, out);
	}

	String plainTitle() {
		return plainTitle.of(title);
	}

	/** Title ({@code colon}: as a plain line starts), status and column name. */
	void measureHeader(ToIntFunction<String> textWidth, boolean colon) {
		if (title == null) titleW.none();
		else titleW.of(colon ? plainTitle() : title, textWidth);
		if (status != null) statusW.of(status, textWidth);
		if (columnName != null) columnNameW.of(columnName, textWidth);
	}

	int titleWidth() {
		return titleW.width;
	}

	int widestTail() {
		return widestTail;
	}

	void widestTail(int tail) {
		widestTail = tail;
	}

	public int width() {
		return width;
	}

	public int height() {
		return height;
	}

	/** The height to choose a spot by: {@link #height()}, or the one with all of {@link #keepRows} (valid after {@link #layout()}). */
	public int roomHeight() {
		return roomHeight;
	}

	public Sigil sigil() {
		return sigil;
	}

	public boolean gold() {
		return gold;
	}

	/** The big number, or {@code null} for a panel without one. */
	public Row hero() {
		return heroShown ? heroRow : null;
	}

	public String title() {
		return title;
	}

	public String status() {
		return status;
	}

	public int statusColour() {
		return statusColour;
	}

	/** Measured status width (valid after {@link #layout()}). */
	public int statusWidth() {
		return status == null ? 0 : statusW.width;
	}

	public String columnName() {
		return columnName;
	}

	/** Measured width of {@link #columnName()} (valid after {@link #layout()}); 0 without one. */
	public int columnNameWidth() {
		return columnName == null ? 0 : columnNameW.width;
	}

	public int rowCount() {
		return rowCount;
	}

	public Row rowAt(int i) {
		if (i < 0 || i >= rowCount) throw new IndexOutOfBoundsException(i);
		return rows.get(i);
	}

	/** Left edge of content, relative to the panel. */
	public int contentX() {
		return Theme.ACCENT_BAR + Theme.PAD_X;
	}

	/** Right edge of content (values right-align here), relative to the panel. */
	public int contentRight() {
		return width - Theme.PAD_X;
	}

	/** Right edge of the rows' {@link Row#column} texts, relative to the panel (valid after {@link #layout()}). */
	public int columnRight() {
		return contentRight() - widestTail - Theme.LABEL_GAP;
	}

	/**
	 * Top of the stone, relative to the panel: 0, since the header has no sigil standing above it. Kept as a method so the drawing code says where the slab starts.
	 */
	public int slabY() {
		return 0;
	}

	/** Header title left, relative to the panel: where the rows' labels start, so the title lines up with them. */
	public int titleX() {
		return contentX();
	}

	/** Header text top, relative to the panel. */
	public int headerY() {
		return slabY() + Theme.PAD_Y;
	}

	/** The dark line below the header, relative to the panel. */
	public int seamY() {
		return slabY() + Theme.LINTEL_HEIGHT;
	}

	/** Top of the big number, relative to the panel. */
	public int heroY() {
		return title != null ? seamY() + 1 + Theme.PAD_Y : Theme.PAD_Y;
	}

	/** Left edge of the big number's unit, relative to the panel (valid after {@link #layout()}); stays put while it counts. */
	public int heroUnitX() {
		return contentX() + (int) Theme.DISPLAY_SCALE * heroRow.valueRoom + Theme.NOTE_GAP;
	}

	/** Top of row {@code i}, relative to the panel. */
	public int rowY(int i) {
		int y = heroY();
		if (heroShown) y += Theme.HERO_HEIGHT + Theme.PAD_Y;
		for (int above = 0; above < i; above++) y += rows.get(above).height() + Theme.ROW_GAP;
		return y;
	}

	/** The shade line and the border at a slab's bottom. */
	private static final int SLAB_FOOT = 2;

	/** One label … value line. Reused across frames; don't keep references beyond the panel's lifetime. */
	public static final class Row {
		private final Panel panel;
		private String label;
		private String value;
		private int valueColour;
		private int labelColour;
		private int dot;
		private DotShape dotShape = DotShape.SOLID;
		private String note;
		private int noteColour;
		private String column;
		private int columnColour;
		private String widestValue;
		private final Colon plainLabel = new Colon();
		private final Measured labelW = new Measured();
		private final Measured valueW = new Measured();
		private final Measured noteW = new Measured();
		private final Measured columnW = new Measured();
		/** Measured extents: content left to the label's end, and the note's left to the value's right. */
		private int labelEnd;
		private int tail;
		/** Width the value has or will have: its final text while it counts, or a longer one reserved. */
		private int valueRoom;
		private final Measured reserveW = new Measured();
		private final Measured widestW = new Measured();
		/** Counted value (docs/DESIGN.md "Motion"): the number eases to its target, text = prefix + number + suffix. */
		private boolean counting;
		/** This row counted last build too, with the same label: a change may count instead of jump. */
		private boolean sameSubject;
		private Tween tween;
		private String prefix;
		private String suffix;
		private int target;
		/** prefix + target + suffix: the final text, and the width every in-between number is laid out in. */
		private String finalText;
		/** A progress bar instead of text ({@link Panel#bar}). */
		private boolean bar;
		/** Whether this place held a bar last build too, so that its fill may move on from there. */
		private boolean sameBar;
		private Tween barTween;
		private int barColour;
		private int shownNumber;
		private String shownText;

		private Row(Panel panel) {
			this.panel = panel;
		}

		/** New content, with nothing left of the old; a number under the same label may count on from the old one. */
		private void start(String label, String value) {
			sameSubject = counting && Objects.equals(this.label, label);
			counting = false;
			sameBar = bar;
			bar = false;
			this.label = label;
			this.value = value;
			valueColour = Theme.TEXT_PRIMARY;
			labelColour = Theme.TEXT_SECONDARY;
			dot = 0;
			dotShape = DotShape.SOLID;
			note = null;
			column = null;
			widestValue = null;
		}

		private void startBar(double fraction, int colour) {
			if (barTween == null) barTween = new Tween(panel.motion != null ? panel.motion : NO_MOTION, fraction);
			if (panel.motion != null && sameBar && !panel.snapCounts) barTween.target(fraction, panel.now);
			else barTween.snap(fraction);
			bar = true;
			barColour = colour;
		}

		/** Whether this is a progress bar, which has no label, value or dot. */
		public boolean isBar() {
			return bar;
		}

		/** How much of the bar burns at the panel's current time, 0..1. */
		public double barFill() {
			return barTween.value(panel.now);
		}

		public int barColour() {
			return barColour;
		}

		/** Height of the row without the gap below it. */
		private int height() {
			return bar ? Theme.BAR_HEIGHT + Theme.ROW_GAP : Theme.LINE_HEIGHT;
		}

		/**
		 * A number that counts from the row's previous number to {@code n} (docs/DESIGN.md "Motion"), shown as {@code prefix + n +
		 * suffix} ("▲ 5", "45%", "31/38"). Its width is reserved for the final text, so nothing jitters while it moves.
		 * Jumps instead of counting when the panel has no {@link Panel#motion}, the row was unknown or had another label
		 * last build, or after {@link Panel#resetWidth()}. Rebuilding with the same number restarts nothing.
		 */
		public Row count(int n, String prefix, String suffix) {
			boolean textChanged = !counting(n, prefix, suffix);
			if (tween == null) tween = new Tween(panel.motion != null ? panel.motion : NO_MOTION, n);
			boolean animate = panel.motion != null && sameSubject && !panel.snapCounts;
			if (animate) tween.target(n, panel.now);
			else tween.snap(n);
			if (textChanged) {
				this.prefix = prefix;
				this.suffix = suffix;
				this.target = n;
				this.finalText = prefix + n + suffix;
				this.shownText = null;
			}
			counting = true;
			value = finalText;
			return this;
		}

		/**
		 * {@link #count} towards a target: "31/45", plain below it, {@link Theme#success} from it on, with ▲ in colourblind
		 * mode ("▲ 45/45").
		 */
		public Row countTo(int n, int target, boolean colourblind) {
			boolean met = n >= target;
			count(n, met ? Theme.verdictPrefix(true, colourblind) : "", "/" + target);
			return met ? valueColour(Theme.verdict(true, colourblind)) : this;
		}

		private boolean counting(int n, String prefix, String suffix) {
			return finalText != null && n == target && prefix.equals(this.prefix) && suffix.equals(this.suffix);
		}

		/** Puts the number for the panel's current time into the value; builds a string only when it changes. */
		void refreshCount() {
			if (!counting) return;
			int n = (int) Math.round(tween.value(panel.now));
			if (n == target) {
				value = finalText;
				return;
			}
			if (shownText == null || n != shownNumber) {
				shownNumber = n;
				shownText = prefix + n + suffix;
			}
			value = shownText;
		}

		/** Replaces the value ({@code null} for unknown); for rows whose value depends on how it is styled. */
		public Row value(String value) {
			this.value = value;
			this.counting = false;
			return this;
		}

		/** Colour of the value (a semantic or class colour); default {@link Theme#TEXT_PRIMARY}. */
		public Row valueColour(int argb) {
			this.valueColour = argb;
			return this;
		}

		/**
		 * A short coloured note drawn just left of the value (e.g. a signed delta vs PB, docs/DESIGN.md "Type and spacing");
		 * {@code null} for none.
		 */
		public Row note(String note, int argb) {
			this.note = note;
			this.noteColour = argb;
			return this;
		}

		/** Keeps room for {@code widest}, a longer value this row may change to (docs/DESIGN.md "Principles"). */
		public Row reserve(String widest) {
			this.widestValue = widest;
			return this;
		}

		/**
		 * An extra value in a column of its own between the label and the note, right-aligned across the panel's rows
		 * (docs/DESIGN.md "Table"); {@code null} for none.
		 */
		public Row column(String text, int argb) {
			this.column = text;
			this.columnColour = argb;
			return this;
		}

		public String column() {
			return column;
		}

		public int columnColour() {
			return columnColour;
		}

		/** Measured column text width (valid after the panel's layout); 0 without one. */
		public int columnWidth() {
			return column == null ? 0 : columnW.width;
		}

		public String note() {
			return note;
		}

		public int noteColour() {
			return noteColour;
		}

		/** Measured note width (valid after the panel's layout); 0 without a note. */
		public int noteWidth() {
			return note == null ? 0 : noteW.width;
		}

		/**
		 * Colour of the label; default {@link Theme#TEXT_SECONDARY}. Only for a row whose label <em>is</em> the subject
		 * (a teammate's name, dimmed to {@link Theme#TEXT_MUTED} while they're dead).
		 */
		public Row labelColour(int argb) {
			this.labelColour = argb;
			return this;
		}

		public int labelColour() {
			return labelColour;
		}

		/** A class-colour dot before the label; {@code 0} for none. */
		public Row dot(int argb) {
			this.dot = argb;
			return this;
		}

		public String label() {
			return label;
		}

		/** The value to draw: {@link Theme#UNKNOWN} when unknown. */
		public String shownValue() {
			return value == null ? Theme.UNKNOWN : value;
		}

		/** The colour to draw the value in: muted when unknown. */
		public int shownColour() {
			return value == null ? Theme.TEXT_MUTED : valueColour;
		}

		public int dot() {
			return dot;
		}

		/** A dot in the shape of what it stands for ({@link DotShape}); solid unless set. */
		public Row dotShape(DotShape shape) {
			this.dotShape = shape;
			return this;
		}

		public DotShape dotShape() {
			return dotShape;
		}

		/** Label x offset from the content left (after the dot, if any). */
		public int labelOffset() {
			return dot != 0 ? Theme.DOT + Theme.DOT_GAP : 0;
		}

		/** Measured value width (valid after the panel's layout). */
		public int valueWidth() {
			return valueW.width;
		}

		int measure(ToIntFunction<String> textWidth) {
			int lw = measureParts(textWidth, false);
			return labelEnd + (lw > 0 ? Theme.LABEL_GAP : 0) + tail;
		}

		/** The row as a line of a plain look, its label with a colon or not. */
		int measurePlain(ToIntFunction<String> textWidth, boolean colon) {
			int lw = measureParts(textWidth, colon);
			return lw + (lw > 0 ? PlainLayout.GAP : 0) + tail;
		}

		/** Returns the width of the label alone. */
		private int measureParts(ToIntFunction<String> textWidth, boolean colon) {
			if (label == null || label.isEmpty()) labelW.none();
			else labelW.of(colon ? plainLabel() : label, textWidth);
			int vw = valueW.of(shownValue(), textWidth);
			if (counting) vw = Math.max(vw, reserveW.of(finalText, textWidth));
			if (widestValue != null) vw = Math.max(vw, widestW.of(widestValue, textWidth));
			int nw = note == null ? 0 : noteW.of(note, textWidth) + Theme.NOTE_GAP;
			labelEnd = labelOffset() + labelW.width;
			tail = nw + vw;
			valueRoom = vw;
			return labelW.width;
		}

		int measureColumn(ToIntFunction<String> textWidth) {
			return column == null ? 0 : columnW.of(column, textWidth);
		}

		String plainLabel() {
			return plainLabel.of(label);
		}

		int labelWidth() {
			return labelW.width;
		}

		int tail() {
			return tail;
		}

		int valueRoom() {
			return valueRoom;
		}
	}

	/** "Label:", built again only for another label. */
	private static final class Colon {
		private String text;
		private String withColon;

		String of(String s) {
			if (s != text) {
				text = s;
				withColon = s + ":";
			}
			return withColon;
		}
	}

	private static final UiPrefs NO_MOTION = UiPrefs.fixed(true, false);

	/** Width of the last string measured, re-measured only when a different string instance or another font comes in. */
	private static final class Measured {
		private String text;
		private Object font;
		private int width;

		int of(String s, ToIntFunction<String> textWidth) {
			if (s != text || font != FontVersion.current()) {
				text = s;
				font = FontVersion.current();
				width = textWidth.applyAsInt(s);
			}
			return width;
		}

		void none() {
			text = null;
			width = 0;
		}
	}
}
