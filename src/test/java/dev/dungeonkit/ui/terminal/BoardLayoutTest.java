package dev.dungeonkit.ui.terminal;

import static org.junit.jupiter.api.Assertions.*;

import dev.dungeonkit.core.hud.Rect;
import dev.dungeonkit.core.terminal.TerminalKind;
import dev.dungeonkit.core.terminal.board.Board;
import dev.dungeonkit.core.terminal.board.Boards;
import dev.dungeonkit.ui.Look;
import dev.dungeonkit.ui.Looks;
import dev.dungeonkit.ui.terminal.BoardLayout.Placed;
import java.util.ArrayList;
import java.util.List;
import java.util.stream.Stream;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;

class BoardLayoutTest {
	/** 1920×1080 at GUI scales 2, 3 and 4, and the smallest window (854×480 at scale 2). */
	private static final int[][] SCREENS = {{960, 540}, {640, 360}, {480, 270}, {427, 240}};
	private static final double[] SIZES = {BoardLayout.MIN_SIZE, 1, BoardLayout.DEFAULT_SIZE, BoardLayout.MAX_SIZE};
	/** A long header: "Select all light blue  12/12" is about 140 px wide. */
	private static final int HEADER_TEXT = 140;

	static Stream<Arguments> cases() {
		List<Arguments> out = new ArrayList<>();
		for (TerminalKind kind : TerminalKind.values()) {
			for (Look look : Looks.all()) out.add(Arguments.of(kind, look));
		}
		return out.stream();
	}

	@ParameterizedTest(name = "{0} in {1}")
	@MethodSource("cases")
	void fitsEveryScreenWithoutOverlapAtEverySize(TerminalKind kind, Look look) {
		Board board = Boards.board(kind);
		for (int[] screen : SCREENS) {
			for (double size : SIZES) {
				String where = kind + " " + look + " " + screen[0] + "x" + screen[1] + " size " + size;
				BoardLayout l = BoardLayout.of(board, look, screen[0], screen[1], size, HEADER_TEXT);
				Rect f = l.frame();
				assertTrue(f.x() >= BoardLayout.MARGIN && f.y() >= BoardLayout.MARGIN, where + ": " + f);
				assertTrue(f.right() <= screen[0] - BoardLayout.MARGIN && f.bottom() <= screen[1] - BoardLayout.MARGIN,
						where + ": " + f);
				assertTrue(l.tile() >= BoardLayout.MIN_TILE, where);
				assertEquals(board.tiles().size(), l.placed().size(), where);
				for (int i = 0; i < l.placed().size(); i++) {
					Rect a = l.placed().get(i).rect();
					assertTrue(inside(a, l.grid()) && inside(a, f), where + ": tile " + a + " outside");
					assertFalse(a.overlaps(l.header()), where + ": tile on the header");
					for (int j = i + 1; j < l.placed().size(); j++) {
						assertFalse(a.overlaps(l.placed().get(j).rect()), where + ": tiles overlap");
					}
				}
				assertTrue(f.w() >= HEADER_TEXT, where + ": header text cut");
			}
		}
	}

	private static boolean inside(Rect a, Rect b) {
		return a.x() >= b.x() && a.y() >= b.y() && a.right() <= b.right() && a.bottom() <= b.bottom();
	}

	@ParameterizedTest(name = "{0} in {1}")
	@MethodSource("cases")
	void theMouseFindsEachTileAndNoneInTheGaps(TerminalKind kind, Look look) {
		Board board = Boards.board(kind);
		BoardLayout l = BoardLayout.of(board, look, 640, 360, BoardLayout.DEFAULT_SIZE, 60);
		for (Placed p : l.placed()) {
			Rect r = p.rect();
			assertEquals(p.tile(), l.tileAt(r.centreX(), r.centreY()).orElseThrow());
			assertEquals(p.tile(), l.tileAt(r.x(), r.y()).orElseThrow(), "top-left pixel is in");
			assertTrue(l.tileAt(r.right() + l.gap() / 2.0, r.y()).filter(t -> t != p.tile()).isEmpty()
					|| l.gap() == 0, "the gap to the right is no tile");
		}
		Rect h = l.header();
		assertTrue(l.tileAt(h.centreX(), h.centreY()).isEmpty(), "the header is no tile");
		assertTrue(l.tileAt(0, 0).isEmpty(), "outside the board");
		Rect last = l.placed().get(l.placed().size() - 1).rect();
		assertTrue(l.tileAt(last.right(), last.bottom()).isEmpty(), "right and bottom edges are outside");
	}

	@Test
	void theBoardIsCentred() {
		BoardLayout l = BoardLayout.of(Boards.board(TerminalKind.IN_ORDER), Look.CRYPTLIGHT, 640, 360, 1, 60);
		assertTrue(Math.abs(l.frame().centreX() - 320) <= 1);
		assertTrue(Math.abs(l.frame().centreY() - 180) <= 1);
		assertTrue(Math.abs(l.grid().centreX() - 320) <= 1);
	}

	@Test
	void sizeMakesTilesBiggerUntilTheScreenStopsIt() {
		Board board = Boards.board(TerminalKind.SELECT_COLOUR);
		int small = BoardLayout.of(board, Look.CRYPTLIGHT, 960, 540, 1, 60).tile();
		int big = BoardLayout.of(board, Look.CRYPTLIGHT, 960, 540, 2, 60).tile();
		assertEquals(20, small);
		assertEquals(40, big);
		int cramped = BoardLayout.of(board, Look.CRYPTLIGHT, 427, 240, BoardLayout.MAX_SIZE, 60).tile();
		assertTrue(cramped < 50, "scaled down rather than clipped: " + cramped);
		assertEquals(BoardLayout.of(board, Look.CRYPTLIGHT, 960, 540, 99, 60).tile(),
				BoardLayout.of(board, Look.CRYPTLIGHT, 960, 540, BoardLayout.MAX_SIZE, 60).tile(), "size is clamped");
	}

	@Test
	void aWideHeaderWidensTheFrameAndTheGridStaysCentredInIt() {
		Board board = Boards.board(TerminalKind.SAME_COLOUR);
		BoardLayout l = BoardLayout.of(board, Look.VIGIL, 640, 360, 1, 200);
		assertTrue(l.frame().w() >= 200);
		assertTrue(Math.abs(l.grid().centreX() - l.frame().centreX()) <= 1);
	}

	@Test
	void eachLookHasItsOwnMeasures() {
		BoardLayout.Measures c = BoardLayout.measures(Look.CRYPTLIGHT);
		BoardLayout.Measures v = BoardLayout.measures(Look.VIGIL);
		BoardLayout.Measures p = BoardLayout.measures(Look.COMPETITIVE);
		assertTrue(c.header() >= v.header() && v.header() > p.header(), "lintel, slim header, title line");
		assertTrue(c.pad() > p.pad());
		assertTrue(p.tile() < c.tile(), "Competitive is the tightest");
	}

	/** Practice keeps room under the board for its clock: laid out on a shorter screen and moved down by the room. */
	@Test
	void aMovedLayoutKeepsItsTilesAndHitsWhereItIsDrawn() {
		Board b = Boards.board(TerminalKind.SELECT_COLOUR);
		BoardLayout l = BoardLayout.of(b, Look.CRYPTLIGHT, 480, 270 - 52, BoardLayout.DEFAULT_SIZE, 80);
		BoardLayout m = l.moved(0, 26);
		assertEquals(l.tile(), m.tile());
		assertEquals(l.frame().y() + 26, m.frame().y());
		assertEquals((270 - m.frame().h()) / 2, m.frame().y(), 1, "centred on the whole screen");
		assertTrue(m.frame().bottom() + 26 <= 270, "the room below is free");
		Rect r = m.placed().get(3).rect();
		assertEquals(l.placed().get(3).rect().y() + 26, r.y());
		assertEquals(m.placed().get(3).tile(), m.tileAt(r.x() + 1, r.y() + 1).orElseThrow());
		assertTrue(m.header().y() == m.frame().y() && m.grid().y() > m.header().bottom() - 1);
	}
}
