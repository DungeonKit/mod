package dev.dungeonkit.ui.clickgui

import dev.dungeonkit.core.hud.Rect
import dev.dungeonkit.ui.draw.Chevron
import dev.dungeonkit.ui.draw.CycleMarks
import dev.dungeonkit.ui.draw.DrawGeometry
import dev.dungeonkit.ui.draw.ResetMark
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

/** The classic screen's whole-pixel marks in the ClickGUI's rows: each clear of the edge and of the text. */
class ClickGuiMarksTest {
	/** The columns a drawing fills. */
	private fun xs(draw: (DrawGeometry.FillSink) -> Unit): IntRange {
		val out = mutableSetOf<Int>()
		draw { x0, _, x1, _, _ -> for (x in x0 until x1) out += x }
		return out.min()..out.max()
	}

	@Test
	fun theResetMarkStandsInTheClassicColumnClearOfTheEdgeAndTheLabel() {
		val row = Rect(100, 50, 140, ClickGuiLayout.OPTION_H)
		val col = ClickGuiLayout.reset(row)
		assertEquals(ResetMark.COLUMN, col.w(), "one column width in both screens")
		val p = xs { ResetMark.draw(it, col.x(), 0, -1) }
		assertEquals(ResetMark.SIZE, p.last - p.first + 1)
		assertEquals(2, p.first - (row.x() + 1), "inside the panel's edge (row.x)")
		assertEquals(3, row.x() + ClickGuiLayout.INDENT - (p.last + 1), "gap to the label")
	}

	@Test
	fun theOpenChevronLeavesAsMuchRoomAtTheRightAsTheNameAtTheLeft() {
		val row = Rect(100, 50, 140, ClickGuiLayout.MODULE_H)
		val column = row.right() - ClickGuiLayout.NAME_PAD - ClickGuiLayout.CHEVRON_W
		val open = xs { Chevron.draw(it, column, 0, true, -1) }
		assertEquals(ClickGuiLayout.NAME_X, row.right() - 1 - open.last)
		val shut = xs { Chevron.draw(it, column, 0, false, -1) }
		assertTrue(row.right() - 1 - shut.last in ClickGuiLayout.NAME_X..ClickGuiLayout.NAME_X + 2, "shut: $shut")
	}

	@Test
	fun aChoicesMarksStandOneGapFromItsSlotAndEndAtThePad() {
		val right = 200
		val slotRight = right - CycleMarks.WIDTH - CycleMarks.GAP
		val slotLeft = slotRight - 40
		val marksLeft = slotLeft - ClickGuiLayout.CYCLE_LEFT
		val p = xs { CycleMarks.draw(it, marksLeft - CycleMarks.INSET, right + CycleMarks.INSET, 0, -1) }
		assertEquals(marksLeft..right - 1, p)
		assertEquals(ClickGuiLayout.CYCLE, (right - marksLeft) - (slotRight - slotLeft))
		// A text's width counts the blank column after its last letter: one more on the left looks even.
		assertEquals(CycleMarks.GAP + 1, slotLeft - (marksLeft + CycleMarks.WIDTH))
	}
}
