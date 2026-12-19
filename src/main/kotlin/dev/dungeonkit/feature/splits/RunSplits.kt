package dev.dungeonkit.feature.splits

import dev.dungeonkit.core.config.Category
import dev.dungeonkit.core.config.Config
import dev.dungeonkit.core.config.FeatureSettings
import dev.dungeonkit.core.config.FeatureSpec
import dev.dungeonkit.core.config.OptionSpec
import dev.dungeonkit.core.dungeon.DungeonState
import dev.dungeonkit.core.dungeon.RunPhase
import dev.dungeonkit.core.hud.HudPosition
import dev.dungeonkit.core.hud.HudStack
import dev.dungeonkit.core.model.Floor
import dev.dungeonkit.core.sample.SampleRun
import dev.dungeonkit.core.splits.Projection
import dev.dungeonkit.core.splits.RunClock
import dev.dungeonkit.core.splits.SPlusMoment
import dev.dungeonkit.core.splits.SPlusTime
import dev.dungeonkit.core.splits.Split
import dev.dungeonkit.core.splits.SplitBests
import dev.dungeonkit.core.splits.SplitMillis
import dev.dungeonkit.core.splits.SplitTable
import dev.dungeonkit.core.splits.SplitTimes
import dev.dungeonkit.core.splits.SplitTracker
import dev.dungeonkit.core.text.TimeFormat
import dev.dungeonkit.ui.Panel
import dev.dungeonkit.ui.Sigil
import dev.dungeonkit.ui.Theme
import dev.dungeonkit.ui.Toasts
import dev.dungeonkit.ui.UiPrefs
import dev.dungeonkit.ui.hud.HudElement
import dev.dungeonkit.ui.hud.HudElement.AltPreview
import dev.dungeonkit.ui.hud.HudScene
import dev.dungeonkit.ui.hud.PreviewPanels
import java.util.Optional
import java.util.function.BooleanSupplier
import java.util.function.LongSupplier
import java.util.function.ToIntFunction

/**
 * "Run splits": the run time at Blood opened, Blood cleared, Boss and End, on floor 7 also at each later boss phase,
 * each with a signed delta against the personal best for that floor (docs/DESIGN.md "Type and spacing": ahead success, a
 * little behind warning, further danger; ▲/▼ in colourblind mode). Won runs update the bests, and a new best full
 * run pops a toast. Deltas are in tenths, or in whole seconds when only the sidebar knows the time ([RunClock]);
 * the times themselves show their tenth in the table after the run, where there is room for it.
 *
 * A lost run has its table too, but no End, and never sets a best: it can be over long before a won one.
 *
 * Fed every published state through [onState], so splits are recorded even while the HUD is hidden. The
 * comparison bests are captured when a run starts or its floor becomes known (a same-floor requeue counts as a new
 * run), so a run is shown against the bests from before it, not against itself. Rows are rebuilt only when the splits,
 * the floor or the colourblind pref change.
 *
 * For [TABLE_MS] after a run ends, or until the next one, a table ([SplitTable]) takes the panel's
 * place: the same rows plus each split's segment, with the one that lost the most marked. It is a panel of its own, so
 * the usual one comes back at the width it had. It is as tall as the usual one or hardly taller, and the panels around it stay where they
 * are ([usual]). Where it would lie on the chat, a narrow one ([narrow]) does without the deltas and tenths; the
 * usual panel shows the deltas again when the table goes.
 *
 * Below End both can have the "possible" time, the best segments added up ([SplitBests.possible]). It is read
 * when the rows are built, so a run that was just won is in it. Off by default: at GUI scale 4 a row more pushes the panel
 * onto the chat on floor 7 in colourblind mode. `/dk bests` names it for everybody.
 *
 * A row comes when it can have a value ([SplitTable.shown]): the lobby has the header only, and the boss's phases wait for the boss. Width
 * and spot are those of all rows from the start, so only the panels below move.
 *
 * Until the run is over, End has the time it is heading for ([Projection]), dim and with a "≈". It moves on with the
 * clock while a segment is slower than its best, so the rows are also rebuilt when its second changes.
 *
 * Below End both can have "S+ reached": the run time the score estimate first had S+ ([SPlusMoment]), with its delta against
 * the earliest on that floor in a won run before it (kept with the bests). `—` until then, and for a run joined with it; the
 * time from there to End is what reaching the boss sooner would have saved. Off by default, for the same reason as the
 * possible time: the table may not be taller than the usual panel, and at GUI scale 4 neither has a row to spare.
 *
 * @param save writes the bests after they changed (the mc layer has the file); false if that failed
 * @param toasts where the "New personal best" toast goes; `null` for none
 */
class RunSplits(
	config: Config,
	private val bests: SplitBests,
	private val save: BooleanSupplier,
	private val toasts: Toasts?,
	private val now: LongSupplier,
	textWidth: ToIntFunction<String>,
	private val prefs: UiPrefs,
) : HudElement {
	companion object {
		const val TABLE_KEY = "end_table"
		const val POSSIBLE_KEY = "possible"
		const val PROJECTED_KEY = "projected"
		const val S_PLUS_KEY = "s_plus_row"

		/** Says in both themes that End is an estimate: Competitive's two whites are too alike for that. */
		const val ABOUT = "≈"
		const val POSSIBLE = "Possible"
		const val S_PLUS = "S+ reached"

		/** How long the table stays after the run ends, unless the next run starts first. */
		const val TABLE_MS = 15_000L

		@JvmField
		val SPEC: FeatureSpec = FeatureSpec.of("run_splits", "Run splits",
			"Times blood opened, blood cleared, boss (each phase on floor 7) and end, compared with your best.",
			Category.RUN_INFO, true,
			OptionSpec.bool(TABLE_KEY, "Table after a run",
				"Adds the time between splits for 15 seconds after a run, and marks where you lost the most.", true),
			OptionSpec.bool(PROJECTED_KEY, "Projected finish",
				"Shows at End where the run is heading if the rest goes as well as your best segments.", true),
			OptionSpec.bool(POSSIBLE_KEY, "Possible time",
				"Adds a row with the time of a run made of your best segments, each from a won run.", false),
			OptionSpec.bool(S_PLUS_KEY, "When S+ came",
				"Adds a row with the time the score estimate first reached S+ (300), against your earliest.", false))

		/** In the default top-left column ([HudStack]), below Run overview. */
		@JvmField
		val DEFAULT_POSITION: HudPosition = HudStack.COLUMN

		const val TITLE = "Splits"
		const val PB_TOAST = "New personal best"
		const val NOT_SAVED = "Best times not saved"
		const val NOT_SAVED_BODY = "See the game log"
		const val UNREADABLE = "Best times not read"
		const val UNREADABLE_BODY = "Old file kept as .bak"

		const val SEGMENT = "Segment"

		/** The same column in the narrow table, where "Segment" would be its widest word. */
		const val TOOK = "Took"

		/** Widest time and delta of a normal run; the width is reserved for them so a split coming in moves nothing. */
		const val WIDEST_TIME = "00:00"
		const val WIDEST_DELTA = "+00.0"

		private val NO_TIMES: SplitTimes = SplitTimes.of(LongArray(0))

		/**
		 * The table after a run: time and delta as during the run plus the segment, whose name is in the header line. The
		 * segment that lost the most has the "behind" glyph in either palette, so the mark never rests on its colour.
		 */
		private fun fillTable(p: Panel, floor: Optional<Floor>, splits: SplitTable, colourblind: Boolean) {
			p.resetWidth()
			header(p, floor)
			p.columnName(SEGMENT)
			for (s in splits.rows()) segment(timeRow(p, s, true, colourblind), s, true, colourblind)
		}

		/** [fillTable] without the deltas and in whole seconds. The mark stays: it is what the table is for. */
		private fun fillNarrowTable(p: Panel, floor: Optional<Floor>, splits: SplitTable, colourblind: Boolean) {
			p.resetWidth()
			header(p, floor)
			p.columnName(TOOK)
			for (s in splits.rows()) {
				val time = if (s.time().isPresent) timeText(s.time().asLong, false) else null
				segment(p.row(s.split().label(), time), s, false, colourblind)
			}
		}

		private fun segment(row: Panel.Row, s: SplitTable.Row, tenths: Boolean, colourblind: Boolean) {
			if (s.segment().isEmpty) {
				row.column(Theme.UNKNOWN, Theme.TEXT_MUTED)
				return
			}
			val segment = timeText(s.segment().asLong, tenths)
			// No space after the glyph in the narrow table: with it the table is 2 px too wide for right of the chat at GUI scale 4.
			val mark = if (tenths) Theme.verdictPrefix(false, true) else Theme.GLYPH_BAD
			if (s.mostLost()) row.column(mark + segment, Theme.danger(colourblind))
			else row.column(segment, Theme.TEXT_SECONDARY)
		}

		private fun header(p: Panel, floor: Optional<Floor>) {
			p.header(TITLE, floor.map(Floor::code).orElse(null), Theme.TEXT_SECONDARY).titleImplied()
			p.clearRows()
		}

		/** The small form names the last split's delta, as its row does ("Splits -2.8"); before one, it says the floor. */
		private fun small(p: Panel, delta: Long, colourblind: Boolean) {
			p.small(Theme.verdictPrefix(SplitMillis.ahead(delta), colourblind) + SplitMillis.delta(delta), Theme.delta(delta, colourblind))
		}

		/** Label, time (`tenths`: with its tenth, if it has one) and, where there is a best, the delta. */
		private fun timeRow(p: Panel, s: SplitTable.Row, tenths: Boolean, colourblind: Boolean): Panel.Row {
			val time = if (s.time().isPresent) timeText(s.time().asLong, tenths) else null
			val row = p.row(s.split().label(), time)
			if (s.delta().isPresent) {
				val delta = s.delta().asLong
				row.note(Theme.verdictPrefix(SplitMillis.ahead(delta), colourblind) + SplitMillis.delta(delta),
					Theme.delta(delta, colourblind))
			}
			return row
		}

		/** When the estimate first had S+, with its delta against the earliest before unless the narrow table leaves it out. */
		private fun sPlusRow(p: Panel, s: SPlusTime, tenths: Boolean, withDelta: Boolean, colourblind: Boolean) {
			val row = p.row(S_PLUS, if (s.at == SplitTimes.UNKNOWN) null else timeText(s.at, tenths))
			val delta = s.delta()
			if (withDelta && delta.isPresent) {
				val d = delta.asLong
				row.note(Theme.verdictPrefix(SplitMillis.ahead(d), colourblind) + SplitMillis.delta(d), Theme.delta(d, colourblind))
			}
		}

		/** The run the best segments make together: dim, because it is no time of this run. */
		private fun possibleRow(p: Panel, millis: Long, tenths: Boolean) {
			p.row(POSSIBLE, if (millis == SplitTimes.UNKNOWN) null else timeText(millis, tenths))
				.valueColour(Theme.TEXT_SECONDARY)
		}

		private fun timeText(millis: Long, tenths: Boolean): String =
			if (tenths) SplitMillis.text(millis) else TimeFormat.seconds(millis / 1000)

		@JvmStatic
		fun pbBody(floor: Floor, endMillis: Long): String = floor.code() + " in " + SplitMillis.text(endMillis)
	}

	private val settings: FeatureSettings = config.register(SPEC)
	private val tracker = SplitTracker(RunClock(now))
	private val sPlus = SPlusMoment()
	private val livePanel = Panel(textWidth).sigil(Sigil.SPLITS).motion(prefs)
	private val previews = PreviewPanels({ Panel(textWidth).sigil(Sigil.SPLITS) }, ::look, ::fillPreview)
	private val tablePanel = Panel(textWidth).sigil(Sigil.SPLITS)
	private val narrowPanel = Panel(textWidth).sigil(Sigil.SPLITS)
	private val tablePreview = AltPreview(HudScene.AFTER_RUN, Panel(textWidth).sigil(Sigil.SPLITS),
		Panel(textWidth).sigil(Sigil.SPLITS))

	/** The run that ended with a new best time: its panel and table are gold. */
	private var goldRun = -1

	/** The last save failed: the next won run tries again, even without a new best. */
	private var unsaved = false

	/** Said once, in the first dungeon: before that nobody is looking at splits. */
	private var tellUnreadable = false

	private var compareFloor: Optional<Floor> = Optional.empty()
	private var compare: SplitTimes = NO_TIMES
	private var compareRun = -1
	private var compareSPlus = SplitTimes.UNKNOWN
	private var shownVersion = -1
	private var shownRun = -1
	private var shownLook = 0

	/** Where the followed run is heading, worked out with every state, and the second of it that the panel shows (-1: none). */
	private var projection: Projection = Projection.NONE
	private var shownEnd = -1L
	private var shownSPlus = SplitTimes.UNKNOWN
	private var shownPhase = RunPhase.NONE
	private var tablePreviewLook = -1

	/** The finished run the table is about, kept after the tracker has moved on; `null` for no table. */
	private var table: SplitTable? = null
	private var tableFloor: Optional<Floor> = Optional.empty()
	private var tableSPlus = SPlusTime.NONE
	private var tableRun = 0
	private var tableVersion = 0
	private var tableUntil = 0L

	/** The table as last built into [tablePanel]. */
	private var shownTable: SplitTable? = null
	private var shownTableLook = 0

	/** Every state the tracker publishes. Turned off, the feature follows no run and records nothing. */
	fun onState(s: DungeonState?) {
		if (!settings.enabled()) {
			tracker.update(null)
			sPlus.update(null, tracker.runId(), SplitTimes.UNKNOWN)
			table = null
			return
		}
		tracker.update(s)
		sPlus.update(s, tracker.runId(), tracker.now())
		if (tellUnreadable && tracker.active()) {
			tellUnreadable = false
			warn(UNREADABLE, UNREADABLE_BODY)
		}
		val floor = tracker.floor()
		if (floor != compareFloor || tracker.runId() != compareRun) {
			compareFloor = floor
			compareRun = tracker.runId()
			compare = floor.map(bests::of).orElse(NO_TIMES)
			compareSPlus = floor.map(bests::sPlus).orElse(SplitTimes.UNKNOWN)
			shownVersion = -1
		}
		projection = tracker.projection(bests)
		val justFinished = tracker.consumeFinish()
		updateTable(justFinished)
		if (tracker.consumeWin() && tracker.countsForBests() && floor.isPresent) {
			val f = floor.get()
			val before = bests.saved(f)
			val improved = bests.record(f, tracker.times(), sPlus.at, sPlus.s)
			if (unsaved || bests.saved(f) != before) save()
			if (Split.END in improved) {
				goldRun = tracker.runId()
				toasts?.push(Sigil.SEAL, PB_TOAST, pbBody(f, tracker.time(Split.END)), Theme.GOLD, now.asLong)
			}
		}
	}

	private fun save() {
		unsaved = !save.asBoolean
		if (unsaved) warn(NOT_SAVED, NOT_SAVED_BODY)
	}

	private fun warn(title: String, body: String) {
		toasts?.push(Sigil.ALERTS, title, body, Theme.WARNING, now.asLong)
	}

	/** The file of bests couldn't be read when the game started. */
	fun onBestsUnreadable() {
		tellUnreadable = true
	}

	/** Bests were reset, or put back: saves them, and compares a run that is still going with what is left. */
	fun onBestsReset() {
		save()
		shownVersion = -1 // the possible time changed
		shownTable = null
		projection = tracker.projection(bests)
		if (tracker.finished()) return // its own times may be among the bests by now
		compare = compareFloor.map(bests::of).orElse(NO_TIMES)
		compareSPlus = compareFloor.map(bests::sPlus).orElse(SplitTimes.UNKNOWN)
	}

	/** Starts the table when a run ends, keeps it up to date while that run is followed, drops it when another begins. */
	private fun updateTable(justFinished: Boolean) {
		if (justFinished) {
			tableRun = tracker.runId()
			tableUntil = now.asLong + TABLE_MS
		} else if (table == null || !tracker.active()) {
			return // no table, or between runs: it stays as it is
		} else if (tracker.runId() != tableRun) {
			table = null
			return
		} else if (tracker.version() == tableVersion) {
			return
		}
		tableVersion = tracker.version()
		tableFloor = tracker.floor()
		tableSPlus = SPlusTime(sPlus.at, compareSPlus)
		table = SplitTable.of(tableFloor, tracker.times(), compare)
	}

	private fun tableOn() = settings.options().bool(TABLE_KEY)

	private fun possibleOn() = settings.options().bool(POSSIBLE_KEY)

	private fun projectedOn() = settings.options().bool(PROJECTED_KEY)

	private fun sPlusOn() = settings.options().bool(S_PLUS_KEY)

	/** What the rows depend on beside the run, as one number to compare every frame. */
	private fun look(): Int =
		(if (prefs.colourblind()) 1 else 0) or (if (possibleOn()) 2 else 0) or (if (projectedOn()) 4 else 0) or
			(if (sPlusOn()) 8 else 0)

	private fun possible(floor: Optional<Floor>): Long =
		if (floor.isPresent) bests.possible(floor.get()) else SplitTimes.UNKNOWN

	/** The splits of the run that has just reached its score screen, against the bests it began with; `null` for none. */
	fun finishedTable(): SplitTable? = if (tracker.finished() && tracker.runId() == tableRun) table else null

	override fun id(): String = SPEC.id()

	override fun name(): String = SPEC.name()

	override fun defaultPosition(): HudPosition = DEFAULT_POSITION

	override fun enabled(): Boolean = settings.enabled()

	override fun preview(): Panel = previews.at(RunPhase.BOSS)

	override fun preview(scene: HudScene): Panel = previews.at(scene.moment())

	/** The table, while its option is on. */
	override fun altPreview(): AltPreview? {
		if (!tableOn()) return null
		val look = look()
		if (look != tablePreviewLook) {
			tablePreviewLook = look
			fillTablePreview()
		}
		tablePreview.panel().layout()
		tablePreview.narrow().layout()
		return tablePreview
	}

	override fun live(): Panel? {
		if (tableUp()) return liveTable()
		if (!tracker.active()) return null
		val p = followedRun()
		// In the lobby it is its header alone, a box that says nothing yet: up with the first row.
		return if (p.rowCount() == 0) null else p
	}

	/** The panel as it was during the run, while the table is shown instead. */
	override fun usual(): Panel? {
		if (!tableUp()) return null
		return if (tracker.active()) followedRun() else livePanel.now(now.asLong).layout()
	}

	override fun narrow(): Panel? {
		if (!tableUp()) return null
		buildTables()
		return narrowPanel.gold(tableRun == goldRun).layout()
	}

	private fun tableUp(): Boolean {
		if (table != null && now.asLong >= tableUntil) table = null
		return table != null && tableOn()
	}

	private fun followedRun(): Panel {
		livePanel.now(now.asLong)
		val look = look()
		if (tracker.runId() != shownRun) {
			shownRun = tracker.runId()
			livePanel.resetWidth() // each run starts narrow again
			shownVersion = -1
		}
		val end = if (projectedOn()) projection.at(tracker.now()) else SplitTimes.UNKNOWN
		val endSecond = if (end == SplitTimes.UNKNOWN) -1 else end / 1000
		if (tracker.version() != shownVersion || look != shownLook || endSecond != shownEnd
			|| tracker.phase() != shownPhase || sPlus.at != shownSPlus) {
			shownPhase = tracker.phase()
			shownSPlus = sPlus.at
			shownVersion = tracker.version()
			shownEnd = endSecond
			shownLook = look
			fill(livePanel, tracker.floor(), SplitTable.of(tracker.floor(), tracker.times(), compare), shownPhase, end,
				SPlusTime(sPlus.at, compareSPlus), possible(tracker.floor()))
		}
		return livePanel.gold(shownRun == goldRun).layout()
	}

	private fun liveTable(): Panel {
		buildTables()
		return tablePanel.gold(tableRun == goldRun).layout()
	}

	private fun buildTables() {
		val look = look()
		val t = table ?: return // tableUp() said there is one
		if (t !== shownTable || look != shownTableLook) {
			shownTable = t
			shownTableLook = look
			fillTables(tablePanel, narrowPanel, tableFloor, t, tableSPlus, possible(tableFloor))
		}
	}

	private fun fillTables(full: Panel, narrow: Panel, floor: Optional<Floor>, splits: SplitTable, sPlus: SPlusTime,
		possible: Long) {
		val colourblind = prefs.colourblind()
		fillTable(full, floor, splits, colourblind)
		fillNarrowTable(narrow, floor, splits, colourblind)
		if (sPlusOn()) {
			sPlusRow(full, sPlus, true, true, colourblind)
			sPlusRow(narrow, sPlus, false, false, colourblind)
		}
		if (!possibleOn()) return
		possibleRow(full, possible, true)
		possibleRow(narrow, possible, false)
	}

	private fun fillPreview(p: Panel, at: RunPhase) {
		val floor = Optional.of(SampleRun.FLOOR)
		fill(p, floor, SplitTable.of(floor, SampleRun.times(at), SampleRun.BESTS), at,
			if (projectedOn()) SampleRun.projected(at) else SplitTimes.UNKNOWN, SampleRun.S_PLUS, SampleRun.POSSIBLE)
	}

	private fun fillTablePreview() {
		val floor = Optional.of(SampleRun.FLOOR)
		fillTables(tablePreview.panel(), tablePreview.narrow(), floor,
			SplitTable.of(floor, SampleRun.times(RunPhase.END), SampleRun.BESTS), SampleRun.S_PLUS, SampleRun.POSSIBLE)
	}

	/**
	 * Header (title, floor code) and one row per split of this floor that can have a time by `phase`; unknown times show a muted "—" and no delta, but
	 * keep their room. So do the deltas on a floor without best times: there the panel would otherwise be narrower than in every
	 * later run, stand elsewhere at GUI scale 4, and leave the table no room beside it. The rows that aren't there yet keep theirs, too.
	 *
	 * @param projected where the run is heading, for End, unknown once it has a time; needs no room, as End has no delta then
	 */
	private fun fill(p: Panel, floor: Optional<Floor>, splits: SplitTable, phase: RunPhase, projected: Long, sPlus: SPlusTime,
		possible: Long) {
		val colourblind = prefs.colourblind()
		header(p, floor)
		for (s in splits.rows()) {
			p.reserve(s.split().label(), Theme.verdictPrefix(false, colourblind) + WIDEST_DELTA, WIDEST_TIME)
		}
		if (sPlusOn()) p.reserve(S_PLUS, Theme.verdictPrefix(false, colourblind) + WIDEST_DELTA, WIDEST_TIME)
		p.keepRows(splits.rows().size + (if (sPlusOn()) 1 else 0) + (if (possibleOn()) 1 else 0), false)
		var last: SplitTable.Row? = null
		for (s in splits.shown(phase, projected != SplitTimes.UNKNOWN)) {
			val label = s.split().label()
			if (s.split() == Split.END && projected != SplitTimes.UNKNOWN) {
				p.row(label, ABOUT + timeText(projected, false)).valueColour(Theme.TEXT_SECONDARY)
			} else timeRow(p, s, false, colourblind)
			if (s.delta().isPresent) last = s
		}
		last?.let { small(p, it.delta().asLong, colourblind) }
		if (sPlusOn() && phase != RunPhase.LOBBY) sPlusRow(p, sPlus, false, true, colourblind)
		if (possibleOn() && phase != RunPhase.LOBBY) possibleRow(p, possible, false)
	}
}
