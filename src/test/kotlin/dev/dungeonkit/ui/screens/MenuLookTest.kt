package dev.dungeonkit.ui.screens

import dev.dungeonkit.core.screens.ScreenFamily
import dev.dungeonkit.ui.Look
import dev.dungeonkit.ui.MenuColours
import dev.dungeonkit.ui.Theme
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNotEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

/** The colours of lists and text fields on the screens the title leads to, in every built-in look. */
class MenuLookTest {
	private val looks = listOf(ScreenFamily.CRYPT to Look.CRYPTLIGHT, ScreenFamily.SPACE to Look.ORBIT, ScreenFamily.FLAT to Look.VIGIL,
		ScreenFamily.PANORAMA to Look.COMPETITIVE)

	private fun alpha(argb: Int): Int = argb ushr 24

	@Test
	fun slabLooksSinkTheirListsIntoTheInsetSoTheBackdropIsOnlyJustThere() {
		for ((family, look) in looks.filter { it.first.slabs }) {
			val l = ScreenLook(family, MenuColours.of(look))
			assertEquals(Theme.rgb(l.menu.inset()), Theme.rgb(l.listWell), "$family: the inset")
			assertEquals(184, alpha(l.listWell), "$family: 72 %")
			assertEquals(l.menu.hover(), l.rowHover, "$family: the one wash")
		}
	}

	@Test
	fun flatLooksUseTheirFaintPlateAndTheirOwnHover() {
		val l = ScreenLook(ScreenFamily.FLAT, MenuColours.of(Look.VIGIL))
		assertEquals(l.cellOff, l.listWell)
		assertEquals(l.flatHoverWash, l.rowHover)
	}

	@Test
	fun everyLookHasAVisibleListRuleAndCellsThatDifferWhenOff() {
		for ((family, look) in looks) {
			val l = ScreenLook(family, MenuColours.of(look))
			assertTrue(alpha(l.listRule) > 0, "$family: rule seen")
			assertNotEquals(l.cell, l.cellOff, "$family: an off field sinks")
			assertTrue(alpha(l.selectedWash) in 1..254, "$family: the selected row's wash lets the row show")
		}
	}
}
