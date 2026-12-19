package dev.dungeonkit.ui.terminal;

import dev.dungeonkit.core.terminal.TerminalColour;
import dev.dungeonkit.core.terminal.board.Board.Face;
import dev.dungeonkit.core.terminal.board.Board.Status;
import dev.dungeonkit.core.terminal.board.Board.Tile;
import dev.dungeonkit.ui.Look;
import dev.dungeonkit.ui.MenuColours;
import dev.dungeonkit.ui.Theme;

/**
 * What each part of a terminal board looks like in a {@link Look} (docs/DESIGN.md "Terminal board", per theme): the colours
 * and the label of a tile, and where the header's sigil and text go. Pure; {@code UiDraw.terminalBoard} draws it.
 */
public final class BoardPaint {
	/** Space between the heading and the progress. */
	public static final int HEADER_GAP = 8;
	/** A tile at least this big shows its label at twice the size. */
	public static final int BIG_LABEL_TILE = 26;
	/** The done mark on a tile with nothing else to say. */
	public static final String DONE_MARK = "✔";
	/** On the on-time button at the moment to click it. */
	public static final String NOW_MARK = "GO";
	/** Alpha factors of on-time lanes done (sunk) and to come (hollow): {@link #track}. */
	static final float LANE_DONE_FILL = 0.4f, LANE_DONE_EDGE = 0.15f, LANE_COMING_FILL = 0.15f, LANE_COMING_EDGE = 0.8f;

	private BoardPaint() {}

	/**
	 * One tile in one look.
	 *
	 * @param fill the tile's face
	 * @param edge its 1 px edge
	 * @param glow a 1 px glow outside the edge, 0 for none (only Cryptlight, on the tile to click now; Orbit's square tiles have none)
	 * @param label what is written on it, "" for nothing
	 * @param labelColour the label's colour, readable on {@code fill}
	 */
	public record TilePaint(int fill, int edge, int glow, String label, int labelColour) {
		/** The same with its edge in {@code colour} and no glow: a wrong click's flash. */
		public TilePaint flashed(int colour) {
			return new TilePaint(fill, colour, 0, label, labelColour);
		}
	}

	/**
	 * {@code before} on its way to {@code after} ({@code t} 0 to 1): a tile easing into its done look. The label is the new
	 * one at once; only the colours move.
	 */
	public static TilePaint between(TilePaint before, TilePaint after, float t) {
		return new TilePaint(Theme.mix(before.fill(), after.fill(), t), Theme.mix(before.edge(), after.edge(), t),
				before.glow() == 0 ? 0 : Theme.fade(before.glow(), 1f - t), after.label(),
				Theme.mix(before.labelColour(), after.labelColour(), t));
	}

	/**
	 * The tile as drawn with "Solution marks" {@code marks} on or off. Off leaves only what the chest itself shows: an order
	 * number, a letter, an item's colour, a lime or red pane, an item with its glint; the tiles to click now or next, the
	 * items that aren't answers, and a same-colour pane's clicks and target all look like any other tile.
	 */
	public static Tile shown(Tile t, boolean marks) {
		if (marks) return t;
		if (t.face() == Face.CLICKS) return as(t, Face.COLOUR, Status.TODO);
		if (t.face() == Face.PLAIN || t.face() == Face.MARK) return t;
		// The chest shows the live lane, its lime pane and its lime button; "now" and the target cell are ours.
		if (t.face() == Face.LANE || t.face() == Face.BUTTON) {
			Tile plain = t.status() == Status.NEXT ? as(t, t.face(), Status.AHEAD) : t;
			return t.face() == Face.LANE && plain.number() != 0 ? untargeted(plain) : plain;
		}
		return switch (t.status()) {
			case NEXT, AHEAD, WRONG -> as(t, t.face(), Status.TODO);
			case TODO, DONE, IDLE -> t;
		};
	}

	/** {@code t} with another face and status, everything else kept. */
	public static Tile as(Tile t, Face face, Status status) {
		return new Tile(t.item(), t.col(), t.row(), face, status,
				face == Face.CLICKS || face == Face.NUMBER || face == Face.LANE ? t.number() : 0, t.letter(), t.colour(),
				status == Status.AHEAD ? Math.max(1, t.rank()) : 0, t.pending());
	}

	/** {@code t} with {@link Tile#number} 0: an on-time lane cell that no longer says it is the target. */
	static Tile untargeted(Tile t) {
		return new Tile(t.item(), t.col(), t.row(), t.face(), t.status(), 0, t.letter(), t.colour(), t.rank(),
				t.pending());
	}

	/**
	 * How wide the header's text is: what {@link BoardLayout#of} keeps the frame at least as wide as. No sigil in any look
	 * (a menu header is a label, not an icon row).
	 */
	public static int headerWidth(int headingW, int progressW) {
		return headingW + (progressW > 0 ? HEADER_GAP + progressW : 0);
	}

	/** The heading's colour: the accent in Vigil (docs/DESIGN.md "Terminal board"), the primary text elsewhere. */
	public static int headingColour(Look look) {
		return look.flat() && !look.plain() ? look.paint(Theme.ACCENT) : look.text(Theme.TEXT_PRIMARY);
	}

	/** {@code tile} in {@code look}, with the mouse over it or not. */
	public static TilePaint tile(Look look, Tile tile, boolean hover) {
		if (tile.face() == Face.MARK || tile.face() == Face.LANE) return track(look, tile, hover);
		MenuColours m = MenuColours.of(look);
		int accent = look.paint(Theme.ACCENT);
		boolean coloured = tile.colour().isPresent() && (tile.face() == Face.COLOUR || tile.face() == Face.CLICKS);
		int base = coloured ? dye(tile.colour().get()) : m.inset();
		int fill = base, edge = m.border(), glow = 0;
		Status s = tile.status();
		switch (s) {
			case NEXT -> {
				if (!coloured) fill = Theme.mix(base, accent, 0.35f);
				edge = accent;
				if (!look.plain() && !look.flat() && !look.square()) glow = Theme.tint(accent);
			}
			case AHEAD -> {
				if (!coloured) fill = Theme.mix(base, accent, 0.15f);
				edge = Theme.mix(m.border(), accent, tile.rank() <= 1 ? 0.6f : 0.35f);
			}
			case DONE -> {
				fill = Theme.fade(base, coloured ? 0.45f : 0.3f);
				edge = Theme.fade(m.border(), 0.5f);
			}
			case WRONG -> {
				fill = Theme.fade(base, coloured ? 0.3f : 0.5f);
				edge = Theme.fade(m.border(), 0.5f);
			}
			case TODO, IDLE -> {}
		}
		if (tile.pending()) fill = Theme.mix(fill, m.scrim() | 0xFF000000, 0.5f);
		if (hover && s != Status.NEXT) edge = m.borderHover();
		String label = label(tile);
		int labelColour = coloured ? onDye(fill) : labelColour(look, s, tile.pending());
		return new TilePaint(fill, edge, glow, label, labelColour);
	}

	/**
	 * The on-time track (docs/DESIGN.md "Terminal board"): the magenta marks over and under the lane in the game's magenta, the
	 * moving pane in the game's lime (with the accent edge, and Cryptlight's glow, at the moment), the live lane's cell in
	 * the target column tinted magenta, the other live cells the inset, lanes done sunk (a faint fill, almost no edge), lanes to
	 * come hollow (the edge with hardly a fill), so the two read apart at a glance. The
	 * game's colours stand for the panes, like {@link #dye}. Nothing is written on them.
	 */
	static TilePaint track(Look look, Tile tile, boolean hover) {
		MenuColours m = MenuColours.of(look);
		int accent = look.paint(Theme.ACCENT);
		int magenta = dye(TerminalColour.MAGENTA);
		int fill = m.inset(), edge = m.border(), glow = 0;
		if (tile.face() == Face.MARK) {
			fill = magenta;
			edge = Theme.mix(m.border(), magenta, 0.6f);
		} else {
			switch (tile.status()) {
				case NEXT, AHEAD -> {
					fill = dye(TerminalColour.LIME);
					boolean now = tile.status() == Status.NEXT;
					edge = now ? accent : Theme.mix(m.border(), fill, 0.5f);
					if (now && !look.plain() && !look.flat() && !look.square()) glow = Theme.tint(accent);
				}
				case TODO -> {
					if (tile.number() != 0) {
						fill = Theme.mix(m.inset(), magenta, 0.3f);
						edge = Theme.mix(m.border(), magenta, 0.7f);
					}
				}
				case DONE -> {
					fill = Theme.fade(m.inset(), LANE_DONE_FILL);
					edge = Theme.fade(m.border(), LANE_DONE_EDGE);
				}
				case IDLE -> {
					fill = Theme.fade(m.inset(), LANE_COMING_FILL);
					edge = Theme.fade(m.border(), LANE_COMING_EDGE);
				}
				case WRONG -> {}
			}
		}
		if (tile.pending()) fill = Theme.mix(fill, m.scrim() | 0xFF000000, 0.5f);
		if (hover) edge = m.borderHover();
		return new TilePaint(fill, edge, glow, "", look.text(Theme.TEXT_SECONDARY));
	}

	/** What a tile says: its number, letter or clicks; a done mark where it has nothing else; else nothing. */
	public static String label(Tile t) {
		return switch (t.face()) {
			case NUMBER -> Integer.toString(t.number());
			case LETTER -> t.letter();
			case CLICKS -> t.status() == Status.DONE ? DONE_MARK : Integer.toString(t.number());
			case COLOUR, PLAIN -> t.status() == Status.DONE ? DONE_MARK : "";
			case BUTTON -> t.status() == Status.DONE ? DONE_MARK : t.status() == Status.NEXT ? NOW_MARK : "";
			case MARK, LANE -> "";
		};
	}

	/**
	 * Whether a board's labels are drawn at twice the size: on a big tile, when the widest of them ({@code labelW}) fits with
	 * 2 px each side.
	 */
	public static boolean bigLabel(int tile, int labelW) {
		return tile >= BIG_LABEL_TILE && labelW * 2 <= tile - 4;
	}

	private static int labelColour(Look look, Status s, boolean pending) {
		if (pending) return look.text(Theme.TEXT_MUTED);
		return switch (s) {
			case NEXT, AHEAD -> look.text(Theme.TEXT_PRIMARY);
			case TODO, IDLE -> look.text(Theme.TEXT_SECONDARY);
			// Done and wrong step back: half the muted text, so a done number reads as gone.
			case DONE, WRONG -> Theme.fade(look.text(Theme.TEXT_MUTED), 0.5f);
		};
	}

	/** Black or white, whichever reads on {@code fill}. */
	static int onDye(int fill) {
		int r = fill >> 16 & 0xFF, g = fill >> 8 & 0xFF, b = fill & 0xFF;
		return 0.299 * r + 0.587 * g + 0.114 * b > 140 ? 0xFF1A1A1A : 0xFFFFFFFF;
	}

	/**
	 * The colour of an item of {@code c}: the game's dye colours, standing for the item in the world like {@link
	 * Theme#SAMPLE_WORLD}, so they don't follow the theme.
	 */
	public static int dye(TerminalColour c) {
		return switch (c) {
			case WHITE -> 0xFFF9FFFE;
			case ORANGE -> 0xFFF9801D;
			case MAGENTA -> 0xFFC74EBD;
			case LIGHT_BLUE -> 0xFF3AB3DA;
			case YELLOW -> 0xFFFED83D;
			case LIME -> 0xFF80C71F;
			case PINK -> 0xFFF38BAA;
			case GRAY -> 0xFF474F52;
			case LIGHT_GRAY -> 0xFF9D9D97;
			case CYAN -> 0xFF169C9C;
			case PURPLE -> 0xFF8932B8;
			case BLUE -> 0xFF3C44AA;
			case BROWN -> 0xFF835432;
			case GREEN -> 0xFF5E7C16;
			case RED -> 0xFFB02E26;
			case BLACK -> 0xFF1D1D21;
		};
	}
}
