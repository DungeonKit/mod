package dev.dungeonkit.feature.runoverview

import dev.dungeonkit.core.config.Category
import dev.dungeonkit.core.config.Config
import dev.dungeonkit.core.config.FeatureSettings
import dev.dungeonkit.core.config.FeatureSpec
import dev.dungeonkit.core.config.OptionSpec
import dev.dungeonkit.core.dungeon.DungeonState
import dev.dungeonkit.core.dungeon.RunBoundary
import dev.dungeonkit.core.dungeon.RunPhase
import dev.dungeonkit.core.dungeon.StateReport
import dev.dungeonkit.core.hud.HudPosition
import dev.dungeonkit.core.hud.HudStack
import dev.dungeonkit.core.model.Floor
import dev.dungeonkit.core.sample.SampleRun
import dev.dungeonkit.core.score.RunGoal
import dev.dungeonkit.core.score.ScoreTables
import dev.dungeonkit.core.text.TimeFormat
import dev.dungeonkit.ui.Panel
import dev.dungeonkit.ui.Sigil
import dev.dungeonkit.ui.Theme
import dev.dungeonkit.ui.UiPrefs
import dev.dungeonkit.ui.hud.HudElement
import dev.dungeonkit.ui.hud.HudScene
import dev.dungeonkit.ui.hud.PreviewPanels
import java.util.OptionalInt
import java.util.function.IntSupplier
import java.util.function.LongSupplier
import java.util.function.Supplier
import java.util.function.ToIntFunction

/**
 * "Run overview": the run time as the big number with the phase beside it, the floor in the header, and cleared, secrets,
 * crypts and deaths below. Shown inside a dungeon only. Rows are rebuilt only when the tracker publishes a new state or the colourblind
 * preference flips, so a frame with nothing new allocates nothing. Text is measured by an injected function.
 *
 * Colour means something (docs/DESIGN.md "Principles"): deaths above 0 are `danger`, crypts under [ScoreTables.CRYPT_CAP] are
 * `warning` and at or above it `success`, and so are secrets once there are as many as the run needs, and 100% cleared. In
 * colourblind mode the good/bad values also get a ▲/▼ glyph.
 *
 * While clearing, a "Rooms left" row (an option) counts the rooms on the dungeon map without a checkmark (`core.map.RoomsLeft`);
 * the map shows only rooms someone has seen and the grey ones beside their doors, so it is a floor, said in the option's description.
 * From the blood door opening a last row, "Blood", counts down to when the Watcher's first mobs can be hit, then says "Ready"
 * (feature "Blood mobs ready", `feature.blood.BloodMobsFeature`).
 *
 * @param now frame clock in milliseconds: numbers count to their new value (docs/DESIGN.md "Motion"); `null` = values jump (tests that don't test motion)
 * @param roomsLeft rooms without a checkmark on the dungeon map, empty while not known (no map, not clearing)
 * @param bloodLeft seconds until the blood mobs can be hit, 0 once they can, -1 for no "Blood" row ("Blood mobs ready")
 */
class RunOverview @JvmOverloads constructor(
	config: Config,
	private val state: Supplier<DungeonState?>,
	textWidth: ToIntFunction<String>,
	/** Display preferences, by default read live from `config`'s globals. */
	private val prefs: UiPrefs = UiPrefs.of(config),
	private val now: LongSupplier? = null,
	private val roomsLeft: Supplier<OptionalInt> = Supplier { OptionalInt.empty() },
	private val bloodLeft: IntSupplier = IntSupplier { -1 },
) : HudElement {
	companion object {
		const val ROOMS_KEY = "rooms_left"

		@JvmField
		val SPEC: FeatureSpec = FeatureSpec.of("run_overview", "Run overview",
			"Shows run time, floor, phase, clear percentage, secrets, crypts and deaths while in a dungeon.", Category.RUN_INFO, true,
			OptionSpec.bool(ROOMS_KEY, "Rooms left",
				"Counts the rooms on the dungeon map with no checkmark yet; rooms nobody has seen aren't on it, so there may be more.", true))

		const val ROOMS = "Rooms left"

		/** What the settings and the HUD editor show for the row. */
		const val SAMPLE_ROOMS = 4

		/**
		 * First in the default top-left column ([HudStack]): vanilla draws nothing there (boss bar is top centre,
		 * effects top right, chat bottom left).
		 */
		@JvmField
		val DEFAULT_POSITION: HudPosition = HudStack.COLUMN

		const val TITLE = "Run"

		const val BLOOD = "Blood"
		const val BLOOD_READY = "Ready"

		/** Longest time under an hour: kept from the start, so nothing moves at ten minutes. */
		private const val WIDEST_TIME = "00:00"

		/**
		 * Longest time from an hour up ("1:00:00"), kept from the hour on: the panel widens once in a run over an hour and stays
		 * so. Kept from the start it would cost every run the room (28 px in Cryptlight) for a run that rarely comes.
		 */
		private const val WIDEST_HOURS = "0:00:00"

		private const val HOUR = 3600

		@JvmStatic
		fun fill(p: Panel, s: DungeonState, colourblind: Boolean) = fill(p, s, colourblind, false, OptionalInt.empty())

		/**
		 * Header and rows for a state. Unknown values become `null` so the panel shows a muted "—".
		 * @param showsRooms the "Rooms left" option: its width is kept from the start, so the panel doesn't widen when the row comes
		 * @param rooms rooms left on the map; the row is there only while clearing with a known count
		 * @param blood seconds until the blood mobs can be hit, 0 once they can, -1 for no row; last, so no other row moves when it comes
		 */
		@JvmStatic
		@JvmOverloads
		fun fill(p: Panel, s: DungeonState, colourblind: Boolean, showsRooms: Boolean, rooms: OptionalInt, blood: Int = -1) {
			val floor = s.floor().map(Floor::code).orElse(Theme.UNKNOWN)
			p.header(TITLE, floor, if (s.floor().isPresent) Theme.TEXT_SECONDARY else Theme.TEXT_MUTED)
			p.clearRows()
			p.hero(known(StateReport.time(s.elapsedSeconds())), phase(s.phase()))
			// The widest forms a run goes through, so that nothing moves at ten minutes or when the secrets' target becomes known or is met.
			val widest = if (s.elapsedSeconds().orElse(0) >= HOUR) WIDEST_HOURS else WIDEST_TIME
			p.reserveHero(TITLE, widest, floor, phase(RunPhase.CLEARING))
			cleared(p.row("Cleared", null), s.clearedPercent(), colourblind)
			p.reserve("Secrets", null, "0 (0.0%)").reserve("Secrets", null, Theme.verdictPrefix(true, colourblind) + "00/00")
			secrets(p.row("Secrets", null), s, colourblind)
			crypts(p.row("Crypts", null), s.crypts(), colourblind)
			deaths(p.row("Deaths", null), s.deaths(), colourblind)
			if (showsRooms) {
				p.reserve(ROOMS, null, Theme.verdictPrefix(true, colourblind) + "00")
				if (s.phase() == RunPhase.CLEARING && rooms.isPresent) roomsLeft(p.row(ROOMS, null), rooms.asInt, colourblind)
			}
			p.reserve(BLOOD, null, Theme.verdictPrefix(true, colourblind) + BLOOD_READY)
			if (blood >= 0) blood(p.row(BLOOD, null), blood, colourblind)
		}

		/** "0:24" plain while the Watcher's first mobs can't be hit yet, then "Ready" in `success` (▲ in colourblind mode). */
		@JvmStatic
		fun blood(row: Panel.Row, seconds: Int, colourblind: Boolean) {
			if (seconds > 0) row.value(TimeFormat.seconds(seconds.toLong()))
			else row.value(Theme.verdictPrefix(true, colourblind) + BLOOD_READY).valueColour(Theme.verdict(true, colourblind))
		}

		/** Rooms left: plain, `success` (▲ in colourblind mode) at 0. */
		@JvmStatic
		fun roomsLeft(row: Panel.Row, n: Int, colourblind: Boolean) {
			if (n == 0) row.count(n, Theme.verdictPrefix(true, colourblind), "").valueColour(Theme.verdict(true, colourblind))
			else row.count(n, "", "")
		}

		/**
		 * Cleared: `success` (▲ in colourblind mode) at 100%, plain below it. No warning in the boss: whether the sidebar's
		 * percentage has the boss room in it by then is open, and the Score panel's parts say what rooms cost.
		 */
		@JvmStatic
		fun cleared(row: Panel.Row, percent: OptionalInt, colourblind: Boolean) {
			if (percent.isEmpty) return
			val n = percent.asInt
			if (n >= 100) row.count(n, Theme.verdictPrefix(true, colourblind), "%").valueColour(Theme.verdict(true, colourblind))
			else row.count(n, "", "%")
		}

		/**
		 * "31/41": found against what the run needs ([RunGoal]), as on the Score panel. Until that is known (none found yet, or no
		 * floor) what the tab list says: "0 (0.0%)", "— (34%)" when only the percentage is known.
		 */
		@JvmStatic
		fun secrets(row: Panel.Row, s: DungeonState, colourblind: Boolean) {
			val needed = RunGoal.of(s).secrets()
			if (needed.isPresent) row.countTo(s.secretsFound().asInt, needed.asInt, colourblind)
			else row.value(known(StateReport.secrets(s.secretsFound(), s.secretsPercent())))
		}

		/** Crypts: `warning` under the target, `success` (▲ in colourblind mode) from it up. */
		@JvmStatic
		fun crypts(row: Panel.Row, crypts: OptionalInt, colourblind: Boolean) {
			if (crypts.isEmpty) return
			val n = crypts.asInt
			if (n >= ScoreTables.CRYPT_CAP) {
				row.count(n, Theme.verdictPrefix(true, colourblind), "").valueColour(Theme.verdict(true, colourblind))
			} else {
				row.count(n, "", "").valueColour(Theme.WARNING)
			}
		}

		/** Deaths: plain at 0, `danger` (▼ in colourblind mode) above it. */
		@JvmStatic
		fun deaths(row: Panel.Row, deaths: OptionalInt, colourblind: Boolean) {
			if (deaths.isEmpty) return
			val n = deaths.asInt
			if (n > 0) row.count(n, Theme.verdictPrefix(false, colourblind), "").valueColour(Theme.verdict(false, colourblind))
			else row.count(n, "", "")
		}

		@JvmStatic
		fun phase(phase: RunPhase): String? = if (phase == RunPhase.NONE) null else StateReport.phase(phase)

		private fun known(value: String): String? = if (StateReport.UNKNOWN == value) null else value
	}

	private val settings: FeatureSettings = config.register(SPEC)
	private val livePanel = Panel(textWidth).sigil(Sigil.RUN_INFO).also { if (now != null) it.motion(prefs) }
	private val previews = PreviewPanels({ Panel(textWidth).sigil(Sigil.RUN_INFO) },
		{ (if (prefs.colourblind()) 1 else 0) + (if (showsRooms()) 2 else 0) },
		{ p, at ->
			fill(p, SampleRun.state(at), prefs.colourblind(), showsRooms(),
				if (at == RunPhase.CLEARING) OptionalInt.of(SAMPLE_ROOMS) else OptionalInt.empty())
		})
	private var shown: DungeonState? = null
	private var shownColourblind = false
	private var shownRooms: OptionalInt = OptionalInt.empty()
	private var shownBlood = -1

	override fun id(): String = SPEC.id()

	override fun name(): String = SPEC.name()

	override fun defaultPosition(): HudPosition = DEFAULT_POSITION

	override fun enabled(): Boolean = settings.enabled()

	override fun preview(): Panel = previews.at(RunPhase.BOSS)

	override fun preview(scene: HudScene): Panel = previews.at(scene.moment())

	override fun live(): Panel? {
		val s = state.get()
		if (s == null || !s.inDungeon()) {
			if (shown != null) {
				shown = null
				livePanel.resetWidth() // next run starts narrow again
			}
			return null
		}
		now?.let { livePanel.now(it.asLong) }
		val cb = prefs.colourblind()
		val showsRooms = showsRooms()
		val rooms = if (showsRooms) roomsLeft.get() else OptionalInt.empty()
		val blood = bloodLeft.asInt
		if (s !== shown || cb != shownColourblind || rooms != shownRooms || blood != shownBlood) {
			shown?.let { if (RunBoundary.newRun(it, s)) livePanel.resetWidth() }
			shown = s
			shownColourblind = cb
			shownRooms = rooms
			shownBlood = blood
			fill(livePanel, s, cb, showsRooms, rooms, blood)
		}
		return livePanel.layout()
	}

	private fun showsRooms(): Boolean = settings.options().bool(ROOMS_KEY)
}
