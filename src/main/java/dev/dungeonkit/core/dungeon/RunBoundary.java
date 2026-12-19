package dev.dungeonkit.core.dungeon;

/**
 * Where one run ends and the next begins, for features that keep per-run state. A sidebar that is without the dungeon for
 * less than 2 s is no boundary: {@link DungeonTracker} publishes nothing then. If it comes back with another floor,
 * {@link #newRun} says so; with an earlier run time, the state outside is published first.
 */
public final class RunBoundary {
	private RunBoundary() {}

	/**
	 * Whether {@code next} belongs to a different run from {@code prev} without a non-dungeon state in between: a
	 * direct requeue (anything → LOBBY) or a floor change. Leaving the dungeon is a boundary too, but callers see that
	 * as {@code next.inDungeon() == false} and handle it themselves.
	 */
	public static boolean newRun(DungeonState prev, DungeonState next) {
		if (!prev.floor().equals(next.floor()) && prev.floor().isPresent() && next.floor().isPresent()) return true;
		return next.phase() == RunPhase.LOBBY && prev.phase() != RunPhase.LOBBY;
	}

	/**
	 * Whether the start of the run was seen, now that {@code next} is here. A lobby that is followed by a run already
	 * under way was none: after rejoining, the sidebar can show the dungeon before it shows the run time.
	 *
	 * @param prev the state before in the same run, {@code null} for its first one
	 * @param seen the answer for {@code prev}
	 */
	public static boolean startSeen(boolean seen, DungeonState prev, DungeonState next) {
		return prev == null || prev.phase() == RunPhase.LOBBY ? freshStart(next) : seen;
	}

	/**
	 * Whether {@code s}, the first state of a run after a break, is the run that was left: it wasn't over, the floor is the
	 * same, and the run time has gone on.
	 *
	 * @param left the last state before the break, {@code null} if there was no run yet
	 */
	public static boolean backIn(DungeonState left, DungeonState s) {
		return left != null && left.phase() != RunPhase.END && left.floor().isPresent() && left.floor().equals(s.floor())
				&& left.elapsedSeconds().isPresent() && s.elapsedSeconds().isPresent()
				&& s.elapsedSeconds().getAsInt() >= left.elapsedSeconds().getAsInt() && !freshStart(s);
	}

	/**
	 * Whether {@code s} is the lobby, or a run that has only just begun (Mort's line seen before the sidebar clock
	 * moved). A run first seen later than this was joined or rejoined part-way.
	 */
	public static boolean freshStart(DungeonState s) {
		if (s.phase() == RunPhase.LOBBY) return true;
		return s.phase() == RunPhase.CLEARING && (s.elapsedSeconds().isEmpty() || s.elapsedSeconds().getAsInt() <= 1);
	}
}
