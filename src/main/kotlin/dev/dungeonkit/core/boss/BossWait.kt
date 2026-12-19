package dev.dungeonkit.core.boss

import dev.dungeonkit.core.parse.ChatEvent

/**
 * The waits in a boss fight that come once and whose length is known, each started by one boss line: until Livid can be hurt
 * (F5/M5), until Maxor's part starts (F7/M7) and until Goldor's does. Ticks are the server's in the sources; we count client
 * ticks, so a wait ends a little early while the server lags.
 *
 * Facts: Livid 340 ticks after his welcome (NoammAddons `LividSolver.kt`, CC0); Maxor 83 after his first line (NoammAddons
 * `floor7/TickTimers.kt`); Goldor's first line 62 ticks after Storm's last since Hypixel's boss update (observed on Hypixel;
 * NoammAddons still has 64). Storm's 62-tick "PY" wait is left out: what happens at its end isn't known.
 *
 * @property speaker the name in front of the line
 * @property line what follows "[BOSS] speaker: ", whole
 * @property label the row's name on the Cooldowns panel
 * @property ticks how long the wait is
 */
enum class BossWait(val speaker: String, val line: String, val label: String, val ticks: Int) {
	LIVID("Livid", "Welcome, you've arrived right on time. I am Livid, the Master of Shadows.", "Livid", 340),
	MAXOR("Maxor", "WELL! WELL! WELL! LOOK WHO'S HERE!", "Maxor", 83),
	GOLDOR("Storm", "I should have known that I stood no chance.", "Goldor", 62);

	companion object {
		private val ALL = entries.toTypedArray()

		/** The wait that [event] starts, or null; allocation-free. */
		@JvmStatic
		fun of(event: ChatEvent?): BossWait? {
			if (event !is ChatEvent.BossDialogue) return null
			for (w in ALL) if (w.speaker == event.boss() && w.line == event.text()) return w
			return null
		}
	}
}
