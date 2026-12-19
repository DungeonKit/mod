package dev.dungeonkit.feature.target

import dev.dungeonkit.core.config.Category
import dev.dungeonkit.core.config.Config
import dev.dungeonkit.core.config.FeatureSettings
import dev.dungeonkit.core.config.FeatureSpec
import dev.dungeonkit.core.config.OptionSpec
import dev.dungeonkit.core.dungeon.DungeonState
import dev.dungeonkit.core.hud.HudAnchor
import dev.dungeonkit.core.hud.HudPosition
import dev.dungeonkit.core.mobs.MobKind
import dev.dungeonkit.core.target.HealthText
import dev.dungeonkit.core.target.Target
import dev.dungeonkit.core.target.TargetKind
import dev.dungeonkit.core.target.TargetTracker
import dev.dungeonkit.feature.starred.StarredMobsFeature
import dev.dungeonkit.ui.DotShape
import dev.dungeonkit.ui.Panel
import dev.dungeonkit.ui.Sigil
import dev.dungeonkit.ui.TargetCard
import dev.dungeonkit.ui.Theme
import dev.dungeonkit.ui.UiPrefs
import dev.dungeonkit.ui.hud.HudElement
import dev.dungeonkit.ui.hud.HudScene
import java.util.function.LongSupplier
import java.util.function.ToIntFunction

/**
 * "Target card": a small card beside the crosshair about the marked mob or teammate the player looks at
 * (within [REACH] blocks, in line of sight) or just hit, else the boss whose bar is up: drawn as its own card
 * ([TargetCard]: a teammate's face, name, a bar with the health left in it); the panel's rows say the same in words. For a
 * teammate, class and level (the tab list has no health). It stays [TargetTracker.LINGER_MS] after the player looks away,
 * then fades. Only in a dungeon; leaving one drops it. The `mc` layer finds the target (`TargetScanner`); logic is in
 * [TargetTracker]. Display only.
 *
 * Colours: a mob's kind colour, the same as its highlight and its row on the Mobs panel (so the dot's shape matches the
 * box too); a teammate's class colour.
 *
 * @param now frame clock in milliseconds
 * @param prefs Reduce motion makes the card go at the end of its linger instead of fading
 */
class TargetCardFeature(
	config: Config,
	private val now: LongSupplier,
	textWidth: ToIntFunction<String>,
	private val prefs: UiPrefs,
) : HudElement {
	companion object {
		const val TEAMMATES_KEY = "teammates"
		const val BOSSES_KEY = "bosses"

		@JvmField
		val SPEC: FeatureSpec = FeatureSpec("target_card", "Target card",
			"Shows the health of the marked mob or teammate you look at or hit, or of the boss, beside the crosshair.", Category.RUN_INFO,
			true, listOf(
				OptionSpec.bool(TEAMMATES_KEY, "Teammates", "Shows the card for teammates you look at too.", true),
				OptionSpec.bool(BOSSES_KEY, "Bosses", "Shows the card for the boss whose bar is up while you look at nothing else.", true),
			))

		/**
		 * Below right of the crosshair: centred on the screen, shifted so a card up to 140 px wide and 48 px tall starts
		 * [dev.dungeonkit.core.hud.HudStack.CROSSHAIR_CLEARANCE] or more right of and below the centre.
		 */
		@JvmField
		val DEFAULT_POSITION: HudPosition = HudPosition.of(HudAnchor.CENTRE, 82, 36)

		private val SCENES = setOf(HudScene.CLEARING, HudScene.BOSS)

		/** How far away a mob can be looked at (blocks). */
		const val REACH = 20.0

		const val NO_HEALTH_TAG = "Not in its tag"
		const val TEAMMATE = "Teammate"

		/** Preview: a starred mob that has lost more than half its health. */
		@JvmField
		val PREVIEW = Target(0, TargetKind.STARRED, "Skeleton Master", 512_000, 1_200_000)

		/**
		 * The name as the header (no status), then one row: the kind's mark and word (a teammate: class and level) with the
		 * health as the tag writes it, or why there is none; then the bar of what is left when the maximum is known.
		 */
		@JvmStatic
		fun fill(p: Panel, t: Target) {
			p.clearRows()
			p.sigil(sigil(t.kind()))
			p.header(t.name(), null, Theme.TEXT_SECONDARY)
			val colour = colour(t)
			// A teammate's row has no value (the tab list has no health); null would draw the unknown dash. Their card is about
			// who they are, and has no health to miss ("dead" is in their label, not a 0).
			val teammate = t.kind() == TargetKind.TEAMMATE
			val row = p.row(label(t), if (teammate) "" else null).dot(colour).dotShape(shape(t.kind()))
			when {
				teammate -> {}
				t.healthKnown() -> row.value(HealthText.of(t)).valueColour(if (t.dead()) Theme.TEXT_MUTED else Theme.TEXT_PRIMARY)
				else -> row.value(NO_HEALTH_TAG).valueColour(Theme.TEXT_MUTED)
			}
			val f = t.fraction()
			if (f >= 0) p.bar(f, colour)
			p.card()?.let { card(it, t) }
		}

		/**
		 * The card's own form: the face of a teammate (no picture for a mob or boss), the name, and the bar with the health left
		 * in it (the maximum is the bar's length); without a share, one line: class and level, the health alone, or why there is
		 * none.
		 */
		@JvmStatic
		fun card(c: TargetCard, t: Target) {
			val colour = colour(t)
			c.name(t.name(), Theme.TEXT_PRIMARY)
			if (t.kind() == TargetKind.TEAMMATE) c.face(t.id(), sigil(t.kind())) else c.noFace()
			val f = t.fraction()
			when {
				f >= 0 -> c.bar(f, colour, HealthText.of(t.health()), if (t.dead()) Theme.TEXT_MUTED else Theme.TEXT_PRIMARY)
				t.kind() == TargetKind.TEAMMATE -> c.line(label(t), colour)
				t.healthKnown() -> c.line(HealthText.of(t), if (t.dead()) Theme.TEXT_MUTED else Theme.TEXT_PRIMARY)
				else -> c.line(NO_HEALTH_TAG, Theme.TEXT_MUTED)
			}
		}

		@JvmStatic
		fun label(t: Target): String = when (t.kind()) {
			TargetKind.STARRED -> "Starred"
			TargetKind.FEL -> "Fel"
			TargetKind.MINIBOSS -> "Miniboss"
			TargetKind.BOSS -> "Boss"
			TargetKind.TEAMMATE -> t.detail() ?: TEAMMATE
		}

		@JvmStatic
		fun colour(t: Target): Int = when (t.kind()) {
			TargetKind.STARRED -> StarredMobsFeature.colour(MobKind.STARRED)
			TargetKind.FEL -> StarredMobsFeature.colour(MobKind.FEL)
			TargetKind.MINIBOSS -> StarredMobsFeature.colour(MobKind.MINIBOSS)
			TargetKind.BOSS -> Theme.DANGER
			TargetKind.TEAMMATE -> Theme.classColour(t.dungeonClass())
		}

		@JvmStatic
		fun shape(kind: TargetKind): DotShape = when (kind) {
			TargetKind.STARRED -> DotShape.RING
			TargetKind.FEL -> DotShape.BAND
			TargetKind.MINIBOSS, TargetKind.BOSS, TargetKind.TEAMMATE -> DotShape.SOLID
		}

		@JvmStatic
		fun sigil(kind: TargetKind): Sigil = when (kind) {
			TargetKind.STARRED, TargetKind.FEL, TargetKind.MINIBOSS -> Sigil.EYE
			TargetKind.BOSS -> Sigil.BOSS
			TargetKind.TEAMMATE -> Sigil.PARTY
		}
	}

	private val settings: FeatureSettings = config.register(SPEC)
	private val tracker = TargetTracker(Theme.MOTION_EXIT_MS.toLong())
	private val livePanel = Panel(textWidth).sigil(Sigil.EYE).card(TargetCard(textWidth))
	private val previewPanel = Panel(textWidth).sigil(Sigil.EYE).card(TargetCard(textWidth)).also { fill(it, PREVIEW) }
	private var inDungeon = false
	private var filled: Target? = null
	private var opacity = 1f

	override fun id(): String = SPEC.id()

	override fun name(): String = SPEC.name()

	override fun defaultPosition(): HudPosition = DEFAULT_POSITION

	override fun enabled(): Boolean = settings.enabled()

	override fun scenes(): Set<HudScene> = SCENES

	/** Every state the tracker publishes: outside a dungeon there is no target. */
	fun onState(s: DungeonState?) {
		inDungeon = s?.inDungeon() == true
		if (!inDungeon) tracker.forget()
	}

	/** Whether the scanner should look for a target this tick. */
	fun active(): Boolean = settings.enabled() && inDungeon

	/** Whether teammates get a card (the option). */
	fun teammates(): Boolean = settings.options().bool(TEAMMATES_KEY)

	/** Whether the boss whose bar is up gets a card (the option); the scanner doesn't read the bars without it. */
	fun bosses(): Boolean = settings.options().bool(BOSSES_KEY)

	/**
	 * What the player looks at or hit this tick (`null` for nothing), and the boss whose bar is up (`null` for none or one
	 * whose health is unknown, [dev.dungeonkit.core.target.BossHealth]). The boss is shown while nothing else is: a mob looked
	 * at wins, and one looked away from lingers and fades first. Bosses come from their bar rather than the crosshair because
	 * their bodies are huge, far and in the air, and the bar names the one that matters.
	 */
	@JvmOverloads
	fun see(target: Target?, boss: Target? = null) {
		if (!active()) {
			tracker.forget()
			return
		}
		val ms = now.asLong
		var t = target?.takeUnless { it.kind() == TargetKind.TEAMMATE && !teammates() }
		if (t == null && boss != null && bosses()) {
			val shown = tracker.shown(ms)
			if (shown == null || shown.kind() == TargetKind.BOSS) t = boss
		}
		tracker.see(t, ms)
	}

	/** The target the card is about now, or `null`. */
	fun shown(): Target? = tracker.shown(now.asLong)

	override fun preview(): Panel = previewPanel.layout()

	override fun live(): Panel? {
		val t = now.asLong
		tracker.exitMs(if (prefs.reduceMotion()) 0L else Theme.MOTION_EXIT_MS.toLong())
		val target = if (settings.enabled()) tracker.shown(t) else null
		if (target == null) {
			if (filled != null) {
				filled = null
				livePanel.resetWidth()
			}
			opacity = 1f
			return null
		}
		if (target !== filled) {
			if (filled?.id() != target.id()) livePanel.resetWidth()
			filled = target
			fill(livePanel, target)
		}
		opacity = tracker.alpha(t)
		return livePanel.layout()
	}

	/** Up for moments, beside the crosshair: it floats over the panels, which step back under it. */
	override fun floats(): Boolean = true

	override fun opacity(): Float = opacity
}
