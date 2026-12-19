package dev.dungeonkit.ui.screens

import dev.dungeonkit.core.screens.Engraving
import dev.dungeonkit.core.screens.Engravings
import dev.dungeonkit.core.screens.ScreenFamily
import dev.dungeonkit.ui.MenuColours
import dev.dungeonkit.ui.Theme

/**
 * The colours of the themed Minecraft screens (docs/DESIGN.md "Themed screens"), worked out from the theme's menu colours so a
 * pack's colours reach them. The few that are not a theme colour are the flat looks' black and white washes, named here.
 *
 * @param family which look: backdrop and button style
 * @param menu   the theme's menu colours
 */
data class ScreenLook(val family: ScreenFamily, val menu: MenuColours) {
	/** Laid over Cryptlight's bricks: the theme's shade at 84 %, so the bricks are only just there. */
	val bricksDark: Int = Theme.argb(BRICKS_DARK, menu.shade())

	/** Orbit's sky: halfway from the shade to the inset, opaque. */
	val ink: Int = opaque(Theme.mix(menu.shade(), menu.inset(), 0.5f))

	/** The planet's night side (the inset) and day side (the raised surface a little towards the border). */
	val planetNight: Int = opaque(menu.inset())
	val planetDay: Int = opaque(Theme.mix(menu.raised(), menu.border(), 0.4f))

	/** The planet's tones, night to day, its atmosphere rim (the accent by day, the border by night) and the bands' deep. */
	val planet: Planet.Palette = Planet.Palette.of(planetNight, planetDay, opaque(menu.accent()), opaque(menu.border()), opaque(menu.shade()))

	/** Vigil's flat backdrop: the shade, opaque. */
	val flat: Int = opaque(menu.shade())

	/**
	 * A flat look's button: on Vigil's flat backdrop a plate of white at 7 % (the shade there would vanish into it), on
	 * Competitive's bright panorama the shade at 90 %.
	 */
	val flatButton: Int = if (family == ScreenFamily.FLAT) Theme.argb(FLAT_PLATE, WHITE) else Theme.argb(FLAT_BUTTON, menu.shade())

	/** A flat look's button inside a window (the pause menu): the white plate in both, as black on the black window would vanish. */
	val flatWindowButton: Int = Theme.argb(FLAT_PLATE, WHITE)

	/** A flat look's hovered button: its 1 px frame (Vigil the accent, Competitive white at 55 %) and a faint white wash. */
	val flatHoverFrame: Int = if (family == ScreenFamily.FLAT) menu.accent() else Theme.argb(0.55f, WHITE)
	val flatHoverWash: Int = Theme.argb(0.08f, WHITE)

	/** A flat look's window (pause menu, containers): the shade at 90 %, no border. */
	val flatFrame: Int = Theme.argb(FLAT_BUTTON, menu.shade())

	/**
	 * The rule under a window's title: Cryptlight's solid line halfway from the border to the raised surface, Orbit's dotted
	 * one a little towards the muted text (so its dots read), Vigil's a hairline in the border; Competitive has none (0).
	 */
	val rule: Int = when (family) {
		ScreenFamily.CRYPT -> opaque(Theme.mix(menu.border(), menu.raised(), 0.5f))
		ScreenFamily.SPACE -> opaque(Theme.mix(menu.border(), menu.textMuted(), 0.4f))
		ScreenFamily.FLAT -> menu.border()
		ScreenFamily.PANORAMA -> 0
	}

	/**
	 * A container's frame, opaque so the crosshair, the chat and the world never show through what is read slot by slot: the
	 * raised surface in the slab looks, the shade in the flat ones.
	 */
	val containerFrame: Int = opaque(if (family.slabs) menu.raised() else menu.shade())

	/** Whether the rule is dotted: Orbit's orbit. */
	val ruleDotted: Boolean = family == ScreenFamily.SPACE

	/**
	 * A container's slot cell: in the slab looks the raised surface pushed 45 % to black, so the frame shows round it; in the
	 * flat looks the white plate at 7 %, as black cells on the black frame would vanish.
	 */
	val cell: Int = if (family.slabs) opaque(Theme.mix(menu.raised(), BLACK, CELL_DARK)) else Theme.argb(FLAT_PLATE, WHITE)

	/**
	 * A cell that is off (the anvil's name box with nothing to rename, an enchanting row that can't be taken): halfway from the
	 * cell back to the frame, so it sinks without vanishing. Flat looks: the white plate at half its strength.
	 */
	val cellOff: Int = if (family.slabs) opaque(Theme.mix(containerFrame, cell, 0.5f)) else Theme.argb(FLAT_PLATE / 2, WHITE)

	/** The villager's XP bar: the XP a trade would add, the accent lightened toward the text so it reads as "more of it". */
	val xpGain: Int = opaque(Theme.mix(menu.accent(), menu.textPrimary(), 0.5f))

	/** The 1 px frame round a hovered plate (an enchanting row): `borderHover` in the slab looks, as on buttons; flat: as theirs. */
	val plateHoverFrame: Int = if (family.slabs) menu.borderHover() else flatHoverFrame

	/** A selected plate (the stonecutter's chosen recipe): the accent's wash over the cell, under its 1 px accent frame. */
	val selectedWash: Int = Theme.argb(SELECTED_WASH, menu.accent())

	/**
	 * A list's well on the screens the title leads to, in place of the game's dark list texture: the inset at
	 * 72 % in the slab looks, so the backdrop is only just there behind the rows; the flat looks' faint white plate.
	 */
	val listWell: Int = if (family.slabs) Theme.argb(LIST_WELL, menu.inset()) else cellOff

	/** A list row under the mouse: the one wash, as a hovered button's (flat looks: theirs). */
	val rowHover: Int = if (family.slabs) menu.hover() else flatHoverWash

	/** The rule at a list's top and bottom edge: the window's rule; Competitive (none) never themes lists. */
	val listRule: Int = if (rule != 0) rule else menu.border()

	/** A label the game draws in its default grey ("Inventory"): secondary text. */
	val label: Int = menu.textSecondary()

	/**
	 * The two cuts of an engraved motif in a window: in the slab looks the raised surface pushed towards the shade, 30 %
	 * for the shallow cut and 60 % for the deep one (a darker tone of the same colour, like a mark cut into stone); on the flat
	 * looks' black, where darker can't be seen, white at 4 % and 11 % (a mark scratched into dark metal). Competitive has none.
	 */
	val engraveShallow: Int = if (family.slabs) Theme.mix(menu.raised(), menu.shade(), ENGRAVE_SHALLOW) else Theme.argb(ENGRAVE_FLAT_SHALLOW, WHITE)
	val engraveDeep: Int = if (family.slabs) Theme.mix(menu.raised(), menu.shade(), ENGRAVE_DEEP) else Theme.argb(ENGRAVE_FLAT_DEEP, WHITE)

	/**
	 * The field of marks over the backdrop of the screens the title leads to (docs/DESIGN.md "Themed screens", "The field"):
	 * about the strength of the title's constellation lines, so it reads as texture first. Cryptlight's are cut into the
	 * bricks in the shade (45 % and 85 %); Orbit's ink, where darker can't be seen, is engraved in its text colour (8 % and
	 * 18 %, a star chart's faint lines); Vigil's black in white (5 % and 12 %). Competitive has none.
	 */
	val fieldShallow: Int = when (family) {
		ScreenFamily.CRYPT -> Theme.argb(FIELD_CRYPT_SHALLOW, menu.shade())
		ScreenFamily.SPACE -> Theme.argb(FIELD_SPACE_SHALLOW, menu.textPrimary())
		else -> Theme.argb(FIELD_FLAT_SHALLOW, WHITE)
	}
	val fieldDeep: Int = when (family) {
		ScreenFamily.CRYPT -> Theme.argb(FIELD_CRYPT_DEEP, menu.shade())
		ScreenFamily.SPACE -> Theme.argb(FIELD_SPACE_DEEP, menu.textPrimary())
		else -> Theme.argb(FIELD_FLAT_DEEP, WHITE)
	}

	/**
	 * The field inside a list's well, drawn over it beside the rows: fainter than on the open backdrop (Cryptlight's shade at
	 * 35 % and 65 % over the dark well, Orbit's text colour at 5 % and 12 %); on Vigil's faint plate the field's own, halved.
	 */
	val fieldInWellShallow: Int = when (family) {
		ScreenFamily.CRYPT -> Theme.argb(WELL_CRYPT_SHALLOW, menu.shade())
		ScreenFamily.SPACE -> Theme.argb(WELL_SPACE_SHALLOW, menu.textPrimary())
		else -> Theme.fade(fieldShallow, WELL_FLAT)
	}
	val fieldInWellDeep: Int = when (family) {
		ScreenFamily.CRYPT -> Theme.argb(WELL_CRYPT_DEEP, menu.shade())
		ScreenFamily.SPACE -> Theme.argb(WELL_SPACE_DEEP, menu.textPrimary())
		else -> Theme.fade(fieldDeep, WELL_FLAT)
	}

	/**
	 * The field on a window's face (the pause menu's), round its motif and fainter than it: the slab looks' raised surface 15 %
	 * and 32 % towards the shade, the flat looks' white at 3 % and 7 %.
	 */
	val faceShallow: Int = if (family.slabs) Theme.mix(menu.raised(), menu.shade(), FACE_SHALLOW) else Theme.argb(FACE_FLAT_SHALLOW, WHITE)
	val faceDeep: Int = if (family.slabs) Theme.mix(menu.raised(), menu.shade(), FACE_DEEP) else Theme.argb(FACE_FLAT_DEEP, WHITE)

	/**
	 * The featured motif of each screen the title leads to, the one anchor in the field: the field's cuts made stronger
	 * (Cryptlight's shade at 60 % and in full, Orbit's text colour at 13 % and 30 %, Vigil's white at 7 % and 18 %).
	 */
	val backdropShallow: Int = when (family) {
		ScreenFamily.CRYPT -> Theme.argb(BACKDROP_CRYPT_SHALLOW, menu.shade())
		ScreenFamily.SPACE -> Theme.argb(BACKDROP_SPACE_SHALLOW, menu.textPrimary())
		else -> Theme.argb(BACKDROP_FLAT_SHALLOW, WHITE)
	}
	val backdropDeep: Int = when (family) {
		ScreenFamily.CRYPT -> Theme.argb(BACKDROP_CRYPT_DEEP, menu.shade())
		ScreenFamily.SPACE -> Theme.argb(BACKDROP_SPACE_DEEP, menu.textPrimary())
		else -> Theme.argb(BACKDROP_FLAT_DEEP, WHITE)
	}

	/** The pause menu's motif: the title's moon (Orbit), a crescent over a crypt's door (Cryptlight), Vigil's eye; none in Competitive. */
	val pauseMotif: Engraving? = when (family) {
		ScreenFamily.SPACE -> Engravings.ORBIT_MOON
		ScreenFamily.CRYPT -> Engravings.CRYPT_MOON
		ScreenFamily.FLAT -> Engravings.VIGIL_EYE
		ScreenFamily.PANORAMA -> null
	}

	/** A window's title: Vigil's in the accent, the others in primary text. */
	val windowTitle: Int = if (family == ScreenFamily.FLAT) menu.accent() else menu.textPrimary()

	companion object {
		private const val WHITE = 0xFFFFFF
		private const val BLACK = 0xFF000000.toInt()
		private const val CELL_DARK = 0.45f
		private const val BRICKS_DARK = 0.84f
		private const val FLAT_BUTTON = 0.9f
		private const val FLAT_PLATE = 0.07f
		private const val SELECTED_WASH = 0.25f
		private const val LIST_WELL = 0.72f
		private const val ENGRAVE_SHALLOW = 0.30f
		private const val ENGRAVE_DEEP = 0.60f
		private const val ENGRAVE_FLAT_SHALLOW = 0.04f
		private const val ENGRAVE_FLAT_DEEP = 0.11f
		private const val FIELD_CRYPT_SHALLOW = 0.45f
		private const val FIELD_CRYPT_DEEP = 0.85f
		private const val FIELD_SPACE_SHALLOW = 0.08f
		private const val FIELD_SPACE_DEEP = 0.18f
		private const val FIELD_FLAT_SHALLOW = 0.05f
		private const val FIELD_FLAT_DEEP = 0.12f
		private const val WELL_CRYPT_SHALLOW = 0.35f
		private const val WELL_CRYPT_DEEP = 0.65f
		private const val WELL_SPACE_SHALLOW = 0.05f
		private const val WELL_SPACE_DEEP = 0.12f
		private const val WELL_FLAT = 0.5f
		private const val FACE_SHALLOW = 0.15f
		private const val FACE_DEEP = 0.32f
		private const val FACE_FLAT_SHALLOW = 0.03f
		private const val FACE_FLAT_DEEP = 0.07f
		private const val BACKDROP_CRYPT_SHALLOW = 0.60f
		private const val BACKDROP_CRYPT_DEEP = 1.0f
		private const val BACKDROP_SPACE_SHALLOW = 0.13f
		private const val BACKDROP_SPACE_DEEP = 0.30f
		private const val BACKDROP_FLAT_SHALLOW = 0.07f
		private const val BACKDROP_FLAT_DEEP = 0.18f

		private fun opaque(argb: Int): Int = argb or (0xFF shl 24)

		private var last: ScreenLook? = null

		/** The look for [family] in [menu]; the same object while neither changes. Render thread. */
		@JvmStatic
		fun of(family: ScreenFamily, menu: MenuColours): ScreenLook {
			val l = last
			if (l != null && l.family == family && l.menu === menu) return l
			return ScreenLook(family, menu).also { last = it }
		}
	}
}
