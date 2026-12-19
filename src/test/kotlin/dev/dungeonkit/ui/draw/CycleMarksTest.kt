package dev.dungeonkit.ui.draw

import dev.dungeonkit.core.config.Config
import dev.dungeonkit.core.config.OptionSpec
import dev.dungeonkit.feature.SettingsWordingTest
import dev.dungeonkit.ui.HudEditorTest
import dev.dungeonkit.ui.config.ConfigLayout
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class CycleMarksTest {
	private fun pixels(): Set<Pair<Int, Int>> {
		val out = mutableSetOf<Pair<Int, Int>>()
		CycleMarks.draw({ x0, y0, x1, y1, _ ->
			for (x in x0 until x1) for (y in y0 until y1) out += x to y
		}, 100, 172, 20, 0xFFFFFFFF.toInt())
		return out
	}

	@Test
	fun twoMarksPointingOutwardsOnTheLetters() {
		val p = pixels()
		assertEquals(setOf(103 to 23, 104 to 22, 104 to 23, 104 to 24), p.filter { it.first < 136 }.toSet(), "‹ at the left")
		assertEquals(setOf(167 to 22, 167 to 23, 167 to 24, 168 to 23), p.filter { it.first > 136 }.toSet(), "› at the right")
		assertTrue(p.all { it.second in 20 until 27 }, "inside a letter's 7 px")
	}

	@Test
	fun theValueRoomLeavesAGapToEachMark() =
		assertEquals(72 - 2 * (3 + 2 + 2), CycleMarks.room(ConfigLayout.CONTROL_WIDTH))

	/** Every value of every real choice, in the game's font, fits between the marks of the settings screen's 72 px box. */
	@Test
	fun namesStayShortEnoughForTheCycleMarks() {
		val choices = (SettingsWordingTest.SPECS.flatMap { it.options() } + Config().global().specs())
			.filterIsInstance<OptionSpec.EnumOption<*>>()
		assertTrue(choices.size >= 4, "Hide sidebar, Animation, Show, Highlight style: $choices")
		val room = CycleMarks.room(ConfigLayout.CONTROL_WIDTH)
		for (c in choices) for (v in values(c)) {
			val w = HudEditorTest.vanillaWidth(v)
			assertTrue(w <= room, "${c.name()}: \"$v\" is $w px, room $room")
		}
	}

	private fun <E : Enum<E>> values(c: OptionSpec.EnumOption<E>): List<String> =
		c.defaultValue().declaringJavaClass.enumConstants.map { c.format(it) }
}
