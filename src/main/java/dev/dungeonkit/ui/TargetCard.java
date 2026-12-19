package dev.dungeonkit.ui;

import java.util.function.ToIntFunction;

/**
 * The target card's own form (docs/DESIGN.md "Target card"): a dark plate with no border, no header and no
 * box inside it; for a teammate, on the left a {@value #PICTURE} px square with their face (who it is, at a glance, as in the
 * tab list); a mob or boss has no picture (it would be the same on every mob). Then the name and
 * under it a health bar with the number in the middle of it, or one line instead of the bar when there is no share to show (a
 * teammate's class and level, a health without a maximum, why there is none). A plain look (Competitive) has no picture and no
 * plate of its own beyond the look's rectangle: name, bar and number only.
 *
 * <p>A {@link Panel} carries it ({@link Panel#card}), so the HUD editor, the config card and the live renderer place and fade it
 * like any panel; {@code UiDraw} draws it. Content is set when the target changes, layout measures it; nothing here allocates.
 */
public final class TargetCard {
	/** The face: {@link Theme#SIGIL}, a skin's 8 × 8 face at 2 px a texel. */
	public static final int PICTURE = Theme.SIGIL;
	/** Plate padding, left and right, top and bottom, in a slab look. */
	static final int PAD_X = 4, PAD_Y = 3;
	/** Between the picture and the text column. */
	static final int PICTURE_GAP = 4;
	/** A line of text: the glyphs and the row under them for descenders. */
	static final int TEXT_LINE = 9;
	/** The bar: a line of digits with a pixel above and below. */
	public static final int BAR_HEIGHT = 9;
	/** The bar is never narrower, so a short name doesn't make a stub of it. */
	static final int MIN_BAR = 60;
	/** At least this much of the bar on either side of its number. */
	static final int NUMBER_ROOM = 6;

	private final ToIntFunction<String> textWidth;

	private String name = "";
	private int nameColour = Theme.TEXT_PRIMARY;
	private boolean hasFace;
	private int face;
	private Sigil sigil = Sigil.PARTY;
	private double fill = -1;
	private int barColour = Theme.INFO;
	private String number = "";
	private int numberColour = Theme.TEXT_PRIMARY;
	private String line;
	private int lineColour = Theme.TEXT_SECONDARY;

	private boolean picture;
	private int width;
	private int height;
	private int textX;
	private int nameY;
	private int barY;
	private int barWidth;
	private int numberX;
	private int pictureX;
	private int pictureY;

	public TargetCard(ToIntFunction<String> textWidth) {
		this.textWidth = textWidth;
	}

	/** Name over everything else, in {@code colour}. */
	public TargetCard name(String name, int colour) {
		this.name = name == null ? "" : name;
		this.nameColour = colour;
		return this;
	}

	/** No picture: a mob or a boss, whose name and colour say what it is. */
	public TargetCard noFace() {
		this.hasFace = false;
		return this;
	}

	/**
	 * The picture: the face of the player with entity id {@code entityId} (any int: ids can be negative) while the world has
	 * them, else {@code sigil} (a teammate whose skin isn't there; the space is theirs either way).
	 */
	public TargetCard face(int entityId, Sigil sigil) {
		this.hasFace = true;
		this.face = entityId;
		this.sigil = sigil;
		return this;
	}

	/** A bar {@code fill} (0..1, clamped) full in {@code colour}, with {@code number} in its middle. */
	public TargetCard bar(double fill, int colour, String number, int numberColour) {
		this.fill = Math.clamp(fill, 0.0, 1.0);
		this.barColour = colour;
		this.number = number == null ? "" : number;
		this.numberColour = numberColour;
		this.line = null;
		return this;
	}

	/** One line of text where the bar would be, for a target with no share to show. */
	public TargetCard line(String text, int colour) {
		this.line = text == null ? "" : text;
		this.lineColour = colour;
		this.fill = -1;
		this.number = "";
		return this;
	}

	/** Measures it for {@code look}; call after setting content, before drawing. */
	public TargetCard layout(Look look) {
		boolean slab = !look.plain();
		picture = hasFace && slab;
		int padX = slab ? PAD_X : PlainLayout.PAD_X, padY = slab ? PAD_Y : PlainLayout.PAD_Y;
		textX = padX + (picture ? PICTURE + PICTURE_GAP : 0);
		int column = textWidth.applyAsInt(name);
		if (hasBar()) {
			barWidth = Math.max(MIN_BAR, textWidth.applyAsInt(number) + 2 * NUMBER_ROOM);
			column = Math.max(column, barWidth);
			// The bar runs to the column's end: as wide as the name when that is wider.
			barWidth = column;
			numberX = textX + (barWidth - textWidth.applyAsInt(number) + 1) / 2;
		} else {
			column = Math.max(column, textWidth.applyAsInt(line));
			barWidth = 0;
		}
		nameY = padY;
		barY = nameY + TEXT_LINE;
		int columnHeight = TEXT_LINE + BAR_HEIGHT;
		width = textX + column + padX;
		height = padY * 2 + columnHeight;
		pictureX = padX;
		pictureY = padY + (columnHeight - PICTURE) / 2;
		return this;
	}

	public boolean hasBar() {
		return fill >= 0;
	}

	/** Whether a teammate's face (or, without their skin, their sigil) is drawn: never for a mob, never in a plain look. */
	public boolean hasPicture() {
		return picture;
	}

	public String name() {
		return name;
	}

	public int nameColour() {
		return nameColour;
	}

	/** Whether the picture is a player's face ({@link #face()}) rather than only the sigil. */
	public boolean hasFace() {
		return hasFace;
	}

	/** Entity id of the player whose face to draw; only with {@link #hasFace()}. */
	public int face() {
		return face;
	}

	public Sigil sigil() {
		return sigil;
	}

	public double fill() {
		return fill;
	}

	public int barColour() {
		return barColour;
	}

	public String number() {
		return number;
	}

	public int numberColour() {
		return numberColour;
	}

	/** The line instead of the bar, {@code null} while there is a bar. */
	public String line() {
		return line;
	}

	public int lineColour() {
		return lineColour;
	}

	public int width() {
		return width;
	}

	public int height() {
		return height;
	}

	public int textX() {
		return textX;
	}

	public int nameY() {
		return nameY;
	}

	/** Top of the bar, and of the line that stands in for it (one pixel lower, as the number in a bar). */
	public int barY() {
		return barY;
	}

	public int barWidth() {
		return barWidth;
	}

	public int numberX() {
		return numberX;
	}

	/** Top of the digits in the bar, and of the line. */
	public int numberY() {
		return barY + 1;
	}

	public int pictureX() {
		return pictureX;
	}

	public int pictureY() {
		return pictureY;
	}
}
