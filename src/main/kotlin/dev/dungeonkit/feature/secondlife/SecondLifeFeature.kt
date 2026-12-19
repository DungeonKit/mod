package dev.dungeonkit.feature.secondlife

import dev.dungeonkit.core.alerts.AlertSounds
import dev.dungeonkit.core.alerts.Severity
import dev.dungeonkit.core.alerts.SoundOut
import dev.dungeonkit.core.alerts.Subtitle
import dev.dungeonkit.core.boss.BossWait
import dev.dungeonkit.core.boss.BossWaits
import dev.dungeonkit.core.config.Category
import dev.dungeonkit.core.config.Config
import dev.dungeonkit.core.config.FeatureSettings
import dev.dungeonkit.core.config.FeatureSpec
import dev.dungeonkit.core.config.OptionSpec
import dev.dungeonkit.core.dungeon.DungeonState
import dev.dungeonkit.core.dungeon.RunPhase
import dev.dungeonkit.core.hud.HudPosition
import dev.dungeonkit.core.hud.HudStack
import dev.dungeonkit.core.life.SecondLifeTimers
import dev.dungeonkit.core.model.SecondLife
import dev.dungeonkit.core.parse.ChatEvent
import dev.dungeonkit.core.text.TimeFormat
import dev.dungeonkit.ui.Alerts
import dev.dungeonkit.ui.Panel
import dev.dungeonkit.ui.Sigil
import dev.dungeonkit.ui.Theme
import dev.dungeonkit.ui.Toasts
import dev.dungeonkit.ui.UiPrefs
import dev.dungeonkit.ui.config.AlertPreview
import dev.dungeonkit.ui.config.AlertSample
import dev.dungeonkit.ui.config.ToastSample
import dev.dungeonkit.ui.hud.HudElement
import dev.dungeonkit.ui.hud.HudScene
import java.util.function.LongSupplier
import java.util.function.ToIntFunction

/**
 * "Second-life timer": when Bonzo's Mask, Spirit Mask or the Phoenix pet saves the player, an alert says which one was
 * used, a row says how long they can't die and then counts down to the next time, and a toast says when that is. The
 * logic is [SecondLifeTimers], which is fed while the feature is off too.
 *
 * The panel is for the boss fight. While clearing it would often be a sixth one beside a puzzle's or Room secrets, and
 * at GUI scale 4 there is room for five (docs/DESIGN.md "Type and spacing"), so that is an option. Alert and toast come in both.
 *
 * "First boss countdowns": in the boss fight the panel also counts down the waits of known length ([BossWait]): until Livid can
 * be hurt, until Maxor's and Goldor's parts start, a row each ("Livid 0:16.5"), gone at 0. For Livid an alert says "Hit Livid
 * now" then. Counted in client ticks ([BossWaits]), fed while the feature is off too.
 *
 * @param sound where alert sounds go; `null` for silent (tests)
 */
class SecondLifeFeature(
	config: Config, private val alerts: Alerts?, private val sound: SoundOut?, private val toasts: Toasts?,
	private val now: LongSupplier, textWidth: ToIntFunction<String>, private val prefs: UiPrefs,
) : HudElement {
	companion object {
		const val CLEAR_KEY = "while_clearing"
		const val USED_KEY = "used_alert"
		const val READY_KEY = "ready_toast"
		const val WAITS_KEY = "boss_waits"
		const val LIVID_KEY = "livid_alert"

		@JvmField
		val SPEC: FeatureSpec = FeatureSpec.of("second_life", "Second-life timer",
			"Shows how long Bonzo's Mask, Spirit Mask and Phoenix need to save you again, and the boss fights' fixed waits.",
			Category.RUN_INFO, true,
			OptionSpec.bool(CLEAR_KEY, "Panel while clearing",
				"Shows the panel before the boss fight too, not only during it.", false),
			OptionSpec.bool(USED_KEY, "Used alert", "Alerts when one of them has saved you.", true),
			OptionSpec.bool(READY_KEY, "Ready message", "Shows a small message when one can save you again.", true),
			OptionSpec.bool(WAITS_KEY, "Boss countdowns",
				"Counts down until Livid can be hurt and until Maxor's and Goldor's parts start.", true),
			OptionSpec.bool(LIVID_KEY, "Hit Livid alert", "Alerts when Livid can be hurt.", true),
			AlertSounds.soundOption("the alert"), AlertSounds.volumeOption())

		/** In the default top-left column ([HudStack]); hidden while nothing is on cooldown, so it leaves no hole. */
		@JvmField
		val DEFAULT_POSITION: HudPosition = HudStack.COLUMN
		private val BOSS_ONLY = setOf(HudScene.BOSS)
		private val WITH_CLEAR = setOf(HudScene.CLEARING, HudScene.BOSS)

		const val TITLE = "Cooldowns"
		private val ITEMS = SecondLife.entries.toTypedArray()
		private val WAITS = BossWait.entries.toTypedArray()
		/** The longest wait, as its row is reserved. */
		private val WAIT_WIDEST = wait(BossWaits.tenths(WAITS.maxOf { it.ticks }))

		const val LIVID_TITLE = "Hit Livid now"
		private val LIVID_SUBTITLE = Subtitle.explaining("He can take damage from now on")

		private fun usedTitle(item: SecondLife) = item.itemName() + " used"

		private fun usedSubtitle(item: SecondLife) = Subtitle.detail("You can't die for ${item.safeSeconds()} seconds")

		private fun readyTitle(item: SecondLife) = item.itemName() + " ready"

		/** Good news, and a moment to act on that the player is waiting for anyway: the soft sound. */
		private fun lividAlert() = AlertSample(Sigil.SWORD, LIVID_TITLE, LIVID_SUBTITLE, Theme.INFO, Severity.INFO)

		/**
		 * A row per item on cooldown, always in the same order: "Safe 3s" (success) while you can't die, then the time until it
		 * can save you again. As wide as every item's widest form from the start, so neither a second save nor the change
		 * from "Safe" to a time moves anything. "Safe" says it without the colour, so it has no colourblind glyph: with one the
		 * panel would cover the chat at GUI scale 4. Then a row per running boss wait (tenths of a second in [values] after the
		 * items), reserved with the longest wait only while [waits] is on, so the panel is as wide as before with it off.
		 */
		private fun fill(p: Panel, values: IntArray, colourblind: Boolean, waits: Boolean) {
			p.clearRows()
			p.header(TITLE, null, 0)
			for (item in ITEMS) {
				p.reserve(item.shortName(), null, safe(item.safeSeconds()))
				val v = values[item.ordinal]
				if (v > 0) p.row(item.shortName(), TimeFormat.seconds(v.toLong()))
				else if (v < 0) p.row(item.shortName(), safe(-v)).valueColour(Theme.verdict(true, colourblind))
			}
			if (!waits) return
			for (w in WAITS) {
				p.reserve(w.label, null, WAIT_WIDEST)
				val tenths = values[ITEMS.size + w.ordinal]
				if (tenths > 0) p.row(w.label, wait(tenths))
			}
		}

		private fun wait(tenths: Int) = TimeFormat.clock(tenths * 100L)

		private fun safe(seconds: Int) = "Safe ${seconds}s"
	}

	private val settings: FeatureSettings = config.register(SPEC)
	private val timers = SecondLifeTimers()
	private val waits = BossWaits()
	private val livePanel = Panel(textWidth).sigil(Sigil.MASK).motion(prefs)
	private val previewPanel = Panel(textWidth).sigil(Sigil.MASK)
	private var previewColourblind = prefs.colourblind()
	private var phase = RunPhase.NONE
	/**
	 * What the live panel says per item: seconds until ready, or minus the seconds still safe; then per boss wait the tenths of a
	 * second still to wait; 0 for no row.
	 */
	private val shown = IntArray(ITEMS.size + WAITS.size)
	private val next = IntArray(ITEMS.size + WAITS.size)
	private var shownColourblind = false
	private var shownWaits = true
	private var previewWaits = true

	init {
		fillPreview()
	}

	override fun id(): String = SPEC.id()

	override fun name(): String = SPEC.name()

	override fun defaultPosition(): HudPosition = DEFAULT_POSITION

	override fun enabled(): Boolean = settings.enabled()

	/** Every state the tracker publishes. */
	fun onState(s: DungeonState?) {
		timers.onState(s)
		phase = s?.phase() ?: RunPhase.NONE
		if (phase != RunPhase.CLEARING && phase != RunPhase.BOSS) waits.clear()
	}

	/** Every parsed chat event. */
	fun onChat(event: ChatEvent) {
		val at = now.asLong
		waits.onChat(event)
		timers.onChat(event, at).filter { settings.enabled() && settings.options().bool(USED_KEY) }.ifPresent { item ->
			alerts?.show(Sigil.MASK, usedTitle(item), usedSubtitle(item), Theme.INFO, Severity.INFO, at)
			AlertSounds.play(settings, sound, Severity.INFO)
		}
	}

	/** Every client tick: a cooldown or a boss wait ends without a chat line. */
	fun onTick() {
		val at = now.asLong
		if (waits.tick() == BossWait.LIVID && phase == RunPhase.BOSS && settings.enabled() && settings.options().bool(LIVID_KEY)) {
			alerts?.show(Sigil.SWORD, LIVID_TITLE, LIVID_SUBTITLE, Theme.INFO, Severity.INFO, at)
			AlertSounds.play(settings, sound, Severity.INFO)
		}
		for (item in timers.tick(at)) {
			if (settings.enabled() && settings.options().bool(READY_KEY)) {
				toasts?.push(Sigil.MASK, readyTitle(item), null, Theme.ACCENT, at)
			}
		}
	}

	/** Preview for the config screen: the alert [option] switches on ([AlertPreview.sample]); `null` while it is off. */
	fun alertSample(option: String?): AlertSample? {
		val options = settings.options()
		if (AlertPreview.shows(options, USED_KEY, option)) {
			val item = SecondLife.BONZO_MASK
			return AlertSample(Sigil.MASK, usedTitle(item), usedSubtitle(item), Theme.INFO, Severity.INFO)
		}
		return if (AlertPreview.shows(options, LIVID_KEY, option)) lividAlert() else null
	}

	/** Preview for the config screen; `null` while the toast is turned off. */
	fun toastSample(): ToastSample? {
		if (!settings.options().bool(READY_KEY)) return null
		return ToastSample(Sigil.MASK, readyTitle(SecondLife.BONZO_MASK), null, Theme.ACCENT)
	}

	/** The boss fight, and the clear if the option says so (as [inView]). */
	override fun scenes(): Set<HudScene> = if (settings.options().bool(CLEAR_KEY)) WITH_CLEAR else BOSS_ONLY

	override fun preview(): Panel {
		val waitsOn = settings.options().bool(WAITS_KEY)
		if (prefs.colourblind() != previewColourblind || waitsOn != previewWaits) {
			previewColourblind = prefs.colourblind()
			previewWaits = waitsOn
			fillPreview()
		}
		return previewPanel.layout()
	}

	/**
	 * One in each form: counting down, and just used. No boss wait: a third row would make the usual form taller than the room
	 * the default layout keeps for it; the waits' rows are reserved, so one coming doesn't widen it.
	 */
	private fun fillPreview() {
		val sample = IntArray(ITEMS.size + WAITS.size)
		sample[SecondLife.BONZO_MASK.ordinal] = 134
		sample[SecondLife.PHOENIX_PET.ordinal] = -SecondLife.PHOENIX_PET.safeSeconds()
		fill(previewPanel, sample, previewColourblind, previewWaits)
	}

	private fun inView() = phase == RunPhase.BOSS || phase == RunPhase.CLEARING && settings.options().bool(CLEAR_KEY)

	override fun live(): Panel? {
		var any = false
		val at = now.asLong
		if (inView()) {
			for (i in ITEMS.indices) {
				val safe = timers.safeSecondsLeft(ITEMS[i], at)
				next[i] = if (safe > 0) -safe else timers.secondsLeft(ITEMS[i], at)
				any = any or (next[i] != 0)
			}
		}
		val waitsOn = settings.options().bool(WAITS_KEY)
		for (w in WAITS) {
			val tenths = if (waitsOn && phase == RunPhase.BOSS) BossWaits.tenths(waits.ticksLeft(w)) else 0
			next[ITEMS.size + w.ordinal] = tenths
			any = any or (tenths != 0)
		}
		if (!any) return null
		livePanel.now(at)
		val cb = prefs.colourblind()
		if (cb != shownColourblind || waitsOn != shownWaits || !next.contentEquals(shown)) {
			shownColourblind = cb
			shownWaits = waitsOn
			next.copyInto(shown)
			fill(livePanel, shown, cb, waitsOn)
		}
		return livePanel.layout()
	}
}
