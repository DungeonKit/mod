package dev.dungeonkit.core.run

import dev.dungeonkit.core.dungeon.DungeonState
import dev.dungeonkit.core.dungeon.RunPhase
import dev.dungeonkit.core.model.Floor
import dev.dungeonkit.core.splits.SplitMillis
import dev.dungeonkit.core.splits.SplitTimes

/**
 * What the lobby says: a title with the times ("F7 last 6:12, best 5:41") and, under it, where that last run lost most or
 * that it failed. Each line fits the 128 px a toast has at GUI scale 4 (docs/DESIGN.md "Toast"), so times are in whole seconds.
 */
data class Briefing(val title: String, val body: String?)

/**
 * "Lobby briefing": once per lobby, as soon as its floor is known, the floor's best time and how the last run on that
 * floor went this session. Nothing on a floor that was never finished and not played this session. The last runs are
 * kept for the session only: the run log has no "most lost" split, and an old run says little about today.
 * Client thread only.
 *
 * @param bestEnd a floor's best End time in milliseconds, [SplitTimes.UNKNOWN] when there is none
 */
class LobbyBriefing(private val bestEnd: (Floor) -> Long) {
	private val last = HashMap<Floor, FinishedRun>()

	/** This lobby was briefed already; cleared once the run starts or the player leaves. */
	private var briefed = false

	/** Each run that reached its score screen (again with a score that came later: it replaces the first). */
	fun ended(run: FinishedRun) {
		run.floor().orElse(null)?.let { last[it] = run }
	}

	/** Every state the tracker publishes; the briefing the first time a lobby's floor is known, else `null`. */
	fun onState(s: DungeonState?): Briefing? {
		if (s?.phase() != RunPhase.LOBBY) {
			briefed = false
			return null
		}
		if (briefed) return null
		val floor = s.floor().orElse(null) ?: return null
		briefed = true
		return of(floor, bestEnd(floor), last[floor])
	}

	companion object {
		/** The briefing for [floor]; `null` with neither a best nor a run this session. */
		@JvmStatic
		fun of(floor: Floor, best: Long, last: FinishedRun?): Briefing? {
			if (best == SplitTimes.UNKNOWN && last == null) return null
			val lastTime = last?.takeIf { it.won() }?.time()?.takeIf { it.isPresent }?.asLong
			val times = listOfNotNull(lastTime?.let { "last " + seconds(it) },
				best.takeIf { it != SplitTimes.UNKNOWN }?.let { "best " + seconds(it) })
			val title = floor.code() + " " + times.ifEmpty { listOf("no best yet") }.joinToString(", ")
			val body = when {
				last == null -> null
				!last.won() -> "Last run failed"
				// The words of /dk last ("Most time lost"), short enough for the toast.
				else -> last.loss().map { "Most lost: " + it.split().label() }.orElse(null)
			}
			return Briefing(title, body)
		}

		/** `6:12`, never a tenth: the lobby wants the gist, and the line has to fit. */
		private fun seconds(millis: Long): String = SplitMillis.text(millis - millis % 1000)
	}
}
