package dev.dungeonkit.core.boss

import dev.dungeonkit.core.dungeon.DungeonState
import dev.dungeonkit.core.dungeon.RunPhase
import dev.dungeonkit.core.model.DungeonClass
import dev.dungeonkit.core.model.Floor
import dev.dungeonkit.core.splits.SplitStates
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Test
import java.util.Optional

class UltimateMomentsTest {
	companion object {
		/** A state on [floor] in [phase], playing [cls] (`null`: not known yet). */
		fun state(floor: Floor, cls: DungeonClass?, phase: RunPhase = RunPhase.BOSS, secs: Int = 300): DungeonState {
			val s = SplitStates.at(floor, phase, if (phase == RunPhase.LOBBY) null else secs, true, true)
			return DungeonState(s.inSkyblock(), s.inDungeon(), s.floor(), s.phase(), s.clearedPercent(), s.elapsedSeconds(), s.party(),
				Optional.ofNullable(cls), s.secretsFound(), s.secretsPercent(), s.crypts(), s.deaths(), s.puzzleCount(), s.puzzles(),
				s.witherKeysPicked(), s.bloodKeyPicked(), s.bloodOpened(), s.bloodCleared(), s.boss(), s.bossPhase(), s.score(),
				s.scoreRank(), s.completedRooms(), s.bloodRoomCounted(), s.won(), s.mimicKilled())
		}
	}

	private val f7 = Floor(false, 7)

	@Test
	fun everyLineOfTheFixtureIsItsMomentForItsClassesOnly() {
		val rows = javaClass.getResourceAsStream("/samples/ultimate_moments.txt")!!.bufferedReader().readLines()
			.filter { it.isNotBlank() && !it.startsWith("#") }
			.map { it.split('\t') }
		assertEquals(UltimateMoment.entries.size, rows.size)
		for ((key, number, classes, line) in rows) {
			val m = UltimateMoment.of(line)!!
			assertEquals(key, m.key)
			assertEquals(number.toInt(), m.floor, key)
			val wanted = classes.split(',').map { DungeonClass.parse(it).orElseThrow() }.toSet()
			assertEquals(wanted, UltimateMoment.classesOf(m).toSet(), key)
			for (master in listOf(false, true)) {
				for (cls in DungeonClass.entries) {
					val moments = UltimateMoments()
					moments.onState(state(Floor(master, m.floor), cls))
					assertEquals(if (cls in wanted) m else null, moments.onLine(line), "$key $cls master=$master")
				}
			}
		}
	}

	@Test
	fun oncePerRunEvenWhenChatAndSubtitleBothCome() {
		val moments = UltimateMoments()
		moments.onState(state(f7, DungeonClass.HEALER))
		assertEquals(UltimateMoment.MAXOR, moments.onLine("⚠ Maxor is enraged! ⚠"))
		assertNull(moments.onLine("⚠ Maxor is enraged! ⚠"), "the subtitle after the chat line")
		moments.onState(state(f7, DungeonClass.HEALER, secs = 320))
		assertNull(moments.onLine("⚠ Maxor is enraged! ⚠"), "another state of the same run")
		assertEquals(UltimateMoment.GOLDOR, moments.onLine("[BOSS] Goldor: You have done it, you destroyed the factory..."))
	}

	@Test
	fun aNewRunOrLeavingGivesTheMomentsBack() {
		val moments = UltimateMoments()
		moments.onState(state(f7, DungeonClass.HEALER))
		assertEquals(UltimateMoment.MAXOR, moments.onLine("⚠ Maxor is enraged! ⚠"))
		moments.onState(state(f7, DungeonClass.HEALER, RunPhase.LOBBY))
		moments.onState(state(f7, DungeonClass.HEALER, RunPhase.BOSS, 200))
		assertEquals(UltimateMoment.MAXOR, moments.onLine("⚠ Maxor is enraged! ⚠"), "requeued")
		moments.onState(null)
		assertNull(moments.onLine("⚠ Maxor is enraged! ⚠"), "outside a dungeon")
		moments.onState(state(f7, DungeonClass.HEALER))
		assertEquals(UltimateMoment.MAXOR, moments.onLine("⚠ Maxor is enraged! ⚠"), "back in")
	}

	@Test
	fun nothingWithoutTheClassOffTheFloorOrForOtherLines() {
		val moments = UltimateMoments()
		assertNull(moments.onLine("⚠ Maxor is enraged! ⚠"), "no state yet")
		moments.onState(state(f7, null))
		assertNull(moments.onLine("⚠ Maxor is enraged! ⚠"), "class unknown: never guessed")
		moments.onState(state(Floor(false, 6), DungeonClass.HEALER))
		assertNull(moments.onLine("⚠ Maxor is enraged! ⚠"), "F6")
		moments.onState(state(f7, DungeonClass.HEALER))
		assertNull(moments.onLine("⚠ Storm is enraged! ⚠"))
		assertNull(moments.onLine("[BOSS] Goldor: Who dares trespass into my domain?"))
		assertEquals(UltimateMoment.MAXOR, moments.onLine("  ⚠ Maxor is enraged! ⚠ "), "spaces around it")
	}
}
