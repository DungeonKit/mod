package dev.dungeonkit.core.boss

import dev.dungeonkit.core.dungeon.RunPhase
import dev.dungeonkit.core.model.BossPhase
import dev.dungeonkit.core.splits.SplitStates
import dev.dungeonkit.core.text.Text
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class OpenTerminalsTest {
	private val goldor = SplitStates.boss(SplitStates.F7, 400, BossPhase.GOLDOR)
	private val storm = SplitStates.boss(SplitStates.F7, 380, BossPhase.STORM)
	private val necron = SplitStates.boss(SplitStates.F7, 500, BossPhase.NECRON)
	private val lobby = SplitStates.at(SplitStates.F7, RunPhase.LOBBY, null, false, false)

	private fun inGoldor() = OpenTerminals().also { it.onState(goldor) }

	@Test
	fun seventeenSpotsFourFiveFourFour() {
		assertEquals(17, OpenTerminals.SPOTS.size)
		assertEquals(listOf(4, 5, 4, 4), (1..4).map { s -> OpenTerminals.SPOTS.count { it.section == s } })
	}

	@Test
	fun everyStandOfTheFixtureCountsForItsSection() {
		val t = inGoldor()
		val rows = javaClass.getResourceAsStream("/samples/names_terminals.txt")!!.bufferedReader().readLines()
			.filter { it.isNotBlank() && !it.startsWith("#") }
			.map { it.split('\t') }
		for ((name, section, x, y, z) in rows) {
			val plain = Text.stripFormatting(name)
			assertTrue(OpenTerminals.isTerminalName(plain), plain)
			val i = OpenTerminals.spotOf(x.toDouble(), y.toDouble(), z.toDouble())
			assertTrue(i >= 0, "$name at $x $y $z")
			assertEquals(section.toInt(), OpenTerminals.SPOTS[i].section)
			t.onStand(plain, x.toDouble(), y.toDouble(), z.toDouble())
			val want = if (plain == OpenTerminals.ACTIVE) OpenTerminals.Seen.DONE else OpenTerminals.Seen.OPEN
			assertEquals(want, t.seen(i), name)
		}
		assertEquals(2, OpenTerminals.SPOTS.indices.count { t.open(it) })
	}

	@Test
	fun aDoneTerminalStaysDoneAndUnseenOnesAreNotOpen() {
		val t = inGoldor()
		assertEquals(OpenTerminals.Seen.UNSEEN, t.seen(0))
		t.onStand("Inactive Terminal", 110.5, 113.0, 73.5)
		assertTrue(t.open(0))
		val v = t.version
		t.onStand("Inactive Terminal", 110.6, 113.02, 73.5)
		assertEquals(v, t.version, "the same again changes nothing")
		t.onStand("Terminal Active", 110.5, 113.0, 73.5)
		assertFalse(t.open(0))
		t.onStand("Inactive Terminal", 110.5, 113.0, 73.5)
		assertEquals(OpenTerminals.Seen.DONE, t.seen(0), "a late or stale name doesn't open it again")
	}

	@Test
	fun otherNamesAndPlacesAreIgnored() {
		val t = inGoldor()
		t.onStand("CLICK HERE", 110.5, 113.0, 73.5)
		t.onStand("Inactive", 110.5, 113.0, 73.5)
		t.onStand("Inactive Terminal", 0.0, 0.0, 0.0)
		assertEquals(0, t.version)
		assertFalse(OpenTerminals.isTerminalName("Not Activated"))
		assertEquals(-1, OpenTerminals.spotOf(110.5, 115.0, 73.5), "two blocks above is too far")
	}

	@Test
	fun onlyInGoldorsPhase() {
		val t = OpenTerminals()
		t.onState(storm)
		assertFalse(t.active())
		t.onStand("Inactive Terminal", 110.5, 113.0, 73.5)
		assertFalse(t.open(0))
		t.onState(goldor)
		assertTrue(t.active())
		t.onStand("Inactive Terminal", 110.5, 113.0, 73.5)
		assertTrue(t.open(0))
		t.onState(necron)
		assertFalse(t.active())
		assertFalse(t.open(0), "leaving the phase forgets")
	}

	@Test
	fun aNewRunOrLeavingForgets() {
		val t = inGoldor()
		t.onStand("Terminal Active", 110.5, 113.0, 73.5)
		t.onState(lobby)
		t.onState(goldor)
		assertEquals(OpenTerminals.Seen.UNSEEN, t.seen(0), "requeued")
		t.onStand("Terminal Active", 110.5, 113.0, 73.5)
		t.onState(null)
		assertFalse(t.active())
		assertEquals(OpenTerminals.Seen.UNSEEN, t.seen(0), "left the dungeon")
	}

	@Test
	fun aPlayerStandsAtATerminalWithinThreeBlocks() {
		assertEquals(0, OpenTerminals.standingAt(112.0, 113.0, 74.0))
		assertEquals(-1, OpenTerminals.standingAt(114.0, 113.0, 73.0))
	}
}
