package dev.dungeonkit.ui.clickgui

import dev.dungeonkit.core.config.Category
import dev.dungeonkit.core.config.Config
import dev.dungeonkit.core.config.OptionSpec
import dev.dungeonkit.core.hud.HudScale
import dev.dungeonkit.core.hud.Rect
import dev.dungeonkit.ui.Theme
import dev.dungeonkit.ui.UiPrefs
import dev.dungeonkit.ui.config.ConfigScreenModel
import dev.dungeonkit.ui.config.OptionEdits
import dev.dungeonkit.ui.config.OptionRow
import dev.dungeonkit.ui.config.SearchField
import dev.dungeonkit.ui.config.SettingsSearch
import dev.dungeonkit.ui.config.SliderGrip
import dev.dungeonkit.ui.config.TextFit
import java.util.Collections
import java.util.EnumMap
import java.util.EnumSet
import java.util.function.ToIntFunction
import kotlin.math.floor
import kotlin.math.roundToInt

/**
 * State and rules of the ClickGUI (docs/DESIGN.md "ClickGUI"), the second front end over the same [Config] as
 * the classic screen ([ConfigScreenModel]): one draggable panel per [Category], its features as modules
 * (left click switches one on or off, right click opens its options), the global options as the "General settings"
 * module of General, and a search at the bottom that leaves only matching modules (and hides panels with none). No
 * drawing and no Minecraft: the screen calls [layout] each frame and forwards the mouse and keys.
 *
 * `width`: a text's width in GUI pixels. Every panel is made at least as wide as the longest name of any panel
 * needs ([ClickGuiLayout.need]), so the columns wrap sooner instead of cutting a name. A category with no
 * features gets no panel (docs/DESIGN.md "ClickGUI": HUD is the "HUD editor" button).
 */
class ClickGuiModel(private val config: Config, prefs: UiPrefs, width: ToIntFunction<String>) {
	/** What a mouse position is over. */
	enum class Kind {
		NONE, SEARCH, HEADER, MODULE, OPTION, OPTION_RESET, PANEL,

		/** The buttons on the search's line: open the classic screen, open the HUD editor, put the panels back. */
		CLASSIC, HUD_EDITOR, RESET
	}

	/** What is under the mouse; `panel`, `module` and `row` are null where they don't apply. */
	data class Hit(
		@get:JvmName("kind") val kind: Kind,
		@get:JvmName("panel") val panel: ClickPanel?,
		@get:JvmName("module") val module: ClickModule?,
		@get:JvmName("row") val row: OptionRow?,
	) {
		companion object {
			@JvmField
			val NONE = Hit(Kind.NONE, null, null, null)
		}
	}

	private val panels = ArrayList<ClickPanel>()
	private val panelsView: List<ClickPanel> = Collections.unmodifiableList(panels)

	/** Back to front: the last one is drawn on top and gets the mouse first. */
	private val order = ArrayList<ClickPanel>()
	private val orderView: List<ClickPanel> = Collections.unmodifiableList(order)
	private val places: MutableMap<Category, PanelPlace> = EnumMap(Category::class.java)
	private val folded: MutableSet<Category> = EnumSet.noneOf(Category::class.java)
	private val field = SearchField(ConfigScreenModel.MAX_QUERY)

	/** [SettingsSearch.normalise] of the query, kept on every edit ([searched]): read many times a frame. */
	private var normalised = ""

	/** [noMatchText] and [queryShown] as last worked out, for the query's version and room they were for. */
	private var noMatchText: String? = null
	private var noMatchVersion = -1
	private var noMatchRoom = 0
	private var queryShown: String? = null
	private var queryVersion = -1
	private var queryRoom = 0

	private var screenW = -1
	private var screenH = -1
	private var dirty = true
	private var dragging: ClickPanel? = null
	private var grabX = 0
	private var grabY = 0

	/** The slider held by the mouse or the arrows (the config is in a batch until it is let go). */
	private val grip = SliderGrip<ClickModule>(config)

	private val focus = ClickFocus(this)

	/** Real pixels per GUI pixel: decides where "HUD scale" stops. */
	private var guiScale = 1

	/** The frame's time ([now]); every ease reads it. */
	private var now = 0L

	/** Eases run ("Animations" on and a look with motion); Reduce motion stops them anyway. Off until [now] says. */
	private var animate = false

	/** `prefs` with [animate]: what every ease of the model follows. */
	private val motion = object : UiPrefs {
		override fun reduceMotion() = !animate || prefs.reduceMotion()
		override fun colourblind() = prefs.colourblind()
	}

	/** Narrowest a panel may be so no name is cut ([ClickGuiLayout.need]); 0 without a width function. */
	private val need: Int

	/** A model that knows no text widths: panels take [ClickGuiLayout.PREF_W], names may be cut. */
	constructor(config: Config, prefs: UiPrefs) : this(config, prefs, ToIntFunction { 0 })

	init {
		for (c in Category.entries) {
			val modules = ArrayList<ClickModule>()
			if (c == Category.GENERAL) {
				modules += ClickModule(ConfigScreenModel.GLOBAL_ID, Config.GLOBAL_NAME, "", c, null, config.global(), prefs, motion)
			}
			for (f in config.features(c)) {
				modules += ClickModule(f.id(), f.spec().name(), f.spec().description(), c, f, f.options(), prefs, motion)
			}
			if (modules.isEmpty()) continue
			val p = ClickPanel(c, modules, motion)
			panels += p
			order += p
		}
		need = panels.maxOfOrNull { ClickGuiLayout.need(it.title(), it.modules(), width) } ?: 0
	}

	/** Narrowest a panel is made, so no name is cut (0 if the model knows no widths). */
	fun need(): Int = need

	/** Every panel in category order. */
	fun panels(): List<ClickPanel> = panelsView

	/** Panels back to front, for drawing; hidden ones ([shows]) are still in it. */
	fun drawOrder(): List<ClickPanel> = orderView

	/** A panel is drawn: always without a search, only with a match while searching. */
	fun shows(p: ClickPanel): Boolean = !searching() || p.shown.isNotEmpty()

	/** The panel of `c`, or `null` for a category with no features (it has no panel). */
	fun panel(c: Category): ClickPanel? = panels.firstOrNull { it.category() == c }

	// Motion

	/**
	 * The frame's clock: call before [layout] and [hit]. Modules open and close and panels fold eased over
	 * [Theme.MOTION_OPEN_MS] while `animate` (the screen's "Animations" and the look's motion) and Reduce
	 * motion is off; else every change is instant. Heights follow at once, so hit testing matches what is drawn.
	 */
	fun now(nowMs: Long, animate: Boolean) {
		now = nowMs
		this.animate = animate
		for (p in panels) p.tick(nowMs)
	}

	// Layout

	/** Places every panel for this screen size; cheap when nothing changed. Call at the start of each frame. */
	fun layout(screenW: Int, screenH: Int) {
		if (!dirty && screenW == this.screenW && screenH == this.screenH) return
		this.screenW = screenW
		this.screenH = screenH
		dirty = false
		val cells = ClickGuiLayout.start(panels.size, screenW, screenH, need)
		val bottom = ClickGuiLayout.roomBottom(screenH)
		for ((i, p) in panels.withIndex()) {
			val cell = cells[i]
			p.w = cell.w()
			p.column = (cell.x() - ClickGuiLayout.MARGIN) / maxOf(1, cell.w() + ClickGuiLayout.GAP)
			p.folded = p.category() in folded
			val place = places[p.category()]
			if (place == null) {
				p.x = cell.x()
				p.y = cell.y()
				p.maxHeight = cell.h()
				p.placed = false
			} else {
				p.x = ClickGuiLayout.x(place, p.w, screenW)
				p.y = ClickGuiLayout.y(place, screenH)
				p.maxHeight = bottom - p.y
				p.placed = true
			}
			p.clampScroll()
		}
	}

	fun search(): Rect = ClickGuiLayout.search(screenW, screenH)

	/**
	 * A button's place: [Kind.CLASSIC] left of the search, [Kind.HUD_EDITOR] right of it, [Kind.RESET]
	 * left of "Classic" and only while a panel is moved or folded; `null` while it isn't shown or doesn't fit.
	 */
	fun button(kind: Kind): Rect? = when (kind) {
		Kind.CLASSIC -> ClickGuiLayout.button(-1, screenW, screenH)
		Kind.HUD_EDITOR -> ClickGuiLayout.button(1, screenW, screenH)
		Kind.RESET -> if (places.isEmpty() && folded.isEmpty()) null else ClickGuiLayout.button(-2, screenW, screenH)
		else -> null
	}

	// Places

	/** Where the player moved panels to, to be saved ("Remember places", [SavedPlaces]); unmoved ones are not in it. */
	fun places(): Map<Category, PanelPlace> = Collections.unmodifiableMap(places)

	/** Panels the player folded to their header. */
	fun folds(): Set<Category> = Collections.unmodifiableSet(folded)

	/** Puts panels back where they were left; categories not in `moved` take their start place. */
	fun restore(moved: Map<Category, PanelPlace>, folds: Set<Category>) {
		places.clear()
		folded.clear()
		// Only categories that have a panel: a saved place of one without (HUD) would count as moved for "Reset".
		for (p in panels) {
			moved[p.category()]?.let { places[p.category()] = it }
			if (p.category() in folds) folded += p.category()
		}
		for (p in panels) {
			p.folded = p.category() in folded
			p.snapFold()
		}
		dirty = true
	}

	/** Every panel back to its start place, unfolded. */
	fun resetPlaces() = restore(emptyMap(), emptySet())

	/** Puts back saved places. */
	fun restore(saved: SavedPlaces) = restore(saved.places, saved.folds)

	// Search

	fun query(): String = field.text()

	fun searching(): Boolean = normalised.isNotEmpty()

	/** A search that leaves no panel: the screen says so above the search box instead of showing nothing at all. */
	fun noMatch(): Boolean = searching() && panels.all { it.shown.isEmpty() }

	/**
	 * What [noMatch] shows: the classic screen's words, the query cut to `room` pixels. Worked out again only
	 * when the query or the room changes (the screen asks every frame; `width` is taken to be the same function).
	 */
	fun noMatchText(room: Int, width: ToIntFunction<String>): String {
		val cached = noMatchText
		if (cached != null && noMatchVersion == field.version() && noMatchRoom == room) return cached
		val before = "No settings match \""
		val made = before + TextFit.ellipsize(field.text().trim(Character::isWhitespace),
			room - width.applyAsInt(before) - width.applyAsInt("\""), width) + '"'
		noMatchText = made
		noMatchVersion = field.version()
		noMatchRoom = room
		return made
	}

	/**
	 * The query as the search box shows it in `room` pixels: its end, cut from the left
	 * ([ClickGuiLayout.tail]). Cached like [noMatchText].
	 */
	fun queryShown(room: Int, width: ToIntFunction<String>): String {
		val cached = queryShown
		if (cached != null && queryVersion == field.version() && queryRoom == room) return cached
		val made = ClickGuiLayout.tail(field.text(), room, width)
		queryShown = made
		queryVersion = field.version()
		queryRoom = room
		return made
	}

	fun type(codepoint: Int): Boolean = searched(field.type(codepoint))

	fun paste(text: String): Boolean = searched(field.paste(text))

	fun backspace(word: Boolean): Boolean = searched(field.backspace(word))

	/** Empties the search; false if it was empty (so Escape can close the screen instead). */
	fun clearSearch(): Boolean = searched(field.clear())

	/** Every change of the query goes through here: [searching] reads what it keeps. */
	private fun searched(changed: Boolean): Boolean {
		if (!changed) return false
		val q = SettingsSearch.normalise(field.text())
		normalised = q
		for (p in panels) {
			p.shown.clear()
			p.modules().filterTo(p.shown) { q.isEmpty() || it.matches(q) }
			p.scroll = 0
		}
		dirty = true
		return true
	}

	// Hit testing and input

	fun hit(mx: Double, my: Double): Hit {
		dragging?.let { return Hit(Kind.HEADER, it, null, null) }
		for (i in order.indices.reversed()) {
			val p = order[i]
			if (!shows(p)) continue
			if (p.header().contains(mx, my)) return Hit(Kind.HEADER, p, null, null)
			val body = p.body()
			if (!body.contains(mx, my)) continue
			var top = body.y() - p.scroll
			for (m in p.shown) {
				if (my < top + m.height()) {
					if (my < top + ClickGuiLayout.MODULE_H) return Hit(Kind.MODULE, p, m, null)
					var rowTop = top + ClickGuiLayout.MODULE_H
					for (r in m.rows()) {
						rowTop += ClickGuiLayout.rowHeight(r.spec())
						if (my >= rowTop) continue
						val reset = mx < p.x + ClickGuiLayout.INDENT && m.changed(r)
						return Hit(if (reset) Kind.OPTION_RESET else Kind.OPTION, p, m, r)
					}
				}
				top += m.height()
			}
			return Hit(Kind.PANEL, p, null, null)
		}
		if (search().contains(mx, my)) return Hit(Kind.SEARCH, null, null, null)
		for (k in BUTTONS) {
			if (button(k)?.contains(mx, my) == true) return Hit(k, null, null, null)
		}
		return Hit.NONE
	}

	/**
	 * A mouse press ([LEFT] or [RIGHT]). On a header: left starts a drag, right folds the panel to its
	 * header. On a module: left switches the feature (opens the global options, which have no switch), right opens or
	 * closes its options. Any press on a panel brings it to the front. Returns the hit, so the screen can edit an option
	 * or focus the search.
	 */
	fun press(mx: Double, my: Double, button: Int): Hit {
		val h = hit(mx, my)
		releaseKey()
		focus.drop(h)
		h.panel?.let { toFront(it) }
		when (h.kind) {
			Kind.HEADER -> {
				// A header hit always has its panel.
				val p = h.panel!!
				if (button == LEFT) {
					dragging = p
					grabX = floor(mx).toInt() - p.x
					grabY = floor(my).toInt() - p.y
				} else if (button == RIGHT) {
					fold(p, !p.folded)
				}
			}
			// A module hit has its panel and module, an option hit its row too.
			Kind.MODULE -> {
				val m = h.module!!
				if (button == RIGHT || (button == LEFT && !m.switchable())) toggleExpanded(h.panel!!, m)
				else if (button == LEFT) m.feature().toggle()
			}
			Kind.OPTION -> pressOption(h.panel!!, h.module!!, h.row!!, mx, my, button)
			Kind.OPTION_RESET -> if (button == LEFT) OptionEdits.reset(h.module!!.options(), h.row!!.spec())
			Kind.RESET -> if (button == LEFT) resetPlaces()
			else -> {}
		}
		return h
	}

	/**
	 * An option row pressed, through the same edits as the classic screen ([OptionEdits]): left on a switch's row
	 * flips it, on a slider's track grabs the slider (the config saves once, on release), on a choice or colour goes one
	 * forward; right goes one back.
	 */
	private fun pressOption(p: ClickPanel, m: ClickModule, r: OptionRow, mx: Double, my: Double, button: Int) {
		when (val spec = r.spec()) {
			is OptionSpec.IntOption -> {
				val row = p.optionRow(m, r) ?: return
				val track = ClickGuiLayout.track(row)
				if (button != LEFT || !grown(track).contains(mx, my)) return
				release()
				grip.hold(r, m, track)
				OptionEdits.slide(m.options(), spec, track, mx, m.sharpOnly(r), guiScale)
			}
			is OptionSpec.BoolOption -> if (button == LEFT) OptionEdits.press(m.options(), spec)
			else -> OptionEdits.cycle(m.options(), spec, if (button == RIGHT) -1 else 1)
		}
	}

	/** The slider being dragged, or `null`. */
	fun sliding(): OptionRow? = grip.row

	/** Real pixels per GUI pixel, for "HUD scale", which stops only where the HUD is sharp. */
	fun guiScale(guiScale: Int) {
		this.guiScale = maxOf(1, guiScale)
	}

	/** The screen goes away: ends a slider drag, so its change is saved. */
	fun close() = release()

	/**
	 * The mouse moved with the button held: a grabbed slider follows it; else the panel being dragged moves so the
	 * grabbed point follows the mouse, kept on the screen.
	 */
	fun drag(mx: Double, my: Double) {
		val row = grip.row
		val module = grip.owner
		val track = grip.track
		if (row != null && module != null && track != null) {
			OptionEdits.slide(module.options(), row.spec() as OptionSpec.IntOption, track, mx, module.sharpOnly(row), guiScale)
			return
		}
		val p = dragging ?: return
		val x = ClickGuiLayout.clampX(floor(mx).toInt() - grabX, p.w, screenW)
		val y = ClickGuiLayout.clampY(floor(my).toInt() - grabY, screenH)
		places[p.category()] = ClickGuiLayout.place(x, y, p.w, screenW, screenH)
		dirty = true
		layout(screenW, screenH)
	}

	/** The button was let go: ends a panel drag, and a slider drag (the config saves once now). */
	fun release() {
		dragging = null
		grip.release()
	}

	fun dragging(): ClickPanel? = dragging

	/** Scrolls the panel under the mouse; positive notches = wheel up. True if it moved. */
	fun scroll(mx: Double, my: Double, notches: Double): Boolean {
		val p = hit(mx, my).panel ?: return false
		val before = p.scroll
		p.scroll -= (notches * SCROLL_STEP).roundToInt()
		p.clampScroll()
		return p.scroll != before
	}

	fun toggleExpanded(p: ClickPanel, m: ClickModule) {
		m.expanded = !m.expanded
		p.tick(now)
	}

	/** Folds a panel to its header or opens it again; remembered, but it doesn't count as moved. */
	fun fold(p: ClickPanel, fold: Boolean) {
		if (fold) folded += p.category() else folded -= p.category()
		p.folded = fold
		p.tick(now)
		dirty = true
	}

	// Keyboard (stops, settling and brackets in [ClickFocus])

	/**
	 * The stop with the keyboard focus, as the mouse would hit it; [Hit.NONE] for none. What the search, a fold or a
	 * closed module took away is given to what is left of it ([ClickFocus.current]).
	 */
	fun focus(): Hit = focus.current()

	/** Tab (`dir` 1) or Shift+Tab (-1): the next stop in reading order, panel by panel, then the buttons, and round. */
	fun focusNext(dir: Int) = moveFocus(dir, false)

	/** Down (1) or Up (-1): the next header, module or button, past option rows. */
	fun focusHead(dir: Int) = moveFocus(dir, true)

	private fun moveFocus(dir: Int, heads: Boolean) {
		releaseKey()
		focus.move(dir, heads)
		keyUsed()
	}

	/**
	 * Enter went down: [activate], once until it is let go. `null` without focus (the key is the game's); else the stop
	 * pressed, or [Hit.NONE] while the key is still held.
	 */
	fun enterPressed(): Hit? {
		if (focus() == Hit.NONE) return null
		if (focus.enterHeld) return Hit.NONE
		focus.enterHeld = true
		return activate()
	}

	/** Enter was let go. */
	fun enterReleased() {
		focus.enterHeld = false
	}

	/**
	 * Enter on the focus: what a left click there does, but a header folds or opens (a left click would grab it to drag).
	 * Returns the stop, so the screen opens what "Classic" and "HUD editor" open and plays the click of a switch.
	 */
	fun activate(): Hit {
		val h = focus()
		val p = h.panel
		val m = h.module
		val r = h.row
		releaseKey()
		when (h.kind) {
			Kind.HEADER -> p?.let { fold(it, !it.folded) }
			Kind.MODULE -> if (p != null && m != null) {
				if (m.switchable()) m.feature().toggle() else toggleExpanded(p, m)
			}
			Kind.OPTION -> if (m != null && r != null) when (val spec = r.spec()) {
				is OptionSpec.IntOption -> {}
				is OptionSpec.BoolOption -> OptionEdits.press(m.options(), spec)
				else -> OptionEdits.cycle(m.options(), spec, 1)
			}
			Kind.OPTION_RESET -> if (m != null && r != null) OptionEdits.reset(m.options(), r.spec())
			Kind.RESET -> resetPlaces()
			else -> {}
		}
		if (h != Hit.NONE) keyUsed()
		return h
	}

	/**
	 * Left (`dir` -1) or Right (1) on the focus: a header folds or opens, a module closes or opens its options, an option
	 * goes one step down or up (a switch off or on, a choice or colour back or on, a slider by 1, or a tenth with `big`;
	 * the config saves once the key is let go). False where the arrows do nothing.
	 */
	fun adjust(dir: Int, big: Boolean): Boolean {
		val h = focus()
		val p = h.panel
		val m = h.module
		val r = h.row
		when (h.kind) {
			Kind.HEADER -> p?.let { if (it.folded != dir < 0) fold(it, dir < 0) }
			Kind.MODULE -> if (p != null && m != null && m.rows().isNotEmpty() && m.expanded != dir > 0) toggleExpanded(p, m)
			Kind.OPTION -> if (m != null && r != null) adjustOption(m, r, dir, big)
			else -> return false
		}
		keyUsed()
		return true
	}

	private fun adjustOption(m: ClickModule, r: OptionRow, dir: Int, big: Boolean) {
		when (val spec = r.spec()) {
			is OptionSpec.BoolOption -> m.options().set(spec.key(), dir > 0)
			is OptionSpec.IntOption -> {
				if (grip.row != null && !grip.byKey) return // the mouse has it
				if (grip.row !== r) release() // a key takes over from a panel drag too
				grip.hold(r, m, null)
				val step = if (big) maxOf(1, (spec.max() - spec.min()) / 10) else 1
				val value = m.options().integer(spec.key())
				m.options().set(spec.key(),
					if (m.sharpOnly(r)) HudScale.stepPercent(value, dir * step, guiScale)
					else (value + dir * step).coerceIn(spec.min(), spec.max()))
			}
			else -> OptionEdits.cycle(m.options(), spec, dir)
		}
	}

	/** A key was let go: a slider moved by the arrows saves once now. */
	fun keyReleased() = releaseKey()

	private fun releaseKey() {
		if (grip.byKey) grip.release()
	}

	/** The mouse moved: its hover has the tooltip again (the brackets stay). */
	fun mouseMoved() {
		focus.keysLead = false
	}

	/** A key was used since the mouse last moved, and something has the focus: the focus's tooltip shows. */
	fun keysLead(): Boolean = focus.keysLead && focus() != Hit.NONE

	/** A key moved the focus or changed what it is on: the panel comes to the front and scrolls the stop into view. */
	private fun keyUsed() {
		focus.keysLead = true
		val h = focus.at
		val p = h.panel ?: return
		toFront(p)
		val row = focus.row(h) ?: return
		val body = p.body()
		if (row.y() < body.y()) p.scroll -= body.y() - row.y()
		else if (row.bottom() > body.bottom()) p.scroll += minOf(row.bottom() - body.bottom(), row.y() - body.y())
		p.clampScroll()
	}

	/** What the focus's brackets stand round, or `null` without focus ([ClickFocus.rect]). */
	fun focusRect(): Rect? = focus.rect()

	private fun toFront(p: ClickPanel) {
		if (order.last() === p) return
		order.remove(p)
		order += p
	}

	companion object {
		const val LEFT = 0
		const val RIGHT = 1

		/** Pixels per scroll-wheel notch inside a panel. */
		const val SCROLL_STEP = 16

		/** The buttons in drawing order. */
		@JvmField
		val BUTTONS: List<Kind> = listOf(Kind.RESET, Kind.CLASSIC, Kind.HUD_EDITOR)

		/** A slider track is thin: it takes presses 2 px above and below it too. */
		private fun grown(r: Rect) = Rect(r.x() - 2, r.y() - 2, r.w() + 4, r.h() + 4)
	}
}
