package dev.dungeonkit.feature.secondlife

import dev.dungeonkit.core.Samples
import dev.dungeonkit.core.alerts.Severity
import dev.dungeonkit.core.config.Config
import dev.dungeonkit.core.dungeon.RunPhase
import dev.dungeonkit.core.model.SecondLife
import dev.dungeonkit.core.parse.ChatEvent
import dev.dungeonkit.core.parse.ChatParser
import dev.dungeonkit.core.splits.SplitStates
import dev.dungeonkit.ui.Alerts
import dev.dungeonkit.ui.Panel
import dev.dungeonkit.ui.Sigil
import dev.dungeonkit.ui.Theme
import dev.dungeonkit.ui.UiPrefs
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

/** "First boss countdowns": the boss waits' rows on the Cooldowns panel and the "Hit Livid now" alert. */
class BossCountdownsTest {
	private val config = Config()
	private val prefs = UiPrefs.fixed(false, false)
	private val alerts = Alerts(prefs)
	private val played = mutableListOf<Severity>()
	private var clock = 50_000L
	private val feature = SecondLifeFeature(config, alerts, { s, _ -> played.add(s) }, null, { clock }, { it.length * 6 }, prefs)
	private val lines = Samples.lines("chat_boss_waits.txt")
	private val options get() = config.feature("second_life").orElseThrow().options()

	private fun say(i: Int) = feature.onChat(ChatParser.parse(lines[i]).orElseThrow())

	private fun ticks(n: Int) = repeat(n) {
		clock += 50
		feature.onTick()
	}

	private fun rows(p: Panel?): String = if (p == null) "none"
	else (0 until p.rowCount()).joinToString(", ") { p.rowAt(it).label() + " " + p.rowAt(it).shownValue() }

	private fun inBoss() = feature.onState(SplitStates.at(SplitStates.F7, RunPhase.BOSS, 100, true, true))

	@Test
	fun lividCountsDownAndTheAlertComesAtZero() {
		inBoss()
		say(0)
		assertEquals("Livid 0:17.0", rows(feature.live()))
		ticks(1)
		assertEquals("Livid 0:17.0", rows(feature.live()), "339 ticks round up")
		ticks(2)
		assertEquals("Livid 0:16.9", rows(feature.live()))
		ticks(336)
		assertEquals("Livid 0:00.1", rows(feature.live()))
		assertFalse(alerts.visible(clock))
		ticks(1)
		assertNull(feature.live(), "gone at 0")
		assertTrue(alerts.visible(clock))
		assertEquals(SecondLifeFeature.LIVID_TITLE, alerts.title())
		assertEquals(listOf(Severity.INFO), played)
		ticks(400)
		assertEquals(listOf(Severity.INFO), played, "says nothing more")
	}

	@Test
	fun maxorAndGoldorHaveTheirRowsAfterTheMasks() {
		inBoss()
		say(1)
		assertEquals("Maxor 0:04.2", rows(feature.live()))
		ticks(83)
		assertNull(feature.live())
		feature.onChat(ChatEvent.LifeSaved(SecondLife.SPIRIT_MASK))
		say(2)
		assertEquals("Spirit Safe 3s, Goldor 0:03.1", rows(feature.live()))
		assertFalse(alerts.title() == SecondLifeFeature.LIVID_TITLE)
	}

	@Test
	fun offOptionsShowAndSayNothing() {
		inBoss()
		options.set(SecondLifeFeature.WAITS_KEY, false)
		options.set(SecondLifeFeature.LIVID_KEY, false)
		say(0)
		assertNull(feature.live())
		ticks(340)
		assertFalse(alerts.visible(clock))
		options.set(SecondLifeFeature.WAITS_KEY, true)
		say(0)
		assertEquals("Livid 0:17.0", rows(feature.live()), "counted while off, so turning it on shows it")
	}

	@Test
	fun onlyInTheBossAndClearedOutOfTheRun() {
		feature.onState(SplitStates.at(SplitStates.F7, RunPhase.CLEARING, 100, false, false))
		say(1)
		assertNull(feature.live(), "not before the boss")
		inBoss()
		assertEquals("Maxor 0:04.2", rows(feature.live()))
		feature.onState(null)
		inBoss()
		assertNull(feature.live(), "left the run: gone")
	}

	@Test
	fun theWaitsRowsKeepTheirRoomAndOffKeepsTheOldWidth() {
		val preview = feature.preview()
		assertEquals("Bonzo 2:14, Phoenix Safe 4s", rows(preview))
		val withWaits = preview.width()
		options.set(SecondLifeFeature.WAITS_KEY, false)
		assertEquals("Bonzo 2:14, Phoenix Safe 4s", rows(feature.preview()))
		assertTrue(feature.preview().width() <= withWaits)
		options.set(SecondLifeFeature.WAITS_KEY, true)
		inBoss()
		say(1)
		val maxor = feature.live()!!.width() // a wait is running in the boss, so there is a panel
		say(0)
		assertEquals(maxor, feature.live()!!.width(), "a longer wait doesn't widen it") // as above
	}

	@Test
	fun theAlertPreviewHasItsOwnSigil() {
		val livid = feature.alertSample(SecondLifeFeature.LIVID_KEY)!! // the option is on by default
		assertEquals(Sigil.SWORD, livid.sigil())
		assertEquals(Theme.INFO, livid.colour())
		assertEquals(Sigil.MASK, feature.alertSample(null)!!.sigil(), "the first alert that is on")
		options.set(SecondLifeFeature.USED_KEY, false)
		assertEquals(Sigil.SWORD, feature.alertSample(null)!!.sigil()) // Livid's is still on
		options.set(SecondLifeFeature.LIVID_KEY, false)
		assertNull(feature.alertSample(SecondLifeFeature.LIVID_KEY))
		assertNull(feature.alertSample(null))
	}
}
