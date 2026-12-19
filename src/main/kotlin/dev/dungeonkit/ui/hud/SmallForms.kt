package dev.dungeonkit.ui.hud

import dev.dungeonkit.ui.Panel

/**
 * The small form of HUD panels (docs/DESIGN.md "HUD editor"): the header line alone, the title and the one value that matters,
 * drawn by the usual header code as a panel without rows. The value is the one the panel names ([Panel.small]: "Splits -2.8",
 * "Score 278 S"), else the big number where it has one ("Run 4:07", "Secrets 3/5"), else the header's status ("Party 4/5 alive"). A panel without a title, a card (the target
 * card) or one that floats has none.
 *
 * One panel per element id, kept and filled again each frame, so the live path allocates nothing once each has been seen.
 * The live HUD and the editor each have their own: a preview and the live panel are not the same.
 */
class SmallForms {
	private val panels = HashMap<String, Panel>()

	/** The small form of [source] (laid out, in [source]'s look) for element [id], or `null` when it has none. */
	fun of(id: String, source: Panel): Panel? {
		val title = source.title() ?: return null
		if (source.card() != null) return null
		val small = panels.getOrPut(id) { Panel(source.textWidth()) }
		// Another panel in the same place (the end-of-run form has its own title): its width starts again.
		if (small.title() != title) small.resetWidth()
		val hero = source.hero()
		val named = source.smallValue()
		if (named != null) small.header(title, named, source.smallColour())
		else if (hero != null) small.header(title, hero.shownValue(), hero.shownColour())
		else small.header(title, source.status(), source.statusColour())
		small.sigil(source.sigil()).gold(source.gold()).clearRows()
		return small.layout(source.look())
	}

	companion object {
		/** Whether [element] can be set small in the editor. */
		@JvmStatic
		fun possible(element: HudElement): Boolean {
			if (element.floats()) return false
			val preview = element.preview()
			return preview.title() != null && preview.card() == null
		}
	}
}
