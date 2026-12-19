package dev.dungeonkit.core.screens

/** The screens the title leads to, in the three groups that each get their own backdrop motif. */
enum class MenuGroup {
	/** World select, create world and its sub-screens, edit world. */
	WORLDS,

	/** The server list, add/edit server, direct connect, connecting, disconnected. */
	SERVERS,

	/** Options and every sub-screen, language, packs, credits. */
	OPTIONS,
}

/** A screen corner a backdrop motif sits in. */
enum class Corner(val right: Boolean, val bottom: Boolean) {
	TOP_LEFT(false, false), TOP_RIGHT(true, false), BOTTOM_LEFT(false, true), BOTTOM_RIGHT(true, true);

	/** The same corner on the screen's other side. */
	fun mirrored(): Corner = when (this) {
		TOP_LEFT -> TOP_RIGHT
		TOP_RIGHT -> TOP_LEFT
		BOTTOM_LEFT -> BOTTOM_RIGHT
		BOTTOM_RIGHT -> BOTTOM_LEFT
	}
}

/** A backdrop motif: what is cut, in which corner, and how far from the screen's edges ([margin] 0: flush, as the title's planet). */
class BackdropMark(@JvmField val engraving: Engraving, @JvmField val corner: Corner, @JvmField val margin: Int)

/**
 * The motifs cut into the backdrop of the screens the title leads to (docs/DESIGN.md "One family"): one per group and theme,
 * in a corner where no widget runs. Worlds bottom right (where the title's planet is), servers top left (the sky), options
 * bottom left. Pure logic: the glue asks [place] against each widget's box.
 */
object BackdropMarks {
	/** From the screen's edges, and the least room kept to any widget. */
	const val MARGIN = 6
	const val GAP = 4

	private val ORBIT = arrayOf(
		BackdropMark(Engravings.ORBIT_PLANET_ARC, Corner.BOTTOM_RIGHT, 0),
		BackdropMark(Engravings.ORBIT_STARS, Corner.TOP_LEFT, MARGIN),
		BackdropMark(Engravings.ORBIT_ELLIPSE, Corner.BOTTOM_LEFT, MARGIN),
	)
	private val CRYPT = arrayOf(
		BackdropMark(Engravings.CRYPT_SLABS, Corner.BOTTOM_RIGHT, MARGIN),
		BackdropMark(Engravings.CRYPT_RUNES, Corner.TOP_LEFT, MARGIN),
		BackdropMark(Engravings.CRYPT_STONES, Corner.BOTTOM_LEFT, MARGIN),
	)
	private val VIGIL = arrayOf(
		BackdropMark(Engravings.VIGIL_HORIZON, Corner.BOTTOM_RIGHT, MARGIN),
		BackdropMark(Engravings.VIGIL_FIRES, Corner.TOP_LEFT, MARGIN),
		BackdropMark(Engravings.VIGIL_SUNDIAL, Corner.BOTTOM_LEFT, MARGIN),
	)

	/** [group]'s motif in [family]; none in Competitive (plain). */
	@JvmStatic
	fun of(family: ScreenFamily, group: MenuGroup): BackdropMark? = when (family) {
		ScreenFamily.SPACE -> ORBIT[group.ordinal]
		ScreenFamily.CRYPT -> CRYPT[group.ordinal]
		ScreenFamily.FLAT -> VIGIL[group.ordinal]
		ScreenFamily.PANORAMA -> null
	}

	/** The motif's left edge in [corner] of a [screenW] wide screen. */
	@JvmStatic
	fun x(mark: BackdropMark, corner: Corner, screenW: Int): Int =
		if (corner.right) screenW - mark.margin - mark.engraving.w else mark.margin

	/** The motif's top edge in [corner] of a [screenH] tall screen. */
	@JvmStatic
	fun y(mark: BackdropMark, corner: Corner, screenH: Int): Int =
		if (corner.bottom) screenH - mark.margin - mark.engraving.h else mark.margin

	/** Whether a motif at ([x], [y]) in [mark]'s size keeps [GAP] from the box ([bx], [by], [bw]x[bh]). */
	@JvmStatic
	fun clear(mark: BackdropMark, x: Int, y: Int, bx: Int, by: Int, bw: Int, bh: Int): Boolean {
		if (bw <= 0 || bh <= 0) return true
		val e = mark.engraving
		return x + e.w + GAP <= bx || bx + bw + GAP <= x || y + e.h + GAP <= by || by + bh + GAP <= y
	}

	/** Whether the motif fits on a [screenW]x[screenH] screen at all, with room for its margins. */
	@JvmStatic
	fun fits(mark: BackdropMark, screenW: Int, screenH: Int): Boolean =
		mark.engraving.w + 2 * mark.margin <= screenW / 3 && mark.engraving.h + 2 * mark.margin <= screenH / 3
}
