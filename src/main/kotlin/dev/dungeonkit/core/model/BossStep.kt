package dev.dungeonkit.core.model

/**
 * The parts of the floor 1 to 6 boss fights after the first, each started by one boss line (the same in Master Mode). Within a
 * floor they come in this order; floor 7 has its [BossPhase]s instead. The lines are from NoammAddons `RunSplits.kt` (CC0), where
 * each ends the part before it.
 *
 * @property floor the floor number whose boss says it
 * @property speaker the name in front of the line, as in [Floor.bossNames]
 * @property line what follows "[BOSS] speaker: ", whole
 * @property key stable lower_snake_case key, used in the personal-best file
 * @property label the player-facing name of the part it starts
 */
enum class BossStep(val floor: Int, val speaker: String, val line: String, val key: String, val label: String) {
	BONZO_AGAIN(1, "Bonzo", "Oh noes, you got me.. what ever will I do?!", "bonzo_again", "Bonzo again"),
	SCARF(2, "Scarf", "Those toys are not strong enough I see.", "scarf", "Scarf"),
	PROFESSOR(3, "The Professor", "Oh? You found my Guardians' one weakness?", "professor", "Professor"),
	GUARDIFESSOR(3, "The Professor", "I see. You have forced me to use my ultimate technique.", "guardifessor", "Guardifessor"),
	THORN(4, "Thorn", "Dance! Dance with my Spirit animals! And may you perish in a delightful way!", "thorn", "Thorn"),
	LIVID(5, "Livid", "I respect you for making it to here, but I'll be your undoing.", "livid", "Livid"),
	GIANTS(6, "Sadan", "ENOUGH!", "giants", "Giants"),
	SADAN(6, "Sadan", "You did it. I understand now, you have earned my respect.", "sadan", "Sadan");

	/** Whether runs on [floor] have this part (Master Mode too). */
	fun on(floor: Floor): Boolean = floor.number() == this.floor

	companion object {
		private val ALL = entries.toTypedArray()

		/** The part that [speaker]'s [line] starts on [floor], or null for every other line and floor; allocation-free. */
		@JvmStatic
		fun of(floor: Floor?, speaker: String, line: String): BossStep? {
			if (floor == null) return null
			for (s in ALL) if (s.floor == floor.number() && s.speaker == speaker && s.line == line) return s
			return null
		}
	}
}
