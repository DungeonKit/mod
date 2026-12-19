package dev.dungeonkit.core.boss

import dev.dungeonkit.core.dungeon.DungeonState
import dev.dungeonkit.core.dungeon.RunPhase
import dev.dungeonkit.core.model.Floor
import dev.dungeonkit.core.splits.SplitStates
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertSame
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class LividFinderTest {
	private val f5 = Floor(false, 5)
	private val m5 = Floor(true, 5)

	private fun boss(floor: Floor): DungeonState = SplitStates.at(floor, RunPhase.BOSS, 300, true, true)

	/** Every pair of NoammAddons' table, both ways. */
	@Test
	fun everyWoolNamesItsLivid() {
		val pairs = javaClass.getResourceAsStream("/samples/livid_wool.txt")!!.bufferedReader().readLines()
			.filter { it.isNotBlank() && !it.startsWith("#") }
			.map { it.split('\t') }
		assertEquals(Livid.entries.size, pairs.size)
		for ((wool, body) in pairs) {
			val livid = Livid.byWool(wool)
			assertEquals(body, livid?.bodyName, wool)
			assertSame(livid, Livid.byBody(body))
		}
		assertEquals(Livid.entries.size, Livid.entries.map { it.colour }.toSet().size, "no two say the same colour")
	}

	@Test
	fun otherBlocksAndNamesAreNoLivid() {
		for (path in listOf(null, "", "air", "orange_wool", "red_concrete", "red_wool_slab")) assertNull(Livid.byWool(path), path)
		for (name in listOf(null, "Livid", "hockey Livid", "Hockey Livid ", "Steve")) assertNull(Livid.byBody(name), name)
	}

	@Test
	fun readsTheWoolOnlyInTheBossOfFloorFive() {
		val finder = LividFinder()
		for (s in listOf(null, DungeonState.OUTSIDE, SplitStates.at(f5, RunPhase.CLEARING, 100, true, false),
			boss(Floor(false, 7)), boss(Floor(true, 4)))) {
			finder.onState(s)
			finder.onWool("red_wool")
			assertFalse(finder.active, "$s")
			assertNull(finder.real, "$s")
		}
		for (floor in listOf(f5, m5)) {
			finder.onState(boss(floor))
			assertTrue(finder.active, "$floor")
			finder.onWool("red_wool")
			assertSame(Livid.HOCKEY, finder.real, "$floor")
			finder.onState(DungeonState.OUTSIDE)
		}
	}

	@Test
	fun followsTheWoolAndKeepsItThroughOtherBlocks() {
		val finder = LividFinder()
		finder.onState(boss(f5))
		val v = finder.version
		finder.onWool("air")
		assertNull(finder.real, "nothing known before a Livid's wool")
		assertEquals(v, finder.version)
		finder.onWool("lime_wool")
		assertSame(Livid.SMILE, finder.real)
		finder.onWool("lime_wool")
		assertEquals(v + 1, finder.version, "the same wool again changes nothing")
		finder.onWool("bedrock")
		finder.onWool(null)
		assertSame(Livid.SMILE, finder.real, "a block that is no Livid's keeps what was known")
		finder.onWool("purple_wool")
		assertSame(Livid.PURPLE, finder.real, "the colour can change")
		assertEquals(v + 2, finder.version)
	}

	@Test
	fun leavingTheBossForgets() {
		val finder = LividFinder()
		finder.onState(boss(f5))
		finder.onWool("white_wool")
		finder.onState(boss(f5))
		assertSame(Livid.VENDETTA, finder.real, "the same boss, a later state")
		finder.onState(SplitStates.at(f5, RunPhase.END, 400, true, true))
		assertFalse(finder.active)
		assertNull(finder.real)
		finder.onState(boss(f5))
		assertNull(finder.real, "the next run reads it again")
	}
}
