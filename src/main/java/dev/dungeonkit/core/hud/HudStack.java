package dev.dungeonkit.core.hud;

import java.util.Arrays;

/**
 * The default top-left column. Elements whose default position is {@link #COLUMN} and that the player hasn't moved
 * don't each get a hand-computed y offset: they flow down the column in draw order, each {@code gap} px below the
 * one before, so a hidden or turned-off element leaves no hole. When the next element would reach into the chat
 * ({@link #CHAT_RESERVE} px above the bottom of the screen), a new column starts to the right of the widest element
 * in the current one, back at the top, or just below vanilla's boss bar if the column would reach under it or stand right
 * of it, where the game shows its effect icons. An element that is taller than the room left on its own
 * still goes at the top of a column.
 *
 * <p>An element that can't flow on (no room for another column, or its spot covers the crosshair, the hotbar or an
 * element already placed) goes to the first free spot beside or below what is there: in the left half of the screen, then
 * right of the chat, and between the two only if it must, because the next one may need that room. What gives way, in this order: the
 * column order, then the chat, and only when nothing is free the rest; staying on screen comes first.
 *
 * <p>An element that will be taller later in the run gets its spot as if it were already ({@link #place(int, int, int)}), so it never has to
 * go elsewhere. What stands below it moves up into the room it doesn't use yet, and down again when it grows.
 *
 * <p>An element that takes a bigger form for a while is placed at its usual size first; {@link #grow} then finds room for
 * the bigger one when all the others have their spots, so it never moves them.
 *
 * <p>Reused object for the per-frame HUD path: {@link #begin} once per frame, then {@link #place} per element, which
 * allocates nothing once it has seen the largest number of elements. Sizes are already scaled; the gap is in GUI px.
 */
public final class HudStack {
	/** The default position of every element that flows in the column: the top-left corner, 4 px in. */
	public static final HudPosition COLUMN = HudPosition.of(HudAnchor.TOP_LEFT, 4, 4);
	/**
	 * Space kept free at the bottom of the screen for the chat (GUI px): vanilla draws its unfocused chat ending 40 px
	 * above the bottom and 90 px tall at default chat settings, so its top is about 130 px above the bottom.
	 */
	public static final int CHAT_RESERVE = 130;
	/** Space kept between an element and the screen's right edge, the same as the column keeps on the left. */
	public static final int EDGE = 4;
	/** Right edge of vanilla's chat background at the default chat width (320 px of text plus 12 px of margins). */
	public static final int CHAT_WIDTH = 332;
	/** Vanilla's boss bar is 182 px wide, centred. */
	public static final int BOSS_BAR_HALF_WIDTH = 91;
	/**
	 * Where a column that reaches under the boss bar starts instead: one bar's name (y 3) and bar (y 12, 5 px) end at
	 * y 17, plus a 4 px margin, on the 4 px grid. Right of the bar the same height clears the first row of effect icons
	 * (24 px from y 1), because a panel's sigil stands 3 px above its stone.
	 */
	public static final int BELOW_BOSS_BAR = 24;
	/** Space kept free above the bottom for the hotbar and what sits on it: the armour row starts 49 px up. */
	public static final int HOTBAR_RESERVE = 50;
	/**
	 * Vanilla's hotbar is 182 px wide, centred; plus a 3 px margin on each side. With 4 the Party panel with its death counts
	 * (146 px) no longer fits right of it at GUI scale 4 on 1080p, and lands on the chat.
	 */
	public static final int HOTBAR_HALF_WIDTH = 94;
	/** Space kept free beside and below the screen's centre: half of vanilla's 15 px crosshair plus a 4 px margin. */
	public static final int CROSSHAIR_CLEARANCE = 12;
	/**
	 * Space kept free above the screen's centre. Less than at the sides, because vanilla's cross is only the middle 9 px of its
	 * texture: 4 px of air are left. With 12 the second-life timer has no room below the crystals at GUI scale 4.
	 */
	public static final int CROSSHAIR_ABOVE = 9;

	/** Spots worth trying that don't depend on the elements placed: from the left, and from the top. */
	private static final int FIXED_SPOTS = 5;
	private static final int FIXED_HEIGHTS = 3;
	private static final int EDGES = 4;

	private final int gap;
	private int screenW;
	private int screenH;
	private int bottom;
	private int columnX;
	private int nextY;
	private int columnWidth;
	private boolean columnEmpty;
	private int x;
	private int y;
	private int roomEnd;
	/** Left, top, right and bottom of every element placed this frame. */
	private int[] placed = new int[16 * EDGES];
	/** How far above its place in {@link #placed} each is drawn, and how much higher than there it ends. */
	private int[] rise = new int[16];
	private int[] endRise = new int[16];
	private int count;
	/** The element {@link #grow} is moving: its own old spot doesn't block it. */
	private int growing = -1;
	/** Room {@link #free} asks for at the right edge. */
	private int keep;
	/** The spot {@link #grow} found last covers nothing and is clear of the chat. */
	private boolean clear;
	/** The spot {@link #grow} found last covers nothing, the chat aside. */
	private boolean fits;

	/** The form {@link #growOrKeep} gave an element. */
	public enum Form { FULL, NARROW, USUAL }

	/** {@code gap}: space between stacked elements and between columns (docs/DESIGN.md "Type and spacing"). */
	public HudStack(int gap) {
		this.gap = gap;
	}

	/** True when an element at {@code position} flows in the column: it wasn't moved. Its scale may be its own; the others make room. */
	public static boolean flows(HudPosition position) {
		return position.anchor() == COLUMN.anchor() && position.x() == COLUMN.x() && position.y() == COLUMN.y();
	}

	/** Starts a frame on a screen of {@code screenW}×{@code screenH} GUI px. */
	public HudStack begin(int screenW, int screenH) {
		this.screenW = screenW;
		this.screenH = screenH;
		this.bottom = screenH - CHAT_RESERVE;
		count = 0;
		startColumn(COLUMN.x());
		return this;
	}

	private void startColumn(int left) {
		columnX = left;
		nextY = COLUMN.y();
		columnWidth = 0;
		columnEmpty = true;
	}

	/** Places the next element ({@code w}×{@code h}, scaled); read its spot from {@link #x()} and {@link #y()}. */
	public HudStack place(int w, int h) {
		return place(w, h, h);
	}

	/**
	 * {@link #place(int, int)} for an element that is {@code h} high now and will be up to {@code room} high. Every spot is chosen as if
	 * all of them had their room; only then does an element go up, by what those above it leave free.
	 */
	public HudStack place(int w, int h, int room) {
		int up = placeFull(w, Math.max(h, room));
		y -= up;
		rise[count - 1] = up;
		endRise[count - 1] = up + Math.max(0, room - h);
		return this;
	}

	/** Places by the full height, and returns how far up the element can go from there. */
	private int placeFull(int w, int h) {
		boolean full = !columnEmpty && nextY + h > bottom;
		if (full && columnX + columnWidth + gap + w <= screenW) {
			startColumn(columnX + columnWidth + gap);
			full = false;
		}
		x = Math.max(0, Math.min(columnX, screenW - w));
		if (columnEmpty && underTopRow(x, w)) nextY = BELOW_BOSS_BAR;
		y = nextY;
		// Taller than a column has room for, it would reach into the chat from the top of a new one: it looks for a spot like one that doesn't fit.
		if (full || !free(x, y, w, h) || inChat(x, y, w, h)) {
			if (findSpot(w, h, true) || (!free(x, y, w, h) && findSpot(w, h, false))) {
				startColumn(x); // the next one continues below this one
			} else {
				y = Math.min(y, Math.max(COLUMN.y(), screenH - h));
			}
		}
		nextY = y + h + gap;
		columnWidth = Math.max(columnWidth, w);
		columnEmpty = false;
		int up = roomAbove(w);
		remember(count++, w, h);
		return up;
	}

	/**
	 * How far the element at {@link #x}, {@link #y} can follow those above it, at the distance it has from them, which is less than
	 * the gap if its spot lines up with another column. Changes as smoothly as they do. Not into the boss bar's row or the crosshair, and 0 if nothing stands right above it.
	 */
	private int roomAbove(int w) {
		int top = 0;
		boolean follows = false;
		for (int n = 0; n < count; n++) {
			int i = n * EDGES;
			if (x >= placed[i + 2] || x + w <= placed[i] || placed[i + 1] >= y) continue;
			int distance = Math.min(gap, y - placed[i + 3]);
			follows |= placed[i + 3] + distance == y;
			top = Math.max(top, placed[i + 3] + distance - endRise[n]);
		}
		if (!follows) return 0;
		if (underTopRow(x, w)) top = Math.max(top, BELOW_BOSS_BAR);
		int midX = screenW / 2, belowCrosshair = screenH / 2 + CROSSHAIR_CLEARANCE;
		if (y >= belowCrosshair && x < midX + CROSSHAIR_CLEARANCE && x + w > midX - CROSSHAIR_CLEARANCE) {
			top = Math.max(top, belowCrosshair);
		}
		return Math.max(0, y - top);
	}

	/**
	 * Gives the {@code element}th one placed this frame (0 = first) a temporary size of {@code w}×{@code h}; read its spot
	 * from {@link #x()} and {@link #y()}. Call it after every {@link #place}. Its top-left corner stays where it is if the
	 * new size is free there and clear of the chat; otherwise the rules for an element that can't flow on apply. No other
	 * element moves.
	 */
	public HudStack grow(int element, int w, int h) {
		if (element < 0 || element >= count) throw new IndexOutOfBoundsException(element);
		growing = element;
		int left = placed[element * EDGES];
		y = placed[element * EDGES + 1];
		x = Math.max(0, Math.min(left, screenW - EDGE - w));
		boolean stays = free(x, y, w, h);
		// Flush with the edge only when the margin would push it onto its neighbour.
		int flush = Math.max(0, Math.min(left, screenW - w));
		if (!stays && flush != x && free(flush, y, w, h)) {
			x = flush;
			stays = true;
		}
		clear = stays && !inChat(x, y, w, h) || findSpot(w, h, true);
		fits = clear || stays || findSpot(w, h, false);
		if (!fits) y = Math.min(y, Math.max(COLUMN.y(), screenH - h));
		growing = -1;
		remember(element, w, h);
		return this;
	}

	/**
	 * {@link #grow} for a form that has a narrower one, too: that one is taken only if it finds a spot clear of everything,
	 * chat included, and the full one doesn't. Returns whether it was taken.
	 */
	public boolean grow(int element, int w, int h, int narrowW, int narrowH) {
		if (element < 0 || element >= count) throw new IndexOutOfBoundsException(element);
		int i = element * EDGES;
		int left = placed[i], top = placed[i + 1], right = placed[i + 2], end = placed[i + 3];
		grow(element, w, h);
		if (clear) return false;
		putBack(i, left, top, right, end);
		grow(element, narrowW, narrowH);
		if (clear) return true;
		putBack(i, left, top, right, end);
		grow(element, w, h);
		return false;
	}

	/**
	 * {@link #grow} for a form that can be left out, with a narrower version or none ({@code narrowW} &lt; 0). The full form where it is clear of
	 * everything, else the narrow one where that is, else whichever covers no element (the full one first); and when neither finds such a spot,
	 * the element keeps its usual size where it stands, rather than lie on another one. Read its spot from {@link #x()} and {@link #y()}.
	 */
	public Form growOrKeep(int element, int w, int h, int narrowW, int narrowH) {
		if (element < 0 || element >= count) throw new IndexOutOfBoundsException(element);
		int i = element * EDGES;
		int left = placed[i], top = placed[i + 1], right = placed[i + 2], end = placed[i + 3];
		if (narrowW < 0) {
			grow(element, w, h);
			if (fits) return Form.FULL;
		} else {
			if (grow(element, w, h, narrowW, narrowH)) return Form.NARROW;
			if (fits) return Form.FULL;
			putBack(i, left, top, right, end);
			grow(element, narrowW, narrowH);
			if (fits) return Form.NARROW;
		}
		putBack(i, left, top, right, end);
		x = left;
		y = top;
		roomEnd = end;
		return Form.USUAL;
	}

	private void putBack(int i, int left, int top, int right, int end) {
		placed[i] = left;
		placed[i + 1] = top;
		placed[i + 2] = right;
		placed[i + 3] = end;
	}

	/**
	 * Moves {@link #x} and {@link #y} to a free spot that lines up with the screen furniture or an element already
	 * placed. Clear of the chat: the first by {@link #rank}, then the topmost. With the chat given up: the rightmost, where
	 * the chat lines are least likely to reach. A spot that keeps {@link #EDGE} free at the right edge comes before one flush
	 * with it. Returns false, changing nothing, when there is none.
	 */
	private boolean findSpot(int w, int h, boolean clearOfChat) {
		keep = EDGE;
		boolean found = findSpotKeeping(w, h, clearOfChat);
		keep = 0;
		return found || findSpotKeeping(w, h, clearOfChat);
	}

	private boolean findSpotKeeping(int w, int h, boolean clearOfChat) {
		boolean found = false;
		int bestX = 0, bestY = 0;
		for (int i = 0; i < FIXED_SPOTS + 2 * count; i++) {
			int left = spotX(i, w);
			if (found && (clearOfChat ? rank(left) > rank(bestX) : left < bestX)) continue;
			for (int j = 0; j < FIXED_HEIGHTS + count; j++) {
				int top = spotY(j);
				if (found && left == bestX && top >= bestY) continue;
				if (!free(left, top, w, h) || (clearOfChat && inChat(left, top, w, h))) continue;
				found = true;
				bestX = left;
				bestY = top;
			}
		}
		if (found) {
			x = bestX;
			y = bestY;
		}
		return found;
	}

	/**
	 * Order of the spots clear of the chat, lowest first: the left half from the left, then right of the chat from the
	 * left, then what is between them from the right, which leaves the most room in the middle for the next one.
	 */
	private int rank(int left) {
		if (left < screenW / 2) return left;
		return left >= CHAT_WIDTH ? screenW + left : 3 * screenW - left;
	}

	private int spotX(int i, int w) {
		return switch (i) {
			case 0 -> COLUMN.x();
			case 1 -> screenW / 2 + CROSSHAIR_CLEARANCE;
			case 2 -> screenW / 2 + HOTBAR_HALF_WIDTH;
			case 3 -> CHAT_WIDTH;
			case 4 -> screenW - EDGE - w;
			default -> {
				int element = (i - FIXED_SPOTS) / 2 * EDGES;
				yield (i - FIXED_SPOTS) % 2 == 0 ? placed[element] : placed[element + 2] + gap;
			}
		};
	}

	private int spotY(int j) {
		return switch (j) {
			case 0 -> COLUMN.y();
			case 1 -> BELOW_BOSS_BAR;
			case 2 -> screenH / 2 + CROSSHAIR_CLEARANCE;
			default -> placed[(j - FIXED_HEIGHTS) * EDGES + 3] + gap;
		};
	}

	/** On screen and clear of the boss bar, crosshair, hotbar and every element already placed. */
	private boolean free(int left, int top, int w, int h) {
		int right = left + w, end = top + h;
		if (left < 0 || top < 0 || right > screenW - keep || end > screenH) return false;
		int midX = screenW / 2, midY = screenH / 2;
		if (top < BELOW_BOSS_BAR && underTopRow(left, w)) return false;
		if (end > screenH - HOTBAR_RESERVE && left < midX + HOTBAR_HALF_WIDTH && right > midX - HOTBAR_HALF_WIDTH) {
			return false;
		}
		if (left < midX + CROSSHAIR_CLEARANCE && right > midX - CROSSHAIR_CLEARANCE
				&& top < midY + CROSSHAIR_CLEARANCE && end > midY - CROSSHAIR_ABOVE) {
			return false;
		}
		for (int i = 0; i < count * EDGES; i += EDGES) {
			if (i == growing * EDGES) continue;
			if (left < placed[i + 2] && right > placed[i] && top < placed[i + 3] && end > placed[i + 1]) return false;
		}
		return true;
	}

	/** The chat's corner, down to the bottom of the screen: chat input opens there. */
	private boolean inChat(int left, int top, int w, int h) {
		return left < CHAT_WIDTH && top + h > bottom;
	}

	/** Reaches under the boss bar, or the effect icons that fill the top row right of it. */
	private boolean underTopRow(int left, int w) {
		return left + w > screenW / 2 - BOSS_BAR_HALF_WIDTH;
	}

	private void remember(int element, int w, int h) {
		int i = element * EDGES;
		if (i == placed.length) {
			placed = Arrays.copyOf(placed, placed.length * 2);
			rise = Arrays.copyOf(rise, rise.length * 2);
			endRise = Arrays.copyOf(endRise, endRise.length * 2);
		}
		placed[i] = x;
		placed[i + 1] = y;
		placed[i + 2] = x + w;
		placed[i + 3] = y + h;
		roomEnd = y + h;
	}

	/** Left edge of the element last placed. */
	public int x() {
		return x;
	}

	/** Top edge of the element last placed. */
	public int y() {
		return y;
	}

	/** Bottom edge of the room of the element last placed or grown; it ends there once all have their full height. */
	public int roomEnd() {
		return roomEnd;
	}
}
