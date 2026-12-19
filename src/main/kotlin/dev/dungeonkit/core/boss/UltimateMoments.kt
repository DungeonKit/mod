package dev.dungeonkit.core.boss

import dev.dungeonkit.core.dungeon.DungeonState
import dev.dungeonkit.core.dungeon.RunBoundary
import dev.dungeonkit.core.model.DungeonClass
import dev.dungeonkit.core.model.DungeonClass.ARCHER
import dev.dungeonkit.core.model.DungeonClass.BERSERK
import dev.dungeonkit.core.model.DungeonClass.HEALER
import dev.dungeonkit.core.model.DungeonClass.MAGE
import dev.dungeonkit.core.model.DungeonClass.TANK
import java.util.EnumSet

/**
 * A boss line at which a class wants its ultimate (the Healer's Wish, the Tank's Castle of Stone …), on one floor number (Master Mode
 * the same). [reason] is the alert's small line.
 */
// Lines, floors and classes ported from NoammAddons (CC0): src/main/kotlin/com/github/noamm9/features/impl/dungeon/Abilities.kt
// (ultMessages); only the moments, never its pressing of the ability.
enum class UltimateMoment(
	@get:JvmName("key") val key: String,
	@get:JvmName("floor") val floor: Int,
	@get:JvmName("line") val line: String,
	@get:JvmName("reason") val reason: String,
	private val classes: Set<DungeonClass>,
) {
	/** Chat in Abilities.kt, a subtitle in F7Titles.kt: both are read, once a run. */
	MAXOR("maxor", 7, "⚠ Maxor is enraged! ⚠", "Maxor is enraged", EnumSet.of(HEALER)),
	GOLDOR("goldor", 7, "[BOSS] Goldor: You have done it, you destroyed the factory...", "Goldor's fight starts", EnumSet.of(HEALER, TANK)),
	SADAN("sadan", 6, "[BOSS] Sadan: My giants! Unleashed!", "Sadan's giants are out", EnumSet.allOf(DungeonClass::class.java)),
	LIVID("livid", 5, "[BOSS] Livid: I respect you for making it to here, but I'll be your undoing.", "Livid's fight starts",
		EnumSet.of(HEALER, TANK));

	/** Whether [cls] wants its ultimate here. */
	fun wants(cls: DungeonClass): Boolean = cls in classes

	companion object {
		/** The moment whose line [plain] is, or `null`. */
		@JvmStatic
		fun of(plain: String): UltimateMoment? {
			val line = plain.trim()
			return entries.firstOrNull { it.line == line }
		}

		/** Every class in the order of [DungeonClass], for tests and wording. */
		@JvmStatic
		fun classesOf(m: UltimateMoment): List<DungeonClass> = listOf(HEALER, MAGE, BERSERK, ARCHER, TANK).filter(m::wants)
	}
}

/**
 * Which [UltimateMoment] a chat line or subtitle is for the player, once per run each. Says nothing without the player's own class
 * (it is never guessed), off the moment's floor, or outside a dungeon. A moment is taken whoever reads it, so a toggle switched on
 * later replays nothing; a new run ([RunBoundary.newRun]) or leaving the dungeon gives every moment back.
 */
class UltimateMoments {
	private var followed: DungeonState? = null
	private val told = EnumSet.noneOf(UltimateMoment::class.java)

	/** Every state the tracker publishes. */
	fun onState(s: DungeonState?) {
		val prev = followed
		if (s == null || !s.inDungeon()) {
			followed = null
			told.clear()
			return
		}
		if (prev != null && RunBoundary.newRun(prev, s)) told.clear()
		followed = s
	}

	/** A chat line or subtitle, without formatting: the moment, if it is one for this player and the first this run. */
	fun onLine(plain: String): UltimateMoment? {
		val s = followed ?: return null
		val m = UltimateMoment.of(plain) ?: return null
		val floor = s.floor().orElse(null) ?: return null
		val cls = s.localClass().orElse(null) ?: return null
		if (floor.number() != m.floor || !m.wants(cls) || !told.add(m)) return null
		return m
	}
}
