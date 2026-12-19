package dev.dungeonkit.core.screens

import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class EngravingsTest {
	private val all = mapOf(
		"ORBIT_MOON" to Engravings.ORBIT_MOON,
		"CRYPT_MOON" to Engravings.CRYPT_MOON,
		"VIGIL_EYE" to Engravings.VIGIL_EYE,
	)

	/** The backdrop motifs: bigger, as no text runs where they are. */
	private val backdrop = mapOf(
		"ORBIT_PLANET_ARC" to Engravings.ORBIT_PLANET_ARC,
		"CRYPT_SLABS" to Engravings.CRYPT_SLABS,
		"VIGIL_HORIZON" to Engravings.VIGIL_HORIZON,
		"ORBIT_STARS" to Engravings.ORBIT_STARS,
		"CRYPT_RUNES" to Engravings.CRYPT_RUNES,
		"VIGIL_FIRES" to Engravings.VIGIL_FIRES,
		"ORBIT_ELLIPSE" to Engravings.ORBIT_ELLIPSE,
		"CRYPT_STONES" to Engravings.CRYPT_STONES,
		"VIGIL_SUNDIAL" to Engravings.VIGIL_SUNDIAL,
	)

	private fun pixels(e: Engraving, g: Glyph): Set<Pair<Int, Int>> {
		val out = HashSet<Pair<Int, Int>>()
		for (i in 0 until g.size) {
			assertTrue(g.length(i) > 0)
			for (x in g.x(i) until g.x(i) + g.length(i)) {
				assertTrue(x in 0 until e.w && g.y(i) in 0 until e.h, "inside its box")
				assertTrue(out.add(x to g.y(i)), "no pixel twice")
			}
		}
		return out
	}

	@Test
	fun cutsStayInTheirBoxAndNeverOverlap() {
		for ((name, e) in all + backdrop) {
			val deep = pixels(e, e.deep)
			val shallow = pixels(e, e.shallow)
			assertTrue(deep.isNotEmpty(), "$name has a deep cut")
			assertTrue(deep.intersect(shallow).isEmpty(), "$name: a pixel is one depth")
		}
	}

	@Test
	fun motifsFitAWindowsHeaderAndAreSmall() {
		for ((name, e) in all) {
			assertTrue(e.h <= 16, "$name fits over the title's rule")
			assertTrue(e.w <= 24, "$name stays a small mark")
		}
	}

	@Test
	fun theMoonIsHalfLit() {
		val m = Engravings.ORBIT_MOON
		val day = pixels(m, m.shallow).size
		val night = pixels(m, m.deep).size
		// as on the title: about half in day, the craters cut into it
		val share = day.toFloat() / (day + night)
		assertTrue(share in 0.4f..0.6f, "day $day, night $night")
	}

	@Test
	fun backdropMotifsFitAFooterAndStayQuiet() {
		for ((name, e) in backdrop) {
			// a screen's footer is 33 px at least: the motif and its margins fit in it
			assertTrue(e.h <= 24, "$name fits a footer")
			assertTrue(e.w <= 48, "$name stays a corner mark")
			// never a filled block: at most three quarters of its box is cut (the planet, a disc, is the most)
			val cut = pixels(e, e.deep).size + pixels(e, e.shallow).size
			assertTrue(cut <= e.w * e.h * 3 / 4, "$name: $cut of ${e.w * e.h}")
		}
	}

	@Test
	fun eachThemesMotifsDiffer() {
		for (f in ScreenFamily.entries) {
			val marks = MenuGroup.entries.mapNotNull { BackdropMarks.of(f, it)?.engraving }
			assertTrue(marks.toSet().size == marks.size, "$f: one motif per screen group")
		}
	}
}
