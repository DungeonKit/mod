package dev.dungeonkit.feature.puzzles

import dev.dungeonkit.core.config.Category
import dev.dungeonkit.core.config.Config
import dev.dungeonkit.core.dungeon.RunPhase
import dev.dungeonkit.core.model.Puzzle
import dev.dungeonkit.core.model.Puzzle.State.FAILED
import dev.dungeonkit.core.model.Puzzle.State.PENDING
import dev.dungeonkit.core.model.Puzzle.State.SOLVED
import dev.dungeonkit.core.puzzle.PuzzleFailsTest.Companion.WEIRDOS
import dev.dungeonkit.core.puzzle.PuzzleFailsTest.Companion.blaze
import dev.dungeonkit.core.puzzle.PuzzleFailsTest.Companion.quiz
import dev.dungeonkit.core.puzzle.PuzzleFailsTest.Companion.state
import dev.dungeonkit.ui.HudEditorTest
import dev.dungeonkit.ui.Theme
import dev.dungeonkit.ui.Toasts
import dev.dungeonkit.ui.UiPrefs
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class PuzzleFailsFeatureTest {
	private val config = Config()
	private val prefs = object : UiPrefs {
		override fun reduceMotion() = false
		override fun colourblind() = false
	}
	private val toasts = Toasts(prefs)
	private val feature = PuzzleFailsFeature(config, toasts, { 1_000L }, HudEditorTest::vanillaWidth)
	private val settings get() = config.feature(PuzzleFailsFeature.SPEC.id()).orElseThrow()

	private fun start(vararg puzzles: Puzzle) {
		feature.onState(state(phase = RunPhase.LOBBY, count = null))
		feature.onState(state(*puzzles))
	}

	private fun shown(): List<Pair<String, String?>> {
		toasts.update(1_000)
		return toasts.visible().map { it.title() to it.body() }
	}

	@Test
	fun spec() {
		assertEquals(Category.PUZZLES, PuzzleFailsFeature.SPEC.category())
		assertTrue(PuzzleFailsFeature.SPEC.enabledByDefault())
	}

	@Test
	fun aFailIsAWarningWithWhoAndTheDraft() {
		start(WEIRDOS, quiz(PENDING))
		feature.onLine("[STATUE] Oruo the Omniscient: Steve chose the wrong answer! I shall never forget this moment of misrememberance.")
		feature.onState(state(WEIRDOS, quiz(FAILED)))
		assertEquals(listOf("Quiz failed by Steve" to PuzzleFailsFeature.DRAFT), shown())
		assertEquals(Theme.WARNING, toasts.visible().single().colour())
	}

	/** At GUI scale 4 a line may be 128 px wide: a long name and player drop the player. */
	@Test
	fun aLongTitleDropsThePlayerAndEveryLineFits() {
		start(blaze(PENDING))
		feature.onLine("PUZZLE FAIL! Alex_01_abcdefgh killed a Blaze in the wrong order! Yikes!")
		feature.onState(state(blaze(FAILED)))
		feature.onLine("You used the Architect's First Draft to reset Higher Or Lower!")
		assertEquals(listOf("Higher Or Lower failed" to PuzzleFailsFeature.DRAFT, "Higher Or Lower" to "Open again"), shown())
		for ((title, body) in shown()) for (line in listOfNotNull(title, body))
			assertTrue(HudEditorTest.vanillaWidth(line) <= PuzzleFailsFeature.LINE_MAX, line)
	}

	@Test
	fun openAgainIsQuietAndDoneIsOffByDefault() {
		start(WEIRDOS, quiz(PENDING))
		feature.onState(state(WEIRDOS, quiz(FAILED)))
		feature.onState(state(WEIRDOS, quiz(SOLVED)))
		assertEquals(listOf("Quiz failed" to PuzzleFailsFeature.DRAFT, "Quiz is open again" to null), shown())
		assertEquals(Theme.TEXT_PRIMARY, toasts.visible()[1].colour())
	}

	@Test
	fun doneWhenItsOptionIsOn() {
		settings.options().set(PuzzleFailsFeature.DONE_KEY, true)
		start(WEIRDOS, quiz(PENDING))
		feature.onState(state(WEIRDOS, quiz(SOLVED)))
		assertEquals(listOf(PuzzleFailsFeature.DONE to null), shown())
	}

	@Test
	fun offSaysNothingAndReplaysNothing() {
		settings.setEnabled(false)
		start(WEIRDOS, quiz(PENDING))
		feature.onState(state(WEIRDOS, quiz(FAILED)))
		settings.setEnabled(true)
		feature.onState(state(WEIRDOS, quiz(FAILED)))
		assertEquals(listOf<Pair<String, String?>>(), shown())
		settings.options().set(PuzzleFailsFeature.OPEN_KEY, false)
		feature.onState(state(WEIRDOS, quiz(PENDING)))
		assertEquals(listOf<Pair<String, String?>>(), shown(), "open again is off")
	}

	@Test
	fun theSampleIsTheFirstOptionThatIsOn() {
		assertEquals("Quiz failed by Steve", feature.toastSample()?.title())
		settings.options().set(PuzzleFailsFeature.FAIL_KEY, false)
		assertEquals("Quiz is open again", feature.toastSample()?.title())
		settings.options().set(PuzzleFailsFeature.OPEN_KEY, false)
		assertNull(feature.toastSample())
		settings.options().set(PuzzleFailsFeature.DONE_KEY, true)
		assertEquals(PuzzleFailsFeature.DONE, feature.toastSample()?.title())
	}
}
