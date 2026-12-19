package dev.dungeonkit.core.boss

/**
 * The gates of Goldor's phase (floor 7), read from the gate itself: one block of each stands while the gate does. Positions and
 * blocks from NoammAddons (`DungeonUtils.p3Gates`, `GateHighlight.kt`, CC0): sections 1 to 3 have a gate, the fourth none.
 *
 * An unloaded chunk reads as air on the client, so only a loaded one may say [Reading.GONE].
 */
object GoldorGates {
	/** What one look at a gate's block says. */
	enum class Reading {
		/** Cracked or infested stone bricks: the gate stands. */
		STANDING,
		/** Something else, in a loaded chunk: the gate fell. */
		GONE,
		/** The chunk isn't loaded, so the block says nothing. */
		UNKNOWN
	}

	/** A block position. */
	data class Spot(@JvmField val x: Int, @JvmField val y: Int, @JvmField val z: Int)

	/**
	 * The space a gate fills, in world coordinates: a box from ([minX], [minY], [minZ]) to ([maxX], [maxY], [maxZ]), each min
	 * no larger than its max.
	 */
	data class Box(
		@JvmField val minX: Int, @JvmField val minY: Int, @JvmField val minZ: Int,
		@JvmField val maxX: Int, @JvmField val maxY: Int, @JvmField val maxZ: Int
	) {
		companion object {
			/** The box between two corners in any order. */
			@JvmStatic
			fun between(x1: Int, y1: Int, z1: Int, x2: Int, y2: Int, z2: Int) =
				Box(minOf(x1, x2), minOf(y1, y2), minOf(z1, z2), maxOf(x1, x2), maxOf(y1, y2), maxOf(z1, z2))
		}
	}

	/** Blocks a standing gate is made of, as registry paths. */
	private val GATE_BLOCKS = setOf("cracked_stone_bricks", "infested_stone_bricks")

	private val SPOTS = listOf(Spot(103, 134, 123), Spot(17, 134, 135), Spot(5, 134, 49))

	/** The gates' boxes, sections 1 to 3 (NoammAddons `DungeonUtils.p3Gates`, CC0; its third has its corners swapped). */
	private val BOXES = listOf(
		Box.between(95, 114, 122, 106, 134, 124),
		Box.between(18, 114, 127, 19, 134, 138),
		Box.between(14, 114, 51, 1, 134, 49)
	)

	/** The box of section [section]'s gate, to outline it; null for a section without a gate (4, or unknown). */
	@JvmStatic
	fun box(section: Int): Box? = BOXES.getOrNull(section - 1)

	/** The block that tells whether section [section]'s gate stands; null for a section without a gate (4, or unknown). */
	@JvmStatic
	fun spot(section: Int): Spot? = SPOTS.getOrNull(section - 1)

	/** What block [blockId] (a registry path, "cracked_stone_bricks") says, read in a chunk that is [loaded] or not. */
	@JvmStatic
	fun read(blockId: String, loaded: Boolean): Reading = when {
		!loaded -> Reading.UNKNOWN
		blockId in GATE_BLOCKS -> Reading.STANDING
		else -> Reading.GONE
	}
}
