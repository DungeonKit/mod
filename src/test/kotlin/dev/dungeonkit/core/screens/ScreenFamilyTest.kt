package dev.dungeonkit.core.screens

import dev.dungeonkit.core.theme.BuiltinThemes
import dev.dungeonkit.core.theme.ThemeSpec
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test

class ScreenFamilyTest {
	private val builtIns = BuiltinThemes.ALL.associateBy { it.id() }

	@Test
	fun eachBuiltInHasItsOwnLook() {
		assertEquals(ScreenFamily.CRYPT, ScreenFamily.of(BuiltinThemes.CRYPTLIGHT) { null })
		assertEquals(ScreenFamily.SPACE, ScreenFamily.of(BuiltinThemes.ORBIT) { null })
		assertEquals(ScreenFamily.FLAT, ScreenFamily.of(BuiltinThemes.VIGIL) { null })
		assertEquals(ScreenFamily.PANORAMA, ScreenFamily.of(BuiltinThemes.COMPETITIVE) { null })
	}

	@Test
	fun aPackLooksLikeTheBuiltInItExtendsEvenThroughAnotherPack() {
		val ember = BuiltinThemes.VIGIL.renamed("ember", "Ember", "vigil")
		val coal = ember.renamed("coal", "Coal", "ember")
		val all: Map<String, ThemeSpec> = builtIns + mapOf("ember" to ember)
		assertEquals(ScreenFamily.FLAT, ScreenFamily.of(ember) { all[it] })
		assertEquals(ScreenFamily.FLAT, ScreenFamily.of(coal) { all[it] })
	}

	@Test
	fun aLostOrLoopingParentIsCryptlight() {
		val lost = BuiltinThemes.ORBIT.renamed("lost", "Lost", "gone")
		assertEquals(ScreenFamily.CRYPT, ScreenFamily.of(lost) { builtIns[it] })
		val loop = BuiltinThemes.ORBIT.renamed("loop", "Loop", "loop")
		assertEquals(ScreenFamily.CRYPT, ScreenFamily.of(loop) { if (it == "loop") loop else null })
	}

	@Test
	fun onlyTheFlatLooksHaveNoSlabs() {
		assertEquals(listOf(true, true, false, false), ScreenFamily.entries.map { it.slabs })
	}
}
