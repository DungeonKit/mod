package dev.dungeonkit.mc.screens

import dev.dungeonkit.core.screens.Filler
import dev.dungeonkit.core.screens.Glyph
import dev.dungeonkit.core.screens.Glyphs
import dev.dungeonkit.ui.Theme
import dev.dungeonkit.ui.draw.DrawGeometry
import net.minecraft.client.gui.GuiGraphicsExtractor
import net.minecraft.core.registries.BuiltInRegistries
import net.minecraft.world.inventory.Slot
import net.minecraft.world.item.ItemStack
import net.minecraft.world.item.Items

/**
 * A themed container (docs/DESIGN.md "Themed screens", "Containers"): the frame in place of the game's texture, a cell under
 * each of the menu's slots at the slot's own place, and the rule under the title. The title and labels are the game's, only
 * recoloured; items, the hovered wash and every overlay drawn on slots come after, unchanged. Filler panes ([Filler]) get no
 * cell and are not drawn. Nothing here allocates per frame: a pane's name is read once per stack.
 */
object ContainerSkin {
	/** The title's rule: on this row of the frame, from this far in on both sides (over exactly a 9-wide slot grid). */
	const val RULE_Y = 15
	const val RULE_IN = 7

	/** The game's default label grey, which alone is recoloured: a label with its own colour keeps it. */
	const val VANILLA_GREY = 0xFF404040.toInt()

	/** A cell is the slot's 16x16; the frame shows 1 px round it. */
	private const val CELL = 16

	/** The frame of [w]x[h] at [x], [y], the cells under [slots] and the title's rule. */
	@JvmStatic
	fun frame(g: GuiGraphicsExtractor, x: Int, y: Int, w: Int, h: Int, slots: List<Slot>, hideFiller: Boolean) =
		frame(g, x, y, w, h, slots, hideFiller, RULE_IN)

	/**
	 * The player's inventory: the frame and cells, the title's rule under "Crafting" only (the armour and the player stand
	 * left of it), the player's plate where the game has its black box, and the crafting arrow. The player is drawn after, by
	 * the game, on the plate.
	 */
	@JvmStatic
	fun inventory(g: GuiGraphicsExtractor, x: Int, y: Int, w: Int, h: Int, slots: List<Slot>) {
		frame(g, x, y, w, h, slots, false, INV_RULE_FROM)
		val look = ScreenSkin.look()
		g.fill(x + PLATE_X0, y + PLATE_Y0, x + PLATE_X1, y + PLATE_Y1, look.cell)
		val c = look.menu.textMuted()
		for (r in ARROW_HEAD.indices) {
			val ay = y + ARROW_Y + r
			g.fill(x + ARROW_HEAD_X, ay, x + ARROW_HEAD_X + ARROW_HEAD[r], ay + 1, c)
		}
		g.fill(x + ARROW_X, y + ARROW_SHAFT_Y, x + ARROW_HEAD_X, y + ARROW_SHAFT_Y + 3, c)
	}

	/**
	 * A machine (docs/DESIGN.md "Themed screens", "Machines"): the frame and cells with no rule under the title (the machine
	 * starts right under it), a bigger cell under the result slot [result] (-1 for none) as the game has, and the machine's
	 * shapes: line art in muted text, channels in the cell colour. What is lit or done comes after ([progress]).
	 */
	@JvmStatic
	fun machine(g: GuiGraphicsExtractor, x: Int, y: Int, w: Int, h: Int, slots: List<Slot>, kind: Machine) {
		// The result's own 16x16 cell is left out: in the flat looks cells are translucent and two would stack into a box in a box.
		frame(g, x, y, w, h, slots, false, NO_RULE, kind.result, kind)
		val look = ScreenSkin.look()
		if (kind.result in slots.indices) {
			val r = slots[kind.result]
			g.fill(x + r.x - RESULT_PAD, y + r.y - RESULT_PAD, x + r.x + CELL + RESULT_PAD, y + r.y + CELL + RESULT_PAD, look.cell)
		}
		val muted = look.menu.textMuted()
		for (glyph in kind.lines) draw(g, x, y, glyph, muted)
		kind.channels?.let { draw(g, x, y, it, look.cell) }
	}

	/**
	 * The machines drawn in the theme, with the slot index of their result (-1 for none), their shapes, and the boxes under
	 * their cells (x0, y0, x1, y1 each, x1 and y1 past the box): [wells] sunk ([ScreenLook.cellOff]), [tracks] in the cell colour.
	 */
	enum class Machine(val result: Int, val lines: Array<Glyph>, val channels: Glyph?, val wells: IntArray = NONE,
			val tracks: IntArray = NONE) {
		CRAFTING(0, arrayOf(Glyphs.CRAFTING_ARROW), null),
		FURNACE(2, arrayOf(Glyphs.FURNACE_FLAME, Glyphs.FURNACE_ARROW), null),
		BREWING(-1, arrayOf(Glyphs.BREWING_COIL, Glyphs.BREWING_BUBBLES, Glyphs.BREWING_ARROW), Glyphs.BREWING_CHANNELS),
		/** The result is a plain cell; the name box and the error are drawn where the game asks ([nameBox], [anvilError]). */
		ANVIL(-1, arrayOf(Glyphs.ANVIL_HAMMER, Glyphs.ANVIL_PLUS, Glyphs.ANVIL_ARROW), null),
		/** Two cells and the book (the game's); the three rows are drawn where the game asks ([enchantRow]). */
		ENCHANTING(-1, emptyArray(), null),
		/** Template, base and addition cells, the arrow, a plain result cell; the armour stand is the game's ([smithingError]). */
		SMITHING(-1, arrayOf(Glyphs.SMITHING_HAMMER, Glyphs.SMITHING_ARROW), null),
		/** The trade part: two cost cells, the arrow, the result's big cell. The list and its track are [merchant]'s. */
		VILLAGER(2, arrayOf(Glyphs.VILLAGER_ARROW), null),
		/**
		 * The stone sunk behind its two cells, as three plates the frame parts: left leg, body, right leg (the game's outline
		 * boxes: legs x 30–40 and 73–83, y 25–70; body x 40–73, y 15–59). The arrow; a plain result cell; the error is [grindstoneError].
		 */
		GRINDSTONE(-1, arrayOf(Glyphs.GRINDSTONE_ARROW), null,
			wells = intArrayOf(30, 25, 40, 71, 41, 15, 73, 60, 74, 25, 84, 71)),
		/**
		 * The input cell, the result's big cell; the recipe list's well (the game's dark box with its rim, 66x56 at 51, 14) sunk
		 * and its scroll track (14x56 at 118, 14) in the cell colour, a 1 px gap of frame between. The recipe buttons and the
		 * scroller come after ([recipe], [scroller]).
		 */
		STONECUTTER(1, emptyArray(), null, wells = intArrayOf(51, 14, 117, 70), tracks = intArrayOf(118, 14, 132, 70)),
	}

	/**
	 * A button of a recipe list (the stonecutter's), where the game would blit its sprite [sprite] (its path) at [x], [y],
	 * [w]x[h]: a plate in the cell colour, 1 px short at the right and the bottom so the well parts the buttons as the frame
	 * parts cells; under the mouse the one wash and a 1 px frame (as [enchantRow]); the selected one the accent's wash and a
	 * 1 px frame in the accent (docs/DESIGN.md "Identity": the accent means on). False for a sprite that isn't one ([scroller]'s, a pack's own).
	 */
	@JvmStatic
	fun recipe(g: GuiGraphicsExtractor, sprite: String, x: Int, y: Int, w: Int, h: Int): Boolean {
		val look = ScreenSkin.look()
		val right = x + w - 1
		val bottom = y + h - 1
		when {
			sprite.endsWith("_selected") -> {
				g.fill(x, y, right, bottom, look.cell)
				g.fill(x, y, right, bottom, look.selectedWash)
				outline(g, x, y, right, bottom, look.menu.accent())
			}
			sprite.endsWith("_highlighted") -> {
				g.fill(x, y, right, bottom, look.cell)
				g.fill(x, y, right, bottom, look.menu.hover())
				outline(g, x, y, right, bottom, look.plateHoverFrame)
			}
			sprite.endsWith("/recipe") -> g.fill(x, y, right, bottom, look.cell)
			else -> return false
		}
		return true
	}

	/**
	 * A list's scroller (the stonecutter's), where the game would blit [sprite] at [x], [y], [w]x[h]: a thumb in muted text, as
	 * the villager's; sunk ([ScreenLook.cellOff]) when the list doesn't scroll. False for another sprite.
	 */
	@JvmStatic
	fun scroller(g: GuiGraphicsExtractor, sprite: String, x: Int, y: Int, w: Int, h: Int): Boolean {
		val look = ScreenSkin.look()
		when {
			sprite.endsWith("/scroller") -> g.fill(x, y, x + w, y + h, look.menu.textMuted())
			sprite.endsWith("/scroller_disabled") -> g.fill(x, y, x + w, y + h, look.cellOff)
			else -> return false
		}
		return true
	}

	/** The grindstone can't make anything of what is in its slots: as the anvil's error, at the grindstone's own place. */
	@JvmStatic
	fun grindstoneError(g: GuiGraphicsExtractor, x: Int, y: Int) =
		crossedOut(g, x, y, GRINDSTONE_ERROR_X, GRINDSTONE_ERROR_Y, Glyphs.GRINDSTONE_ERROR_ARROW, Glyphs.GRINDSTONE_ERROR_CROSS)

	/** The grindstone's error sprite's box: 28x21 at (92, 31). */
	private const val GRINDSTONE_ERROR_X = 92
	private const val GRINDSTONE_ERROR_Y = 31

	/** A 1 px frame just inside x0..x1, y0..y1 (x1 and y1 past it). */
	private fun outline(g: GuiGraphicsExtractor, x0: Int, y0: Int, x1: Int, y1: Int, colour: Int) {
		g.fill(x0, y0, x1, y0 + 1, colour)
		g.fill(x0, y1 - 1, x1, y1, colour)
		g.fill(x0, y0 + 1, x0 + 1, y1 - 1, colour)
		g.fill(x1 - 1, y0 + 1, x1, y1 - 1, colour)
	}

	/**
	 * The villager (docs/DESIGN.md "Themed screens", "Villager"): the frame, the trade part as a machine, and on the left the
	 * trade list's well, sunk ([ScreenLook.cellOff]) where no trade button covers it, and its scroll track in the cell colour,
	 * the frame showing 1 px between them as between cells. The buttons, the scroller and the XP bar come after.
	 */
	@JvmStatic
	fun merchant(g: GuiGraphicsExtractor, x: Int, y: Int, w: Int, h: Int, slots: List<Slot>) {
		machine(g, x, y, w, h, slots, Machine.VILLAGER)
		val look = ScreenSkin.look()
		g.fill(x + LIST_X0, y + LIST_Y0, x + LIST_X1, y + LIST_Y1, look.cellOff)
		g.fill(x + TRACK_X0, y + LIST_Y0, x + TRACK_X1, y + LIST_Y1, look.cell)
	}

	/** The trade list's well and scroll track in the villager's texture: x 5 to 92 and 94 to 99, y 18 to 157. */
	private const val LIST_X0 = 5
	private const val LIST_X1 = 93
	private const val TRACK_X0 = 94
	private const val TRACK_X1 = 100
	private const val LIST_Y0 = 18
	private const val LIST_Y1 = 158

	/** The XP bar: 102x5 at (136, 16) in the villager; its sprites have a 1 px dark rim, the fill is the 100x3 inside. */
	private const val XP_X = 136
	private const val XP_W = 102

	/**
	 * A villager sprite the game asks for at [sx], [sy] ([w]x[h]; the container at [x], [y]), drawn in the theme. Returns false
	 * for one we leave to the game (the discount's strikethrough: red and dark grey, no texture grey; a pack's own).
	 * - scroller: a thumb in muted text; disabled (the list doesn't scroll): sunk, as the well.
	 * - a trade button's arrow in muted text; out of stock: what its sprite leaves of the arrow, the cross in the danger colour.
	 * - out of stock over the trade part's arrow: as the anvil's error.
	 * - the XP bar: its track in the cell colour.
	 */
	@JvmStatic
	fun merchantSprite(g: GuiGraphicsExtractor, x: Int, y: Int, sprite: String, sx: Int, sy: Int, w: Int, h: Int): Boolean {
		val look = ScreenSkin.look()
		when {
			sprite.endsWith("villager/scroller") -> g.fill(sx, sy, sx + w, sy + h, look.menu.textMuted())
			sprite.endsWith("villager/scroller_disabled") -> g.fill(sx, sy, sx + w, sy + h, look.cellOff)
			sprite.endsWith("villager/trade_arrow") -> draw(g, sx, sy, Glyphs.TRADE_ARROW, look.menu.textMuted())
			sprite.endsWith("villager/trade_arrow_out_of_stock") -> {
				draw(g, sx, sy, Glyphs.TRADE_OUT_ARROW, look.menu.textMuted())
				draw(g, sx, sy, Glyphs.TRADE_OUT_CROSS, Theme.danger(ScreenSkin.colourblind()))
			}
			sprite.endsWith("villager/out_of_stock") -> crossedOut(g, x, y, OUT_X, OUT_Y, Glyphs.VILLAGER_OUT_ARROW, Glyphs.VILLAGER_OUT_CROSS)
			sprite.endsWith("villager/experience_bar_background") -> g.fill(sx, sy, sx + w, sy + h, look.cell)
			else -> return false
		}
		return true
	}

	/** The villager's out of stock sprite's box: 28x21 at (182, 35), as the anvil's error. */
	private const val OUT_X = 182
	private const val OUT_Y = 35

	/**
	 * The part [w]x[h] at [sx], [sy] of the villager's XP bar the game fills with [sprite] (container at [x], [y]): the XP
	 * the villager has in the accent (docs/DESIGN.md "Identity": progress), the XP the selected trade would add in [ScreenLook.xpGain]. Only the
	 * bar's inside, as the game's sprites keep their rim. False for another sprite.
	 */
	@JvmStatic
	fun merchantXp(g: GuiGraphicsExtractor, x: Int, y: Int, sprite: String, sx: Int, sy: Int, w: Int, h: Int): Boolean {
		val look = ScreenSkin.look()
		val colour = when {
			sprite.endsWith("villager/experience_bar_current") -> look.menu.accent()
			sprite.endsWith("villager/experience_bar_result") -> look.xpGain
			else -> return false
		}
		val x0 = maxOf(sx, x + XP_X + 1)
		val x1 = minOf(sx + w, x + XP_X + XP_W - 1)
		if (x1 > x0) g.fill(x0, sy + 1, x1, sy + h - 1, colour)
		return true
	}

	/**
	 * The anvil's name box, where the game would blit its text field sprite ([x], [y], [w]x[h]): a cell-coloured inset the
	 * game's white text stands on, sunk ([ScreenLook.cellOff]) while there is nothing to rename. No border: the cells have none.
	 */
	@JvmStatic
	fun nameBox(g: GuiGraphicsExtractor, x: Int, y: Int, w: Int, h: Int, enabled: Boolean) {
		val look = ScreenSkin.look()
		g.fill(x, y, x + w, y + h, if (enabled) look.cell else look.cellOff)
	}

	/**
	 * The anvil can't make what is in its slots: in place of the game's error sprite (container at [x], [y]), the arrow's part
	 * the sprite leaves in muted text and the cross in the danger colour (its colourblind swap when that is on). The sprite's
	 * box is cleared to the frame first, as the sprite's own grey does over the arrow.
	 */
	@JvmStatic
	fun anvilError(g: GuiGraphicsExtractor, x: Int, y: Int) =
		crossedOut(g, x, y, ERROR_X, ERROR_Y, Glyphs.ANVIL_ERROR_ARROW, Glyphs.ANVIL_ERROR_CROSS)

	/** The smithing table can't make what is in its slots: as the anvil's error, at the smithing table's own place. */
	@JvmStatic
	fun smithingError(g: GuiGraphicsExtractor, x: Int, y: Int) =
		crossedOut(g, x, y, SMITHING_ERROR_X, SMITHING_ERROR_Y, Glyphs.SMITHING_ERROR_ARROW, Glyphs.SMITHING_ERROR_CROSS)

	/** The smithing error sprite's box: 28x21 at (65, 46). */
	private const val SMITHING_ERROR_X = 65
	private const val SMITHING_ERROR_Y = 46

	/** A 28x21 "can't" sprite at [bx], [by] in the container: its box cleared to the frame, [left] in muted, [cross] in danger. */
	private fun crossedOut(g: GuiGraphicsExtractor, x: Int, y: Int, bx: Int, by: Int, left: Glyph, cross: Glyph) {
		val look = ScreenSkin.look()
		g.fill(x + bx, y + by, x + bx + CROSSED_W, y + by + CROSSED_H, look.containerFrame)
		draw(g, x, y, left, look.menu.textMuted())
		draw(g, x, y, cross, Theme.danger(ScreenSkin.colourblind()))
	}

	/** The error sprite's box in the anvil: 28x21 at (99, 45). */
	private const val ERROR_X = 99
	private const val ERROR_Y = 45
	private const val CROSSED_W = 28
	private const val CROSSED_H = 21

	/**
	 * One of the enchanting table's three rows, where the game would blit its row sprite [sprite] (its path) at [x], [y],
	 * [w]x[h]: a plate in the cell colour, 1 px short at the bottom so the frame parts the rows as it parts cells; sunk
	 * ([ScreenLook.cellOff]) when it can't be taken; under the mouse the one wash and a 1 px frame, as a button's hover.
	 * Returns false for a sprite that isn't a row (the level numbers, which the game draws).
	 */
	@JvmStatic
	fun enchantRow(g: GuiGraphicsExtractor, sprite: String, x: Int, y: Int, w: Int, h: Int): Boolean {
		val look = ScreenSkin.look()
		val bottom = y + h - 1
		when {
			sprite.endsWith("enchantment_slot_disabled") -> g.fill(x, y, x + w, bottom, look.cellOff)
			sprite.endsWith("enchantment_slot_highlighted") -> {
				g.fill(x, y, x + w, bottom, look.cell)
				g.fill(x, y, x + w, bottom, look.menu.hover())
				outline(g, x, y, x + w, bottom, look.plateHoverFrame)
			}
			sprite.endsWith("enchantment_slot") -> g.fill(x, y, x + w, bottom, look.cell)
			else -> return false
		}
		return true
	}

	/** The game's colours for a row's runes and cost that would sink into a dark plate. */
	private const val RUNES = 0xFF685E4A.toInt()
	private const val RUNES_OFF = 0xFF342F25.toInt()
	private const val COST_OFF = 0xFF407F10.toInt()

	/**
	 * A colour the enchanting table draws a row's text in, in the theme: the runes in secondary text, runes and a cost that
	 * can't be taken in muted text. The hovered row's pale yellow and an affordable cost's green are the game's and stay.
	 */
	@JvmStatic
	fun enchantText(vanilla: Int): Int = when (vanilla) {
		RUNES -> ScreenSkin.look().menu.textSecondary()
		RUNES_OFF, COST_OFF -> ScreenSkin.look().menu.textMuted()
		else -> vanilla
	}

	/**
	 * The game asks for a machine's progress sprite [sprite] (its path), the part [w]x[h] at [sx], [sy] on screen: the lit flame,
	 * a progress arrow or the bubbles. Their textures carry the game's light grey round the shape, so on a themed machine the
	 * shape is drawn here instead, over exactly that part, in the accent (docs/DESIGN.md "Identity": the accent means on and progress). Returns
	 * false for a sprite we don't draw (the brewing stand's fuel bar, a pack's own), which the game then draws.
	 */
	@JvmStatic
	fun progress(g: GuiGraphicsExtractor, x: Int, y: Int, sprite: String, sx: Int, sy: Int, w: Int, h: Int): Boolean {
		val glyph = when {
			sprite.endsWith("lit_progress") -> Glyphs.FURNACE_FLAME
			sprite.endsWith("burn_progress") -> Glyphs.FURNACE_ARROW
			sprite.endsWith("brew_progress") -> Glyphs.BREWING_ARROW
			sprite.endsWith("bubbles") -> Glyphs.BREWING_BUBBLES
			else -> return false
		}
		val colour = ScreenSkin.look().menu.accent()
		for (i in 0 until glyph.size) {
			val gy = y + glyph.y(i)
			if (gy < sy || gy >= sy + h) continue
			val x0 = maxOf(x + glyph.x(i), sx)
			val x1 = minOf(x + glyph.x(i) + glyph.length(i), sx + w)
			if (x1 > x0) g.fill(x0, gy, x1, gy + 1, colour)
		}
		return true
	}

	/** The game's result box is 24x24 round the 16x16 slot. */
	private const val RESULT_PAD = 4

	/** A frame with no title rule. */
	private const val NO_RULE = -1

	private val NONE = IntArray(0)

	private fun draw(g: GuiGraphicsExtractor, x: Int, y: Int, glyph: Glyph, colour: Int) {
		for (i in 0 until glyph.size) {
			val gx = x + glyph.x(i)
			val gy = y + glyph.y(i)
			g.fill(gx, gy, gx + glyph.length(i), gy + 1, colour)
		}
	}

	/** The inventory's title ("Crafting") starts at x 97: its rule runs from there to the grid's right edge. */
	private const val INV_RULE_FROM = 97

	/** The game's black box behind the player, as in its texture: x 26 to 75, y 8 to 78 (the player is clipped to it). */
	private const val PLATE_X0 = 26
	private const val PLATE_Y0 = 8
	private const val PLATE_X1 = 75
	private const val PLATE_Y1 = 78

	/** The crafting arrow at 1x, row by row as in the game's texture: a 3 px shaft from x 135 and a head from x 144, y 29 to 41. */
	private const val ARROW_X = 135
	private const val ARROW_HEAD_X = 144
	private const val ARROW_Y = 29
	private const val ARROW_SHAFT_Y = 34
	private val ARROW_HEAD = intArrayOf(1, 2, 3, 4, 5, 6, 7, 6, 5, 4, 3, 2, 1)

	private fun frame(g: GuiGraphicsExtractor, x: Int, y: Int, w: Int, h: Int, slots: List<Slot>, hideFiller: Boolean, ruleFrom: Int,
			skip: Int = -1, kind: Machine? = null) {
		val look = ScreenSkin.look()
		val m = look.menu
		val s = TitleSkin.sink(g)
		if (look.family.slabs) TitleSkin.windowSlab(s, x, y, w, h, look.containerFrame)
		else g.fill(x, y, x + w, y + h, look.containerFrame)
		if (ruleFrom != NO_RULE) DrawGeometry.rule(s, x + ruleFrom, x + w - RULE_IN, y + RULE_Y, look.rule, look.ruleDotted)
		kind?.let {
			boxes(g, x, y, it.wells, look.cellOff)
			boxes(g, x, y, it.tracks, look.cell)
		}
		for (i in slots.indices) {
			val slot = slots[i]
			if (i == skip || !slot.isActive || (hideFiller && isFiller(slot))) continue
			g.fill(x + slot.x, y + slot.y, x + slot.x + CELL, y + slot.y + CELL, look.cell)
		}
	}

	private fun boxes(g: GuiGraphicsExtractor, x: Int, y: Int, b: IntArray, colour: Int) {
		for (i in 0 until b.size step 4) g.fill(x + b[i], y + b[i + 1], x + b[i + 2], y + b[i + 3], colour)
	}

	/** A label's colour: the game's default grey becomes [themed], any other stays. */
	@JvmStatic
	fun label(vanilla: Int, themed: Int): Int = if (vanilla == VANILLA_GREY) themed else vanilla

	/** The title's colour in the theme. */
	@JvmStatic
	fun titleColour(): Int = ScreenSkin.look().windowTitle

	/** "Inventory" and the other default-grey labels in the theme. */
	@JvmStatic
	fun labelColour(): Int = ScreenSkin.look().label

	/** The last stack seen per slot index, and whether it was filler: the name is read only when the stack changes. */
	private val seen = arrayOfNulls<ItemStack>(SLOTS)
	private val filler = BooleanArray(SLOTS)
	private const val SLOTS = 128

	/** Whether [slot] holds one of Hypixel's filler panes. */
	@JvmStatic
	fun isFiller(slot: Slot?): Boolean {
		if (slot == null) return false
		val stack = slot.item
		if (!stack.`is`(Items.STAINED_GLASS_PANE.black()) && !stack.`is`(Items.STAINED_GLASS_PANE.gray())) return false
		val i = slot.index
		if (i !in 0 until SLOTS) return read(stack)
		if (seen[i] !== stack) {
			seen[i] = stack
			filler[i] = read(stack)
		}
		return filler[i]
	}

	private fun read(stack: ItemStack): Boolean =
		Filler.isFiller(BuiltInRegistries.ITEM.getKey(stack.item).toString(), stack.hoverName.string)
}
