package dev.dungeonkit.core.boss

// Ported from NoammAddons (CC0): src/main/kotlin/com/github/noamm9/features/impl/dungeon/solvers/LividSolver.kt (the wool → Livid table)

/**
 * The nine Livids of the floor 5 boss (and M5). Only one is real; the wool block in the arena's ceiling ([WOOL_X], [WOOL_Y], [WOOL_Z])
 * has its colour. Each body is a player entity named "<name> Livid".
 *
 * @property colour the wool's colour as a player says it ("Red")
 * @property wool the wool block's registry path ("red_wool")
 */
enum class Livid(val colour: String, val wool: String) {
	VENDETTA("White", "white_wool"),
	CROSSED("Magenta", "magenta_wool"),
	ARCADE("Yellow", "yellow_wool"),
	SMILE("Lime", "lime_wool"),
	DOCTOR("Gray", "gray_wool"),
	PURPLE("Purple", "purple_wool"),
	SCREAM("Blue", "blue_wool"),
	FROG("Green", "green_wool"),
	HOCKEY("Red", "red_wool");

	/** The body's player name: "Hockey Livid". */
	val bodyName: String = name.lowercase().replaceFirstChar { it.uppercaseChar() } + " Livid"

	companion object {
		/** Where the wool is, from NoammAddons. Another source has 5/108/43; not yet checked in game. */
		const val WOOL_X = 5
		const val WOOL_Y = 108
		const val WOOL_Z = 40

		private val ALL = entries

		/** The Livid of a wool block's registry path, null for anything else (air, another block, a colour no Livid has). */
		@JvmStatic
		fun byWool(path: String?): Livid? = ALL.firstOrNull { it.wool == path }

		/** The Livid of a body's player name, null for any other name. */
		@JvmStatic
		fun byBody(name: String?): Livid? = ALL.firstOrNull { it.bodyName == name }
	}
}
