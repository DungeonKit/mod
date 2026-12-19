package dev.dungeonkit.core.dungeon;

/** Where the player is in a dungeon run. */
public enum RunPhase {
	/** Not in a dungeon at all. */
	NONE,
	/** Inside a dungeon instance, run not started yet (class selection / waiting for Mort). */
	LOBBY,
	/** Run started, clearing rooms. */
	CLEARING,
	/** In the boss room. */
	BOSS,
	/** Run over: score screen shown. */
	END
}
