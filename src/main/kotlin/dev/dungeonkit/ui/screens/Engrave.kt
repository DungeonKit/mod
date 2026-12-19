package dev.dungeonkit.ui.screens

import dev.dungeonkit.core.screens.Engraving
import dev.dungeonkit.core.screens.Glyph
import dev.dungeonkit.ui.draw.DrawGeometry

/**
 * Draws an [Engraving] (docs/DESIGN.md "Themed screens", "One family"): its shallow cut, then its deep one, one fill per
 * run, nothing allocated.
 */
object Engrave {
	/** [e] with its top left at ([x], [y]): the [shallow] cut and the [deep] one. */
	@JvmStatic
	fun draw(s: DrawGeometry.FillSink, e: Engraving, x: Int, y: Int, shallow: Int, deep: Int) {
		runs(s, e.shallow, x, y, shallow)
		runs(s, e.deep, x, y, deep)
	}

	private fun runs(s: DrawGeometry.FillSink, g: Glyph, x: Int, y: Int, argb: Int) {
		for (i in 0 until g.size) {
			val gx = x + g.x(i)
			val gy = y + g.y(i)
			s.fill(gx, gy, gx + g.length(i), gy + 1, argb)
		}
	}
}
