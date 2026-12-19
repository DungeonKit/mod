package dev.dungeonkit.feature.briefing

import dev.dungeonkit.core.config.Config
import dev.dungeonkit.core.dungeon.RunPhase
import dev.dungeonkit.core.splits.Split
import dev.dungeonkit.core.splits.SplitBests
import dev.dungeonkit.core.splits.SplitStates
import dev.dungeonkit.core.splits.SplitTimes
import dev.dungeonkit.ui.Theme
import dev.dungeonkit.ui.Toasts
import dev.dungeonkit.ui.UiPrefs
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class LobbyBriefingFeatureTest {
	private val config = Config()
	private val prefs = object : UiPrefs {
		override fun reduceMotion() = false
		override fun colourblind() = false
	}
	private val toasts = Toasts(prefs)
	private val bests = SplitBests().apply { record(SplitStates.F7, SplitTimes.NONE.with(Split.END, 341_000)) }
	private val feature = LobbyBriefingFeature(config, bests, toasts) { 1_000L }
	private val lobby = SplitStates.at(SplitStates.F7, RunPhase.LOBBY, null, false, false)

	@Test
	fun onByDefaultAndAToastInTheLobby() {
		assertTrue(feature.enabled())
		feature.onState(lobby)
		toasts.update(1_000)
		val toast = toasts.visible().single()
		assertEquals("F7 best 5:41", toast.title())
		assertEquals(Theme.ACCENT, toast.colour())
	}

	@Test
	fun offSaysNothingButStillFollows() {
		config.feature("lobby_briefing").orElseThrow().setEnabled(false)
		feature.onState(lobby)
		toasts.update(1_000)
		assertTrue(toasts.visible().isEmpty())
		// The lobby was seen while off: turning it on doesn't brief the same lobby late.
		config.feature("lobby_briefing").orElseThrow().setEnabled(true)
		feature.onState(lobby)
		toasts.update(1_000)
		assertTrue(toasts.visible().isEmpty())
	}

	@Test
	fun theSampleIsTheLongForm() {
		val sample = feature.toastSample()
		assertEquals("F7 last 6:12, best 5:41", sample.title())
		assertEquals("Most lost: Blood cleared", sample.body())
	}
}
