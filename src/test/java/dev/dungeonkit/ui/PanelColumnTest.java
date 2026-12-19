package dev.dungeonkit.ui;

import static org.junit.jupiter.api.Assertions.*;

import java.util.function.ToIntFunction;
import org.junit.jupiter.api.Test;

/** The optional extra column of a panel used as a table (docs/DESIGN.md "Table"). */
class PanelColumnTest {
	private static final ToIntFunction<String> WIDTH = s -> s.length() * 6;

	private static Panel table() {
		Panel p = new Panel(WIDTH);
		p.row("", "Time").valueColour(Theme.TEXT_MUTED).column("Segment", Theme.TEXT_MUTED);
		p.row("Blood opened", "1:01").column("1:01", Theme.TEXT_SECONDARY).note("+2", Theme.WARNING);
		p.row("End", "12:40").column("10:28", Theme.TEXT_SECONDARY).note("-1:10", Theme.SUCCESS);
		return p.layout();
	}

	@Test
	void theColumnEndsLeftOfTheWidestNoteAndValue() {
		Panel p = table();
		assertEquals(p.contentRight() - 5 * 6 - Theme.NOTE_GAP - 5 * 6 - Theme.LABEL_GAP, p.columnRight());
		assertEquals("1:01", p.rowAt(1).column());
		assertEquals(4 * 6, p.rowAt(1).columnWidth());
		assertEquals(Theme.TEXT_MUTED, p.rowAt(0).columnColour());
	}

	@Test
	void thePanelIsWideEnoughForEveryColumnInEveryRow() {
		Panel p = table();
		// Widest label, widest column text ("Segment") and widest note + value come from different rows.
		int content = 12 * 6 + Theme.LABEL_GAP + 7 * 6 + Theme.LABEL_GAP + 5 * 6 + Theme.NOTE_GAP + 5 * 6;
		assertEquals(Theme.ACCENT_BAR + Theme.PAD_X * 2 + content, p.width());
		for (int i = 0; i < p.rowCount(); i++) {
			Panel.Row r = p.rowAt(i);
			int labelEnd = p.contentX() + WIDTH.applyAsInt(r.label());
			int columnLeft = p.columnRight() - r.columnWidth();
			assertTrue(labelEnd + Theme.LABEL_GAP <= columnLeft, "label and column: row " + i);
		}
	}

	private static Panel named(String status, String value) {
		Panel p = new Panel(WIDTH).header("Splits", status, Theme.TEXT_SECONDARY).columnName("Segment");
		p.row("End", value).column("1:02", Theme.TEXT_SECONDARY);
		return p.layout();
	}

	@Test
	void theColumnNameSharesTheHeaderLine() {
		Panel p = named("F7", "6:40"), unnamed = new Panel(WIDTH).header("Splits", "F7", Theme.TEXT_SECONDARY);
		unnamed.row("End", "6:40");
		assertEquals(unnamed.layout().height(), p.height(), "no row of its own");
		assertEquals(7 * 6, p.columnNameWidth());
		assertEquals(0, unnamed.columnNameWidth());
	}

	@Test
	void theColumnNameIsClearOfTheTitleAndTheStatus() {
		for (String status : new String[] {null, "F7", "Entrance"}) {
			Panel p = named(status, "6:40");
			int left = p.columnRight() - p.columnNameWidth();
			assertTrue(p.titleX() + 6 * 6 + Theme.LABEL_GAP <= left, "title, status " + status);
			assertTrue(p.columnRight() + Theme.LABEL_GAP <= p.contentRight() - p.statusWidth(), "status " + status);
		}
	}

	@Test
	void aReusedRowForgetsItsColumn() {
		Panel p = table();
		p.clearRows();
		p.resetWidth();
		assertNull(p.row("End", "6:40").column());
		Panel plain = new Panel(WIDTH);
		plain.row("End", "6:40");
		assertEquals(plain.layout().width(), p.layout().width());
	}
}
