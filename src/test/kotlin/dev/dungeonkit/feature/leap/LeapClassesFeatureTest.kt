package dev.dungeonkit.feature.leap

import dev.dungeonkit.core.config.Config
import dev.dungeonkit.core.deaths.RunStates
import dev.dungeonkit.core.dungeon.DungeonState
import dev.dungeonkit.core.dungeon.RunPhase
import dev.dungeonkit.core.leap.LeapHead
import dev.dungeonkit.core.model.DungeonClass
import dev.dungeonkit.core.model.PartyMember
import dev.dungeonkit.ui.SlotHighlight
import dev.dungeonkit.ui.Theme
import java.util.Optional
import java.util.OptionalInt
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class LeapClassesFeatureTest {
	private val config = Config()
	private val leap = LeapClassesFeature(config)
	private val heads = listOf(LeapHead(11, "[MVP+] Steve"), LeapHead(12, "Alex"), LeapHead(13, "jeb_"))

	private fun member(name: String, c: DungeonClass, dead: Boolean = false) =
		PartyMember(name, Optional.of(c), OptionalInt.of(30), dead)

	private fun boss(vararg party: PartyMember) = leap.onState(RunStates.state(7, RunPhase.BOSS, 100, *party))

	@Test
	fun livingTeammatesGetTheirClassColourAndLetter() {
		boss(member("Steve", DungeonClass.HEALER), member("Alex", DungeonClass.MAGE))
		val healer = Theme.classColour(DungeonClass.HEALER)
		val mage = Theme.classColour(DungeonClass.MAGE)
		assertEquals(listOf(SlotHighlight(11, healer, Theme.tint(healer), "H"), SlotHighlight(12, mage, Theme.tint(mage), "M")),
			leap.marks(heads))
	}

	@Test
	fun aDeadTeammateKeepsTheLetterWithAFaintOutlineOnly() {
		boss(member("Steve", DungeonClass.HEALER))
		// The tab list says (DEAD) without a class; the roster remembers it.
		leap.onState(RunStates.state(7, RunPhase.BOSS, 110, RunStates.dead("Steve")))
		val mark = leap.marks(heads).single()
		assertEquals("H", mark.label())
		assertFalse(mark.filled())
		assertEquals(Theme.fade(Theme.classColour(DungeonClass.HEALER), 0.4f), mark.outline())
	}

	@Test
	fun turnedOffMarksNothing() {
		boss(member("Steve", DungeonClass.HEALER))
		config.feature("leap_classes").orElseThrow().setEnabled(false)
		assertEquals(emptyList<SlotHighlight>(), leap.marks(heads))
		assertFalse(leap.wants("Spirit Leap"))
	}

	@Test
	fun onlyTheLeapMenuIsWanted() {
		assertTrue(leap.wants("Spirit Leap"))
		assertTrue(leap.wants("Teleport to Player"))
		assertFalse(leap.wants("Click in order!"))
	}

	@Test
	fun leavingTheDungeonForgetsTheParty() {
		boss(member("Steve", DungeonClass.HEALER))
		leap.onState(DungeonState.OUTSIDE)
		assertEquals(emptyList<SlotHighlight>(), leap.marks(heads))
	}
}
