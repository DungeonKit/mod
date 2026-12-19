package dev.dungeonkit.feature.score

import dev.dungeonkit.core.config.Config
import dev.dungeonkit.core.dungeon.DungeonState
import dev.dungeonkit.core.dungeon.RunPhase
import dev.dungeonkit.core.model.Floor
import dev.dungeonkit.core.model.Puzzle
import dev.dungeonkit.ui.Panel
import dev.dungeonkit.ui.Theme
import dev.dungeonkit.ui.UiPrefs
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import java.util.Optional
import java.util.OptionalDouble
import java.util.OptionalInt

class ScoreHudLostTest {
	private val f7 = Floor(false, 7)
	private var clock = 0L
	private var state: DungeonState? = null
	private val config = Config()
	private val hud = ScoreHud(config, { state }, null, { clock }, { it.length * 6 }, UiPrefs.fixed(false, false))

	/** F7 with every room, 7:00 of 14:00, all 40 of 40 secrets; what is lost is given. */
	private fun run(phase: RunPhase, deaths: Int = 0, crypts: Int = 5, puzzles: List<Puzzle> = emptyList(),
		score: Int? = null, mimic: Boolean = true): DungeonState {
		val s = DungeonState(true, true, Optional.of(f7), phase, OptionalInt.of(100), OptionalInt.of(420), listOf(),
			Optional.empty(), OptionalInt.of(40), OptionalDouble.of(100.0), OptionalInt.of(crypts), OptionalInt.of(deaths),
			OptionalInt.of(puzzles.size), puzzles, 0, false, false, false, Optional.empty(), Optional.empty(),
			score?.let { OptionalInt.of(it) } ?: OptionalInt.empty(), Optional.empty(), OptionalInt.empty(), true, phase == RunPhase.END)
		return if (mimic) s.withMimicKilled() else s
	}

	private fun publish(s: DungeonState) {
		state = s
		hud.onState(s)
	}

	private fun rows(p: Panel): List<Pair<String, String>> = (0 until p.rowCount()).map { p.rowAt(it).label() to p.rowAt(it).shownValue() }

	@Test
	fun forFifteenSecondsAfterTheRunLargestFirstAtMostFour() {
		val fail = Puzzle("Ice Fill", Puzzle.State.FAILED)
		publish(run(RunPhase.BOSS, deaths = 3, crypts = 2, puzzles = listOf(fail)))
		assertEquals("Skill", rows(hud.live()!!).first().first) // !!: in a dungeon there is a panel
		clock = 1_000
		val end = run(RunPhase.END, deaths = 3, crypts = 2, puzzles = listOf(fail), mimic = false)
		publish(end)
		val p = hud.live()!!
		assertEquals(listOf("Ice Fill" to "-10", "Deaths" to "-5", "Crypts" to "-3", "Mimic" to "-2"), rows(p))
		assertEquals(Theme.WARNING, p.rowAt(0).shownColour())
		assertTrue(p.rowCount() <= ScoreHud.LOST_ROWS)
		clock = 1_000 + ScoreHud.LOST_MS - 1
		assertEquals("Ice Fill", rows(hud.live()!!).first().first)
		clock = 1_000 + ScoreHud.LOST_MS
		assertEquals("Skill", rows(hud.live()!!).first().first, "the usual parts once the time is up")
		// The same run's later states don't bring it back.
		publish(end.withMimicKilled())
		assertEquals("Skill", rows(hud.live()!!).first().first)
	}

	@Test
	fun nothingLostIsFullScore() {
		publish(run(RunPhase.END, score = 307))
		assertEquals(listOf(ScoreHud.FULL_SCORE to ""), rows(hud.live()!!))
	}

	@Test
	fun aRealScoreThatIsNotTheEstimateMarksTheRows() {
		publish(run(RunPhase.END, deaths = 1, score = 301))
		val p = hud.live()!!
		assertEquals("301", p.hero().shownValue())
		assertEquals(listOf("Deaths" to "≈-1"), rows(p))
		assertEquals(Theme.TEXT_SECONDARY, p.rowAt(0).shownColour())
		// The same as the estimate: plain.
		val again = ScoreHud(Config(), { state }, null, { clock }, { it.length * 6 }, UiPrefs.fixed(false, false))
		state = run(RunPhase.END, deaths = 1, score = 306)
		again.onState(state)
		assertEquals(listOf("Deaths" to "-1"), rows(again.live()!!))
	}

	@Test
	fun theOptionOffKeepsTheParts() {
		config.feature(ScoreHud.SPEC.id()).orElseThrow().options().set(ScoreHud.LOST_KEY, false)
		publish(run(RunPhase.END, deaths = 2))
		assertEquals("Skill", rows(hud.live()!!).first().first)
	}

	@Test
	fun aNewRunStartsAfresh() {
		publish(run(RunPhase.END, deaths = 2))
		clock = ScoreHud.LOST_MS
		publish(run(RunPhase.CLEARING))
		state = null
		hud.onState(DungeonState.OUTSIDE)
		clock += 60_000
		publish(run(RunPhase.END, deaths = 2))
		assertEquals("Deaths", rows(hud.live()!!).first().first)
	}
}
