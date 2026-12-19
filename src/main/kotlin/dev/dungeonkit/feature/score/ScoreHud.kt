package dev.dungeonkit.feature.score

import dev.dungeonkit.core.alerts.AlertSounds
import dev.dungeonkit.core.alerts.Severity
import dev.dungeonkit.core.alerts.SoundOut
import dev.dungeonkit.core.alerts.Subtitle
import dev.dungeonkit.core.config.Category
import dev.dungeonkit.core.config.Config
import dev.dungeonkit.core.config.FeatureSettings
import dev.dungeonkit.core.config.FeatureSpec
import dev.dungeonkit.core.config.OptionSpec
import dev.dungeonkit.core.dungeon.DungeonState
import dev.dungeonkit.core.dungeon.RunBoundary
import dev.dungeonkit.core.dungeon.RunPhase
import dev.dungeonkit.core.hud.HudPosition
import dev.dungeonkit.core.hud.HudStack
import dev.dungeonkit.core.model.Floor
import dev.dungeonkit.core.sample.SampleRun
import dev.dungeonkit.core.score.PointLoss
import dev.dungeonkit.core.score.PointsLost
import dev.dungeonkit.core.score.RunGoal
import dev.dungeonkit.core.score.ScoreEstimate
import dev.dungeonkit.core.score.ScoreMilestones
import dev.dungeonkit.core.score.ScoreSummary
import dev.dungeonkit.core.score.ScoreTables
import dev.dungeonkit.core.score.SpeedWarning
import dev.dungeonkit.core.splits.RunClock
import dev.dungeonkit.core.splits.SPlusMoment
import dev.dungeonkit.core.splits.SplitBests
import dev.dungeonkit.core.splits.SplitTimes
import dev.dungeonkit.core.text.TimeFormat
import dev.dungeonkit.ui.Alerts
import dev.dungeonkit.ui.Panel
import dev.dungeonkit.ui.Sigil
import dev.dungeonkit.ui.Theme
import dev.dungeonkit.ui.UiPrefs
import dev.dungeonkit.ui.config.AlertPreview
import dev.dungeonkit.ui.config.AlertSample
import dev.dungeonkit.ui.hud.HudElement
import dev.dungeonkit.ui.hud.HudScene
import dev.dungeonkit.ui.hud.PreviewPanels
import java.util.OptionalInt
import java.util.function.LongSupplier
import java.util.function.Supplier
import java.util.function.ToIntFunction

/**
 * "Score estimate": the score Hypixel would give the run if it went to the boss now, with its Skill / Explore / Speed / Bonus parts,
 * secrets found against what the run needs for its [RunGoal], and how many points are still missing for S or S+. The big number
 * is the total, the header has its rank, both in the rank's colour (docs/DESIGN.md "Colour"); once Hypixel prints the real "Team Score" at
 * the end, it shows that instead.
 *
 * Optionally announces the first time a run's estimate reaches S and S+ with a centred alert (once per threshold per
 * run, see [ScoreMilestones]), and that the clear is about to take too long for full speed points ([SpeedWarning]).
 * Fed every published state through [onState], so alerts work with the panel hidden or moved off. Rows are rebuilt only
 * when the tracker publishes a new state or the colourblind pref flips.
 *
 * For [LOST_MS] after a run reaches its score screen, the parts give way to what kept the run from full marks ([PointsLost]),
 * largest first, at most [LOST_ROWS] rows: "Deaths -4", "Ice Fill -10"; "Full score" when nothing was lost. The header and the big
 * number stay the score. When Hypixel's own score isn't the estimate, the rows are only what the estimate thinks was lost, so they
 * say so as Projected finish does: a "≈" (the font's "~" sits high and runs into the minus) and `text.secondary`. Within the rows the usual form keeps room for, so nothing moves.
 * Beside the number then, where "S+ gone" stood or nothing once S+ was reached, is when the run's rank came ("When S and S+
 * came", [SPlusMoment]): "S+ 4:33", "S 3:50", in `text.secondary`. No delta against the floor's earliest: at GUI scale 4 it
 * would make the panel wider than it was all run (Run splits' "S+ reached" row has it).
 *
 * @param bests the live best times, for the speed warning; only read
 * @param alerts where the titles go; `null` for none
 * @param sound where their sound goes; `null` for silent
 */
class ScoreHud(
	config: Config, private val state: Supplier<DungeonState?>, private val bests: SplitBests, private val alerts: Alerts?,
	private val sound: SoundOut?, private val now: LongSupplier, textWidth: ToIntFunction<String>, private val prefs: UiPrefs,
) : HudElement {
	companion object {
		const val ALERTS_KEY = "alerts"
		const val SPEED_KEY = "speedWarning"
		const val LOST_KEY = "pointsLost"
		/** How long the points lost stay after the run reaches its score screen. */
		const val LOST_MS = 15_000L
		const val LOST_ROWS = 4
		const val FULL_SCORE = "Full score"
		/** Says that a row is the estimate's, as on Run splits' projected finish. */
		const val ABOUT = "≈"

		@JvmField
		val SPEC: FeatureSpec = FeatureSpec.of("score_estimate", "Score estimate",
			"Estimates your score from secrets, crypts, deaths, puzzles and time, and what S or S+ still takes.",
			Category.RUN_INFO, true,
			OptionSpec.bool(ALERTS_KEY, "S and S+ alerts",
				"Alerts the first time the estimate reaches S (270) and S+ (300) in a run.", true),
			OptionSpec.bool(SPEED_KEY, "Speed warning",
				"Alerts a minute before the clear takes too long for full speed points, if S+ is in reach.", true),
			OptionSpec.bool(LOST_KEY, "Points lost",
				"Lists for 15 seconds after a run what kept the score from full marks.", true),
			AlertSounds.soundOption("these alerts"), AlertSounds.volumeOption())

		/** In the default top-left column ([HudStack]), below Run splits (wraps to a second column above the chat). */
		@JvmField
		val DEFAULT_POSITION: HudPosition = HudStack.COLUMN

		const val TITLE = "Score"
		/** The limit's title; with a best boss fight it is [BOSS_TITLE] and the time. */
		const val SPEED_TITLE = "Speed drops soon"
		const val BOSS_TITLE = "Enter boss by "
		const val ROW_SKILL = 0
		const val ROW_EXPLORE = 1
		const val ROW_SPEED = 2
		const val ROW_BONUS = 3
		const val ROW_SECRETS = 4
		const val ROWS = 5

		/** Good news and nothing to do about it, so it has the soft sound. */
		private fun rankAlert(threshold: Int): AlertSample {
			val rank = ScoreTables.tier(threshold)
			return AlertSample(Sigil.SEAL, alertTitle(rank), Subtitle.explaining(alertSubtitle(threshold)),
				Theme.tierColour(rank), Severity.INFO)
		}

		/** Names the moment, not the time left: that stays true when the run time jumped or the alert had to wait. */
		private fun speedAlert(m: SpeedWarning.Moment): AlertSample {
			val time = TimeFormat.seconds(m.seconds().toLong())
			return AlertSample(Sigil.SPEED, if (m.enterBoss()) BOSS_TITLE + time else SPEED_TITLE,
				if (m.enterBoss()) Subtitle.explaining("Your best fight then keeps full speed")
				else Subtitle.detail("Full points until $time"),
				Theme.WARNING, Severity.WARNING)
		}

		@JvmStatic
		fun alertTitle(rank: String): String = "$rank reached"

		@JvmStatic
		fun alertSubtitle(threshold: Int): String = "Estimate is $threshold or more"

		/** Header and rows for a state; unknown parts show a muted "—". Not for the lobby, where the panel isn't up. */
		@JvmStatic
		@JvmOverloads
		fun fill(p: Panel, s: DungeonState, colourblind: Boolean, lost: Boolean = false, sAt: Long = SplitTimes.UNKNOWN,
			sPlusAt: Long = SplitTimes.UNKNOWN) {
			val e = ScoreEstimate.of(s)
			val summary = ScoreSummary.of(s, e)
			val floor = s.floor().orElse(null)
			p.clearRows()
			p.keepRows(ROWS, true)
			if (!lost) total(p, summary)
			if (lost) {
				val moment = momentText(summary, if (summary.sPlusReached()) sPlusAt else sAt)
				// The moment names the rank ("S+ 4:33"): the header leaves it out, or Competitive's one line says it twice.
				total(p, summary, moment ?: missing(summary), moment == null)
				lost(p, s, e, summary)
				return
			}
			part(p.row("Skill", null), e.skill(), floor, ScoreTables.MAX_SKILL)
			part(p.row("Explore", null), e.explore(), floor, ScoreTables.MAX_EXPLORE)
			part(p.row("Speed", null), e.speed(), floor, ScoreTables.MAX_SPEED)
			// A called Mimic raises the bar with the points, so Bonus stays a warning while crypts are short.
			part(p.row("Bonus", null), e.bonus(), floor,
				ScoreTables.CRYPT_CAP + if (s.mimicKilled()) ScoreTables.MIMIC_BONUS else 0)
			secrets(p.row("Secrets", null), s.secretsFound(), RunGoal.of(s).secrets(), colourblind)
		}

		/** The rows of [PointsLost]; marked as the estimate's when Hypixel's own score is another. */
		private fun lost(p: Panel, s: DungeonState, e: ScoreEstimate, summary: ScoreSummary) {
			val estimate = summary.actual() && summary.total() != e.total()
			val prefix = if (estimate) ABOUT else ""
			val colour = if (estimate) Theme.TEXT_SECONDARY else Theme.WARNING
			val losses = PointsLost.of(s)
			if (losses.isEmpty()) {
				p.row(FULL_SCORE, prefix).valueColour(Theme.TEXT_SECONDARY)
				return
			}
			for (loss in losses.take(LOST_ROWS)) p.row(label(loss), "$prefix-${loss.points}").valueColour(colour)
		}

		@JvmStatic
		fun label(loss: PointLoss): String = when (loss.kind) {
			PointLoss.Kind.PUZZLE -> loss.name ?: "Puzzle"
			PointLoss.Kind.SECRETS -> "Secrets"
			PointLoss.Kind.DEATHS -> "Deaths"
			PointLoss.Kind.TIME -> "Time"
			PointLoss.Kind.ROOMS -> "Rooms"
			PointLoss.Kind.CRYPTS -> "Crypts"
			PointLoss.Kind.MIMIC -> "Mimic"
		}

		/**
		 * The total as the big number with what is missing beside it, and its rank in the header, both in the rank's colour
		 * (Hypixel's own score once it's printed, so that what is missing counts from that too); a muted "—" and no rank
		 * while unknown. The whole panel is gold from S+ on. Its small form says both, "Score 278 S". Without
		 * [rankInHeader] the header has the title alone: [side] names the rank then (the moment after a run, "S+ 4:33").
		 */
		@JvmStatic
		@JvmOverloads
		fun total(p: Panel, summary: ScoreSummary, side: String? = missing(summary), rankInHeader: Boolean = true) {
			p.gold(summary.sPlusReached())
			if (summary.total().isEmpty) {
				p.header(TITLE, null, 0)
				p.hero(null, null)
				return
			}
			val rank = summary.rank().orElseThrow()
			p.header(TITLE, if (rankInHeader) rank else null, Theme.tierColour(rank))
			p.hero(null, side).count(summary.total().asInt, "", "").valueColour(Theme.tierColour(rank))
			// Small, the number and its rank on one line: "Score 278 S".
			p.small("${summary.total().asInt} $rank", Theme.tierColour(rank))
		}

		/**
		 * A part's value: plain when full, `warning` while short of its maximum. Where the maximum isn't the usual one
		 * (the Entrance) it is named then, "42/70": the number alone doesn't say that something is missing.
		 */
		@JvmStatic
		fun part(row: Panel.Row, value: OptionalInt, floor: Floor?, usualMax: Int) {
			if (value.isEmpty) return
			val v = value.asInt
			val max = ScoreTables.scaled(floor, usualMax)
			row.count(v, "", if (v < max && max != usualMax) "/$max" else "")
			if (v < max) row.valueColour(Theme.WARNING)
		}

		/** "31/41": found against needed ([Panel.Row.countTo]), "0/—" while what is needed isn't known. */
		@JvmStatic
		fun secrets(row: Panel.Row, found: OptionalInt, needed: OptionalInt, colourblind: Boolean) {
			if (found.isEmpty) return
			if (needed.isEmpty) row.value("${found.asInt}/${Theme.UNKNOWN}")
			else row.countTo(found.asInt, needed.asInt, colourblind)
		}

		/** After a run, beside the number: "S+ 4:33" for an S+ run whose moment is known, "S 3:50" for an S one; `null` for any other. */
		@JvmStatic
		fun momentText(summary: ScoreSummary, at: Long): String? {
			if (at == SplitTimes.UNKNOWN || summary.total().isEmpty || summary.total().asInt < ScoreTables.S) return null
			return ScoreTables.tier(if (summary.sPlusReached()) ScoreTables.S_PLUS else ScoreTables.S) + " " +
				TimeFormat.seconds(at / 1000)
		}

		/**
		 * "40 to S", then "12 to S+", or "S+ gone" when nothing can give it any more; nothing once S+ is reached, while the
		 * score is unknown and on the Entrance.
		 */
		@JvmStatic
		fun missing(summary: ScoreSummary): String? {
			val gone = summary.outOfReach()
			if (gone.isPresent) return ScoreTables.tier(gone.asInt) + " gone"
			if (summary.missing().isEmpty) return null
			return summary.missing().asInt.toString() +
				if (summary.nextThreshold().asInt == ScoreTables.S) " to S" else " to S+"
		}
	}

	/** Silent and without best times. */
	constructor(config: Config, state: Supplier<DungeonState?>, alerts: Alerts?, now: LongSupplier,
		textWidth: ToIntFunction<String>, prefs: UiPrefs) : this(config, state, SplitBests(), alerts, null, now, textWidth, prefs)

	private val settings: FeatureSettings = config.register(SPEC)
	private val livePanel: Panel = Panel(textWidth).sigil(Sigil.SEAL).motion(prefs)
	private val previews = PreviewPanels({ Panel(textWidth).sigil(Sigil.SEAL) }, { if (prefs.colourblind()) 1 else 0 },
		{ p, at -> fill(p, SampleRun.state(at), prefs.colourblind()) })
	private val milestones = ScoreMilestones()
	private val speedWarning = SpeedWarning()
	/** The run time, for when S and S+ came; counts the runs for [moments]. */
	private val clock = RunClock(now)
	private val moments = SPlusMoment()
	private var runNumber = 0

	private var followed: DungeonState? = null
	private var shown: DungeonState? = null
	private var shownColourblind = false
	private var shownLost = false
	/** The followed run has reached its score screen; the points lost are up until [lostUntil]. */
	private var endSeen = false
	private var lostUntil = 0L

	/** Every state the tracker publishes: run boundaries and the alerts. */
	fun onState(s: DungeonState?) {
		clock.update(s)
		if (s == null || !s.inDungeon()) {
			followed = null
			newRun()
			return
		}
		followed?.let { if (RunBoundary.newRun(it, s)) newRun() }
		followed = s
		moments.update(s, runNumber, runTime(s))
		if (s.phase() == RunPhase.END && !endSeen) {
			endSeen = true
			lostUntil = now.asLong + LOST_MS
		}
		// Both follow the run even while switched off, so switching one on doesn't replay an old moment.
		val reached = milestones.update(if (s.runActive()) ScoreEstimate.of(s).total() else OptionalInt.empty())
		val speed = speedWarning.update(s, bests)
		if (reached != ScoreMilestones.NONE && settings.options().bool(ALERTS_KEY)) show(rankAlert(reached))
		if (speed.isPresent && settings.options().bool(SPEED_KEY)) show(speedAlert(speed.get()))
	}

	/** As Run splits counts it: the clock from Mort's line, else the sidebar's whole seconds. */
	private fun runTime(s: DungeonState): Long {
		val exact = clock.millis()
		if (exact != SplitTimes.UNKNOWN) return exact
		return if (s.elapsedSeconds().isPresent) s.elapsedSeconds().asInt * 1000L else SplitTimes.UNKNOWN
	}

	private fun newRun() {
		runNumber++
		milestones.reset()
		speedWarning.reset()
		endSeen = false
		lostUntil = 0L
	}

	private fun show(a: AlertSample) {
		if (alerts == null || !settings.enabled()) return
		alerts.show(a.sigil(), a.title(), a.subtitle(), a.colour(), a.severity(), now.asLong)
		AlertSounds.play(settings, sound, a.severity())
	}

	/** Preview for the config screen ([AlertPreview]): the S+ alert, or the speed warning as it would come on F7 now. */
	fun alertSample(option: String?): AlertSample? {
		if (AlertPreview.shows(settings.options(), ALERTS_KEY, option)) return rankAlert(ScoreTables.S_PLUS)
		if (!AlertPreview.shows(settings.options(), SPEED_KEY, option)) return null
		return speedAlert(SpeedWarning.moment(SampleRun.FLOOR, bests))
	}

	override fun id(): String = SPEC.id()

	override fun name(): String = SPEC.name()

	override fun defaultPosition(): HudPosition = DEFAULT_POSITION

	override fun enabled(): Boolean = settings.enabled()

	override fun preview(): Panel = previews.at(RunPhase.BOSS)

	override fun preview(scene: HudScene): Panel = previews.at(scene.moment())

	override fun live(): Panel? {
		val s = state.get()
		// The lobby too: before anybody has moved the panel would be its header alone, a box that says nothing.
		if (s == null || !s.inDungeon() || s.phase() == RunPhase.LOBBY) {
			if (shown != null) {
				shown = null
				livePanel.resetWidth()
			}
			return null
		}
		livePanel.now(now.asLong)
		val cb = prefs.colourblind()
		val lost = s.phase() == RunPhase.END && now.asLong < lostUntil && settings.options().bool(LOST_KEY)
		if (s !== shown || cb != shownColourblind || lost != shownLost) {
			shown?.let { if (RunBoundary.newRun(it, s)) livePanel.resetWidth() }
			shown = s
			shownColourblind = cb
			shownLost = lost
			fill(livePanel, s, cb, lost, moments.s, moments.at)
		}
		return livePanel.layout()
	}
}
