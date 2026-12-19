package dev.dungeonkit.core.splits

import com.google.gson.JsonParser
import dev.dungeonkit.core.Samples
import dev.dungeonkit.core.dungeon.DungeonState
import dev.dungeonkit.core.dungeon.DungeonTracker
import dev.dungeonkit.core.dungeon.RunPhase
import dev.dungeonkit.core.model.BossPhase
import dev.dungeonkit.core.model.BossStep
import dev.dungeonkit.core.model.Floor
import dev.dungeonkit.core.parse.ChatEvent
import dev.dungeonkit.core.parse.ChatParser
import dev.dungeonkit.core.parse.ScoreboardParser
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import java.util.Optional
import java.util.OptionalDouble
import java.util.OptionalInt

/** The parts of the floor 1 to 6 boss fights: from their lines to rows of Run splits with bests. */
class BossStepSplitsTest {
	private val lines = Samples.lines("chat_boss_steps.txt")
	private val f3 = Floor(false, 3)
	private val m6 = Floor(true, 6)

	private fun line(text: String) = lines.first { it.contains(text) }

	private fun state(floor: Floor?, phase: RunPhase, secs: Int?, step: BossStep? = null): DungeonState {
		val blood = phase != RunPhase.LOBBY && (secs ?: 0) >= 150
		return DungeonState(true, true, Optional.ofNullable(floor), phase, OptionalInt.empty(),
			if (secs == null) OptionalInt.empty() else OptionalInt.of(secs), listOf(), Optional.empty(), OptionalInt.empty(),
			OptionalDouble.empty(), OptionalInt.empty(), OptionalInt.empty(), OptionalInt.empty(), listOf(), 0, false, blood || secs != null && secs >= 61,
			blood, Optional.empty(), Optional.empty(), OptionalInt.empty(), Optional.empty(), OptionalInt.empty(), false,
			phase == RunPhase.END, false, Optional.ofNullable(step))
	}

	/** A witnessed F3 run: blood at 1:01 and 2:30, boss 3:32, the Professor 4:40, Guardifessor 5:50, end 6:40. */
	private fun f3Run(floor: Floor = f3) = listOf(
		state(floor, RunPhase.LOBBY, null), state(floor, RunPhase.CLEARING, 0), state(floor, RunPhase.CLEARING, 61),
		state(floor, RunPhase.CLEARING, 150), state(floor, RunPhase.BOSS, 212), state(floor, RunPhase.BOSS, 280, BossStep.PROFESSOR),
		state(floor, RunPhase.BOSS, 350, BossStep.GUARDIFESSOR), state(floor, RunPhase.END, 400, BossStep.GUARDIFESSOR))

	private fun tracker() = SplitTracker(RunClock { 0L })

	private fun feed(states: List<DungeonState>) = tracker().also { t -> states.forEach { t.update(it) } }

	@Test
	fun theParserKeepsWhatTheBossSaid() {
		assertEquals(Optional.of(ChatEvent.BossDialogue("Sadan", "ENOUGH!")), ChatParser.parse(line("ENOUGH!")))
		assertEquals(Optional.of(ChatEvent.BossDialogue("The Professor", "Oh? You found my Guardians' one weakness?")),
			ChatParser.parse(line("weakness")))
		for (step in BossStep.entries) {
			val d = ChatParser.parse(line(step.line)).orElseThrow() as ChatEvent.BossDialogue
			assertEquals(step, BossStep.of(Floor(false, step.floor), d.boss(), d.text()), step.name)
			assertEquals(step, BossStep.of(Floor(true, step.floor), d.boss(), d.text()), "Master Mode: ${step.name}")
		}
	}

	@Test
	fun onlyOnItsOwnFloorAndOnlyItsOwnLine() {
		assertNull(BossStep.of(null, "Sadan", "ENOUGH!"), "floor not known")
		assertNull(BossStep.of(Floor(false, 7), "Sadan", "ENOUGH!"))
		assertNull(BossStep.of(m6, "Sadan", "So you made it all the way here... Now you wish to defy me? Sadan?!"), "the opening line")
		assertNull(BossStep.of(m6, "Sadan", "ENOUGH"))
		assertNull(BossStep.of(m6, "Livid", "ENOUGH!"))
	}

	private fun f3Tracker(): DungeonTracker {
		val sidebar = Samples.lines("scoreboard_f7_clearing.txt").map { it.replace("(F7)", "(F3)") }
		return DungeonTracker().also { it.onScoreboard(ScoreboardParser.parse(sidebar.first(), sidebar.drop(1))) }
	}

	@Test
	fun theTrackerMovesThePartOnAndNeverBack() {
		val t = f3Tracker()
		t.onChatLine(line("terrible news"))
		assertEquals(RunPhase.BOSS, t.state().phase())
		assertEquals(Optional.empty<BossStep>(), t.state().bossStep())
		t.onChatLine(line("weakness"))
		assertEquals(Optional.of(BossStep.PROFESSOR), t.state().bossStep())
		t.onChatLine(line("ultimate technique"))
		assertEquals(Optional.of(BossStep.GUARDIFESSOR), t.state().bossStep())
		t.onChatLine(line("weakness"))
		assertEquals(Optional.of(BossStep.GUARDIFESSOR), t.state().bossStep(), "a late line changes nothing")
		assertEquals(Optional.empty<BossPhase>(), t.state().bossPhase())
	}

	@Test
	fun anotherFloorsLineIsNoPart() {
		val t = f3Tracker()
		t.onChatLine(line("terrible news"))
		t.onChatLine(line("ENOUGH!"))
		assertEquals(Optional.empty<BossStep>(), t.state().bossStep())
	}

	@Test
	fun eachFloorHasItsOwnRowsAndAtMostTwo() {
		fun rows(floor: Floor?) = Split.values().filter { it.bossStep().isPresent && it.on(Optional.ofNullable(floor)) }
		assertEquals(listOf(Split.PROFESSOR, Split.GUARDIFESSOR), rows(f3))
		assertEquals(listOf(Split.GIANTS, Split.SADAN), rows(m6))
		assertEquals(listOf(Split.BONZO_AGAIN), rows(Floor(true, 1)))
		assertEquals(listOf<Split>(), rows(Floor(false, 7)))
		assertEquals(listOf<Split>(), rows(Floor(true, 7)))
		assertEquals(listOf<Split>(), rows(null), "a floor not known yet")
		assertEquals(listOf<Split>(), rows(Floor.ENTRANCE))
		for (n in 1..6) assertTrue(rows(Floor(false, n)).size in 1..2, "floor $n")
		assertEquals("Bonzo again", Split.BONZO_AGAIN.label())
		assertEquals("guardifessor", Split.GUARDIFESSOR.key())
	}

	@Test
	fun aWitnessedRunTimesEachPart() {
		val t = feed(f3Run())
		assertEquals(212_000, t.time(Split.BOSS))
		assertEquals(280_000, t.time(Split.PROFESSOR))
		assertEquals(350_000, t.time(Split.GUARDIFESSOR))
		assertEquals(400_000, t.time(Split.END))
		assertEquals(listOf(Split.BLOOD_OPEN, Split.BLOOD_CLEARED, Split.BOSS, Split.PROFESSOR, Split.GUARDIFESSOR, Split.END),
			SplitTable.of(Optional.of(f3), t.times(), SplitTimes.NONE).rows().map { it.split() })
	}

	@Test
	fun aMissedLineStaysUnknownAndIsNotTimedAtTheNext() {
		val run = f3Run().filter { it.bossStep() != Optional.of(BossStep.PROFESSOR) }
		val t = feed(run)
		assertEquals(SplitTimes.UNKNOWN, t.time(Split.PROFESSOR))
		assertEquals(350_000, t.time(Split.GUARDIFESSOR))
	}

	@Test
	fun joinedAfterAPartItIsNotTimedAndNeitherIsTheEntry() {
		val t = tracker()
		t.update(state(f3, RunPhase.CLEARING, 200))
		t.update(state(f3, RunPhase.BOSS, 300, BossStep.PROFESSOR))
		assertEquals(SplitTimes.UNKNOWN, t.time(Split.BOSS), "the entry was missed")
		assertEquals(300_000, t.time(Split.PROFESSOR), "its line is the moment itself")
		val late = tracker()
		late.update(state(f3, RunPhase.BOSS, 300, BossStep.PROFESSOR))
		assertEquals(SplitTimes.UNKNOWN, late.time(Split.PROFESSOR), "had passed when the run was first seen")
		assertEquals(SplitTimes.UNKNOWN, late.time(Split.BOSS))
	}

	@Test
	fun aPartNeverHeardIsNoRowAndTheEndRunsFromTheEntry() {
		val t = feed(f3Run().map { if (it.bossStep().isPresent) state(f3, it.phase(), it.elapsedSeconds().asInt) else it })
		val rows = SplitTable.of(Optional.of(f3), t.times(), SplitTimes.NONE).rows()
		assertEquals(listOf(Split.BLOOD_OPEN, Split.BLOOD_CLEARED, Split.BOSS, Split.END), rows.map { it.split() })
		assertEquals(java.util.OptionalLong.of(188_000), rows.last().segment())
		val bests = SplitBests()
		bests.record(f3, t.times())
		assertEquals(188_000, bests.fight(f3))
		val withBest = SplitTable.of(Optional.of(f3), SplitTimes.NONE.with(Split.BOSS, 212_000), feed(f3Run()).times()).rows()
		assertEquals(6, withBest.size, "a part with a best keeps its row before it is heard")
	}

	@Test
	fun bestsAndDeltasLikeTheFloor7Rows() {
		val bests = SplitBests()
		val first = feed(f3Run())
		bests.record(f3, first.times())
		val faster = f3Run().map {
			if (it.bossStep() == Optional.of(BossStep.PROFESSOR) && it.phase() == RunPhase.BOSS) state(f3, RunPhase.BOSS, 270, BossStep.PROFESSOR) else it
		}
		val improved = bests.record(f3, feed(faster).times())
		assertEquals(setOf(Split.PROFESSOR), improved)
		assertEquals(270_000, bests.of(f3).get(Split.PROFESSOR))
		assertEquals(70_000, bests.saved(f3).segments().get(Split.GUARDIFESSOR), "Guardifessor from the Professor")
		assertEquals(50_000, bests.saved(f3).segments().get(Split.END), "the end from Guardifessor")
		assertEquals(178_000, bests.fight(f3), "58 + 70 + 50 from two runs")
		val table = SplitTable.of(Optional.of(f3), first.times(), bests.of(f3))
		assertEquals(java.util.OptionalLong.of(10_000), table.rows().first { it.split() == Split.PROFESSOR }.delta())
	}

	@Test
	fun oldBestsKeepTheirKeysAndTheNewOnesComeIn() {
		val old = SplitBests.fromJson(JsonParser.parseString(
			"""{"version":1,"floors":{"F3":{"boss":200000,"end":390000,"segments":{"end":190000}},"M7":{"storm":250000}}}"""))
		assertEquals(390_000, old.of(f3).get(Split.END))
		assertEquals(250_000, old.of(Floor(true, 7)).get(Split.STORM))
		assertEquals(190_000, old.fight(f3), "bests from before the rows: End's segment runs from the entry")
		old.record(f3, feed(f3Run()).times())
		assertEquals(188_000, old.fight(f3), "68 + 70 + 50 once a run had them")
		assertEquals(200_000, old.of(f3).get(Split.BOSS), "kept: slower run")
		assertEquals(390_000, old.of(f3).get(Split.END))
		assertEquals(280_000, old.of(f3).get(Split.PROFESSOR))
		val json = old.toJson().toString()
		assertTrue(json.contains("\"professor\":280000") && json.contains("\"guardifessor\":350000"), json)
		assertEquals(280_000, SplitBests.fromJson(JsonParser.parseString(json)).of(f3).get(Split.PROFESSOR))
		assertEquals(SplitTimes.UNKNOWN,
			SplitBests.fromJson(JsonParser.parseString("""{"version":1,"floors":{"F7":{"professor":1000}}}""")).of(Floor(false, 7)).get(Split.PROFESSOR),
			"a part on another floor is junk")
	}
}
