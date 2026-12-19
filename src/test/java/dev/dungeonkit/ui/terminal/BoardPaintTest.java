package dev.dungeonkit.ui.terminal;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import dev.dungeonkit.core.terminal.TerminalColour;
import dev.dungeonkit.core.terminal.TerminalKind;
import dev.dungeonkit.core.terminal.board.Board;
import dev.dungeonkit.core.terminal.board.Board.Status;
import dev.dungeonkit.core.terminal.board.Board.Tile;
import dev.dungeonkit.core.terminal.board.Boards;
import dev.dungeonkit.ui.Look;
import dev.dungeonkit.ui.MenuColours;
import dev.dungeonkit.ui.Theme;
import java.util.EnumSet;
import java.util.HashSet;
import java.util.Set;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;

class BoardPaintTest {
	private static Tile first(TerminalKind kind, Status status) {
		return Boards.board(kind).tiles().stream().filter(t -> t.status() == status).findFirst().orElseThrow();
	}

	@ParameterizedTest
	@MethodSource("dev.dungeonkit.ui.Looks#all")
	void theTileToClickNowHasTheAccentEdgeAndOnlyCryptlightGlows(Look look) {
		BoardPaint.TilePaint p = BoardPaint.tile(look, first(TerminalKind.IN_ORDER, Status.NEXT), false);
		assertEquals(look.paint(Theme.ACCENT), p.edge());
		boolean slab = !look.plain() && !look.flat() && !look.square();
		assertEquals(slab, p.glow() != 0);
		BoardPaint.TilePaint later = BoardPaint.tile(look, first(TerminalKind.IN_ORDER, Status.TODO), false);
		assertEquals(MenuColours.of(look).border(), later.edge());
		assertEquals(0, later.glow());
	}

	@ParameterizedTest
	@MethodSource("dev.dungeonkit.ui.Looks#all")
	void everyStatusLooksDifferentFromTheTileToClick(Look look) {
		for (TerminalKind kind : EnumSet.of(TerminalKind.IN_ORDER, TerminalKind.STARTS_WITH, TerminalKind.PANES)) {
			Board b = Boards.board(kind);
			Tile next = b.tiles().stream().filter(t -> t.status() == Status.NEXT).findFirst().orElseThrow();
			BoardPaint.TilePaint n = BoardPaint.tile(look, next, false);
			for (Tile t : b.tiles()) {
				if (t.status() == Status.NEXT) continue;
				BoardPaint.TilePaint p = BoardPaint.tile(look, t, false);
				assertTrue(p.fill() != n.fill() || p.edge() != n.edge(), kind + " " + t);
			}
		}
	}

	@Test
	void labelsSayTheNumberLetterOrClicksAndDoneWithAMark() {
		assertEquals("4", BoardPaint.label(first(TerminalKind.IN_ORDER, Status.NEXT)));
		Tile done = first(TerminalKind.IN_ORDER, Status.DONE);
		assertTrue(done.number() <= 3);
		assertEquals(Integer.toString(done.number()), BoardPaint.label(done));
		assertEquals("A", BoardPaint.label(first(TerminalKind.STARTS_WITH, Status.NEXT)));
		assertEquals(BoardPaint.DONE_MARK, BoardPaint.label(first(TerminalKind.PANES, Status.DONE)));
		assertEquals("", BoardPaint.label(first(TerminalKind.PANES, Status.NEXT)));
		assertEquals("", BoardPaint.label(first(TerminalKind.SELECT_COLOUR, Status.NEXT)));
		Set<String> clicks = new HashSet<>();
		for (Tile t : Boards.board(TerminalKind.SAME_COLOUR).tiles()) clicks.add(BoardPaint.label(t));
		assertTrue(clicks.contains(BoardPaint.DONE_MARK), clicks.toString());
		assertTrue(clicks.stream().anyMatch(s -> s.startsWith("-")) || clicks.stream().anyMatch(s -> s.matches("\\d")),
				clicks.toString());
	}

	@Test
	void colourTilesAreInTheirItemsColourWithAReadableLabel() {
		Tile t = first(TerminalKind.SELECT_COLOUR, Status.NEXT);
		BoardPaint.TilePaint p = BoardPaint.tile(Look.CRYPTLIGHT, t, false);
		assertEquals(BoardPaint.dye(t.colour().orElseThrow()), p.fill());
		assertEquals(0xFF1A1A1A, BoardPaint.onDye(BoardPaint.dye(TerminalColour.YELLOW)));
		assertEquals(0xFFFFFFFF, BoardPaint.onDye(BoardPaint.dye(TerminalColour.BLUE)));
		Set<Integer> dyes = new HashSet<>();
		for (TerminalColour c : TerminalColour.values()) dyes.add(BoardPaint.dye(c));
		assertEquals(TerminalColour.values().length, dyes.size());
	}

	@ParameterizedTest
	@MethodSource("dev.dungeonkit.ui.Looks#all")
	void aPendingTileIsDimmedAndHoverLightsTheEdge(Look look) {
		Tile t = first(TerminalKind.IN_ORDER, Status.TODO);
		Tile pending = new Tile(t.item(), t.col(), t.row(), t.face(), t.status(), t.number(), t.letter(), t.colour(),
				t.rank(), true);
		assertNotEquals(BoardPaint.tile(look, t, false).fill(), BoardPaint.tile(look, pending, false).fill());
		assertEquals(MenuColours.of(look).borderHover(), BoardPaint.tile(look, t, true).edge());
	}

	@Test
	void theHeaderIsItsTextsWithoutASigil() {
		assertEquals(50 + BoardPaint.HEADER_GAP + 20, BoardPaint.headerWidth(50, 20));
		assertEquals(50, BoardPaint.headerWidth(50, 0));
	}

	@Test
	void bigLabelsOnlyWhereTheyFit() {
		assertTrue(BoardPaint.bigLabel(30, 12));
		assertTrue(!BoardPaint.bigLabel(30, 14));
		assertTrue(!BoardPaint.bigLabel(20, 6));
	}

	@Test
	void withoutMarksNothingSaysWhatToClick() {
		for (TerminalKind kind : EnumSet.of(TerminalKind.IN_ORDER, TerminalKind.STARTS_WITH, TerminalKind.SELECT_COLOUR,
				TerminalKind.SAME_COLOUR)) {
			for (Tile t : Boards.board(kind).tiles()) {
				Tile s = BoardPaint.shown(t, false);
				assertTrue(s.status() != Status.NEXT && s.status() != Status.AHEAD && s.status() != Status.WRONG,
						kind + " " + t);
				assertTrue(s.face() != Board.Face.CLICKS, "no clicks left on a same-colour pane");
				if (kind != TerminalKind.SAME_COLOUR) assertEquals(t.status() == Status.DONE, s.status() == Status.DONE);
				assertEquals(t.slot(), s.slot());
				assertEquals(t.colour(), s.colour());
			}
		}
	}

	@Test
	void withoutMarksWhatTheChestShowsStays() {
		Tile next = first(TerminalKind.IN_ORDER, Status.NEXT);
		assertEquals("4", BoardPaint.label(BoardPaint.shown(next, false)), "the pane's own number");
		Tile letter = first(TerminalKind.STARTS_WITH, Status.NEXT);
		assertEquals(letter.letter(), BoardPaint.label(BoardPaint.shown(letter, false)));
		for (Tile pane : Boards.board(TerminalKind.PANES).tiles()) assertEquals(pane, BoardPaint.shown(pane, false));
		Tile same = Boards.board(TerminalKind.SAME_COLOUR).tiles().getFirst();
		assertEquals("", BoardPaint.label(BoardPaint.shown(same, false)), "no clicks and no target mark");
		assertEquals(same, BoardPaint.shown(same, true));
	}

	@ParameterizedTest
	@MethodSource("dev.dungeonkit.ui.Looks#all")
	void onTimeLanesDoneAndLanesToComeReadApart(Look look) {
		Board board = Boards.board(Boards.ON_TIME, Boards.onTime(2, 3, 2), Set.of());
		Tile done = board.tiles().stream().filter(t -> t.face() == Board.Face.LANE && t.status() == Status.DONE).findFirst().orElseThrow();
		Tile coming = board.tiles().stream().filter(t -> t.face() == Board.Face.LANE && t.status() == Status.IDLE).findFirst().orElseThrow();
		BoardPaint.TilePaint sunk = BoardPaint.tile(look, done, false), hollow = BoardPaint.tile(look, coming, false);
		assertTrue(alpha(sunk.fill()) > 2 * alpha(hollow.fill()), "a lane done keeps more of its fill");
		assertTrue(alpha(hollow.edge()) > 4 * alpha(sunk.edge()), "a lane to come keeps its edge");
	}

	private static int alpha(int argb) {
		return argb >>> 24;
	}

	@ParameterizedTest
	@MethodSource("dev.dungeonkit.ui.Looks#all")
	void easingGoesFromTheOldLookToTheDoneLook(Look look) {
		Tile next = first(TerminalKind.IN_ORDER, Status.NEXT);
		BoardPaint.TilePaint before = BoardPaint.tile(look, next, false);
		BoardPaint.TilePaint after = BoardPaint.tile(look, BoardPaint.as(next, next.face(), Status.DONE), false);
		assertEquals(before.fill(), BoardPaint.between(before, after, 0f).fill());
		assertEquals(before.glow(), BoardPaint.between(before, after, 0f).glow());
		BoardPaint.TilePaint end = BoardPaint.between(before, after, 1f);
		assertEquals(after.fill(), end.fill());
		assertEquals(after.edge(), end.edge());
		assertEquals(after.labelColour(), end.labelColour());
		assertEquals(0, end.glow() >>> 24, "the glow is gone at the end");
		assertEquals(after.label(), BoardPaint.between(before, after, 0.3f).label());
	}

	@Test
	void aFlashOnlyChangesTheEdge() {
		BoardPaint.TilePaint p = BoardPaint.tile(Look.CRYPTLIGHT, first(TerminalKind.IN_ORDER, Status.NEXT), false);
		BoardPaint.TilePaint f = p.flashed(Theme.DANGER);
		assertEquals(Theme.DANGER, f.edge());
		assertEquals(0, f.glow());
		assertEquals(p.fill(), f.fill());
		assertEquals(p.label(), f.label());
	}
}
