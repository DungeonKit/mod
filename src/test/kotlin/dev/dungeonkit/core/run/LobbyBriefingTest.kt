package dev.dungeonkit.core.run

import dev.dungeonkit.core.dungeon.DungeonState
import dev.dungeonkit.core.dungeon.RunPhase
import dev.dungeonkit.core.model.Floor
import dev.dungeonkit.core.splits.Split
import dev.dungeonkit.core.splits.SplitStates
import dev.dungeonkit.core.splits.SplitTable
import dev.dungeonkit.core.splits.SplitTimes
import dev.dungeonkit.ui.HudEditorTest
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import java.util.Optional
import java.util.OptionalInt
import java.util.OptionalLong

class LobbyBriefingTest {
	private val f7 = SplitStates.F7
	private val m7 = SplitStates.M7
	private val bests = HashMap<Floor, Long>()
	private val briefing = LobbyBriefing { bests[it] ?: SplitTimes.UNKNOWN }

	private fun lobby(floor: Floor?): DungeonState = SplitStates.at(floor, RunPhase.LOBBY, null, false, false)
	private fun clearing(floor: Floor): DungeonState = SplitStates.at(floor, RunPhase.CLEARING, 10, false, false)

	private fun run(floor: Floor, won: Boolean, time: Long?, loss: Split?) = FinishedRun(Optional.of(floor), won,
		time?.let { OptionalLong.of(it) } ?: OptionalLong.empty(), OptionalLong.empty(), OptionalInt.empty(), Optional.empty(),
		OptionalInt.empty(), OptionalInt.empty(), OptionalInt.empty(),
		Optional.ofNullable(loss?.let { SplitTable.Loss(it, 21_000) }), loss != null, true, SplitTimes.NONE)

	@Test
	fun nothingOnAFloorNeverFinished() {
		assertNull(briefing.onState(lobby(f7)))
	}

	@Test
	fun theBestAloneBeforeAnyRunThisSession() {
		bests[f7] = 341_000
		assertEquals(Briefing("F7 best 5:41", null), briefing.onState(lobby(f7)))
	}

	@Test
	fun theLastRunOnThatFloorWithWhereItLostMost() {
		bests[f7] = 341_000
		briefing.ended(run(f7, true, 372_000, Split.BLOOD_CLEARED))
		assertEquals(Briefing("F7 last 6:12, best 5:41", "Most lost: Blood cleared"), briefing.onState(lobby(f7)))
	}

	@Test
	fun aRunWithoutLossOrTime() {
		assertEquals(Briefing("F7 last 6:12, best 5:41", null), LobbyBriefing.of(f7, 341_000, run(f7, true, 372_000, null)))
		assertEquals(Briefing("F7 best 5:41", null), LobbyBriefing.of(f7, 341_000, run(f7, true, null, null)))
		// Whole seconds only, never rounded up past the time.
		assertEquals(Briefing("F7 last 5:41, best 5:40", null), LobbyBriefing.of(f7, 340_900, run(f7, true, 341_900, null)))
		// The bests were reset since.
		assertEquals(Briefing("F7 last 6:12", null), LobbyBriefing.of(f7, SplitTimes.UNKNOWN, run(f7, true, 372_000, null)))
	}

	@Test
	fun aFailedRunOnAFloorWithoutBest() {
		briefing.ended(run(m7, false, 200_000, Split.BLOOD_OPEN))
		assertEquals(Briefing("M7 no best yet", "Last run failed"), briefing.onState(lobby(m7)))
	}

	@Test
	fun onlyTheSameFloorsLastRun() {
		bests[f7] = 341_000
		bests[m7] = 420_000
		briefing.ended(run(f7, true, 372_000, null))
		assertEquals(Briefing("M7 best 7:00", null), briefing.onState(lobby(m7)))
	}

	@Test
	fun aLaterStateOfTheSameRunReplacesIt() {
		bests[f7] = 341_000
		briefing.ended(run(f7, true, 372_000, null))
		briefing.ended(run(f7, true, 372_000, Split.BOSS))
		assertEquals("Most lost: Boss", briefing.onState(lobby(f7))?.body)
	}

	@Test
	fun oncePerLobbyAndOnlyOnceTheFloorIsKnown() {
		bests[f7] = 341_000
		assertNull(briefing.onState(lobby(null)))
		assertEquals("F7 best 5:41", briefing.onState(lobby(f7))?.title)
		assertNull(briefing.onState(lobby(f7)))
		assertNull(briefing.onState(clearing(f7)))
		assertNull(briefing.onState(null))
		assertEquals("F7 best 5:41", briefing.onState(lobby(f7))?.title)
	}

	/** docs/DESIGN.md "Toast": at GUI scale 4 a line up to 128 px finds a free spot; the slowest M7 and the widest split name fit. */
	@Test
	fun everyLineFitsAToastAtGuiScale4() {
		val slow = 1_199_900L // 19:59.9
		// `!!`: with a best or a last run there is always a briefing.
		for (floor in listOf(f7, m7)) {
			for (loss in Split.entries) {
				val b = LobbyBriefing.of(floor, slow, run(floor, true, slow, loss))!!
				for (line in listOfNotNull(b.title, b.body)) assertTrue(HudEditorTest.vanillaWidth(line) <= 128, line)
			}
			val failed = LobbyBriefing.of(floor, SplitTimes.UNKNOWN, run(floor, false, slow, null))!!
			for (line in listOfNotNull(failed.title, failed.body)) assertTrue(HudEditorTest.vanillaWidth(line) <= 128, line)
		}
	}

	@Test
	fun aRunOnAnUnknownFloorIsNotKept() {
		briefing.ended(FinishedRun(Optional.empty(), true, OptionalLong.of(1000), OptionalLong.empty(), OptionalInt.empty(),
			Optional.empty(), OptionalInt.empty(), OptionalInt.empty(), OptionalInt.empty(), Optional.empty(), false, true,
			SplitTimes.NONE))
		assertNull(briefing.onState(lobby(f7)))
	}
}
