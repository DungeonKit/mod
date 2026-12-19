package dev.dungeonkit.feature.dragons

import dev.dungeonkit.core.boss.Dragon
import dev.dungeonkit.core.boss.DragonBoard
import dev.dungeonkit.core.config.Category
import dev.dungeonkit.core.config.Config
import dev.dungeonkit.core.config.FeatureSettings
import dev.dungeonkit.core.config.FeatureSpec
import dev.dungeonkit.core.dungeon.DungeonState
import dev.dungeonkit.core.hud.HudPosition
import dev.dungeonkit.core.hud.HudStack
import dev.dungeonkit.core.model.BossPhase
import dev.dungeonkit.ui.Panel
import dev.dungeonkit.ui.Sigil
import dev.dungeonkit.ui.Theme
import dev.dungeonkit.ui.UiPrefs
import dev.dungeonkit.ui.hud.HudElement
import dev.dungeonkit.ui.hud.HudScene
import java.util.function.LongSupplier
import java.util.function.ToIntFunction

/**
 * "Dragons": in M7's last phase, a row per dragon in its colour: its health while it lives (from the sidebar), "Done" once its
 * statue is destroyed, else a muted dash. The header counts the done ones. The `mc` side ([dev.dungeonkit.mc.DragonStatueScanner])
 * reads the statues' chins.
 */
class DragonBoardFeature(
	config: Config, textWidth: ToIntFunction<String>, private val prefs: UiPrefs, private val now: LongSupplier?,
) : HudElement {
	companion object {
		@JvmField
		val SPEC: FeatureSpec = FeatureSpec.of("dragon_board", "Dragons",
			"Lists the five M7 dragons with their health from the sidebar, and which are done for good.", Category.BOSS, true)

		@JvmField
		val DEFAULT_POSITION: HudPosition = HudStack.COLUMN

		const val TITLE = "Dragons"

		/** As wide as a health the sidebar can show ("99.9M"), so a number coming in doesn't widen the panel. */
		private const val WIDEST_HEALTH = "99.9M"
		private const val DONE = "Done"

		private val SCENES = setOf(HudScene.BOSS)

		/** The same five rows for the preview and the fight. */
		@JvmStatic
		fun fill(p: Panel, board: DragonBoard, colourblind: Boolean) {
			p.clearRows()
			for (d in Dragon.entries) {
				p.reserve(d.colour, null, WIDEST_HEALTH)
				val health = board.health(d)
				val row = p.row(d.colour, health ?: if (board.done(d)) DONE else null).dot(Theme.dragon(d.ordinal))
				if (health == null && board.done(d)) row.valueColour(Theme.success(colourblind))
			}
			val done = board.doneCount()
			p.header(TITLE, "$done done", if (done > 0) Theme.TEXT_PRIMARY else Theme.TEXT_MUTED)
		}

		/** Mid-fight: one dead, two alive, two still to come. */
		@JvmStatic
		fun previewBoard(): DragonBoard = DragonBoard().apply {
			onSidebar(listOf("Flame Dragon 640M", "Ice Dragon 1.2B"))
			onChin(Dragon.POWER, true)
		}
	}

	private val settings: FeatureSettings = config.register(SPEC)
	private val board = DragonBoard()
	private val livePanel = Panel(textWidth).sigil(Sigil.DRAGON).also { if (now != null) it.motion(prefs) }
	private val previewPanel = Panel(textWidth).sigil(Sigil.DRAGON)
	private var previewColourblind = prefs.colourblind()
	private var inPhase = false
	private var lines: List<String> = emptyList()
	private var shownVersion = -1
	private var shownColourblind = false

	init {
		fill(previewPanel, previewBoard(), previewColourblind)
	}

	override fun id(): String = SPEC.id()

	override fun name(): String = SPEC.name()

	override fun defaultPosition(): HudPosition = DEFAULT_POSITION

	override fun enabled(): Boolean = settings.enabled()

	override fun scenes(): Set<HudScene> = SCENES

	override fun turn(): String = HudElement.BOSS_PHASE

	/** Every state the tracker publishes. */
	fun onState(s: DungeonState?) {
		val now = s != null && s.inBoss() && s.bossPhase().orElse(null) == BossPhase.WITHER_KING
		if (now == inPhase) return
		inPhase = now
		if (now) board.onSidebar(lines) else board.clear()
	}

	/** The sidebar's lines, each time they change. Kept, because the dragons can be listed before the phase is known. */
	fun onSidebar(lines: List<String>) {
		this.lines = lines
		if (inPhase) board.onSidebar(lines)
	}

	/** Whether the scanner should look at the statues. */
	fun active(): Boolean = settings.enabled() && inPhase

	/** Whether the block of [dragon]'s statue chin is air. */
	fun onChin(dragon: Dragon, air: Boolean) {
		if (inPhase) board.onChin(dragon, air)
	}

	/** The value of [dragon]'s row: health, "Done" or null. */
	fun shown(dragon: Dragon): String? = board.health(dragon) ?: if (board.done(dragon)) DONE else null

	override fun preview(): Panel {
		if (prefs.colourblind() != previewColourblind) {
			previewColourblind = prefs.colourblind()
			fill(previewPanel, previewBoard(), previewColourblind)
		}
		return previewPanel.layout()
	}

	override fun live(): Panel? {
		if (!active()) {
			if (shownVersion != -1) {
				shownVersion = -1
				livePanel.resetWidth()
			}
			return null
		}
		now?.let { livePanel.now(it.asLong) }
		val cb = prefs.colourblind()
		if (board.version != shownVersion || cb != shownColourblind) {
			shownVersion = board.version
			shownColourblind = cb
			fill(livePanel, board, cb)
		}
		return livePanel.layout()
	}
}
