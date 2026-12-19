package dev.dungeonkit.core.puzzle;

import dev.dungeonkit.core.dungeon.DungeonState;
import dev.dungeonkit.core.dungeon.RunPhase;
import dev.dungeonkit.core.model.Floor;
import dev.dungeonkit.core.model.Puzzle;
import dev.dungeonkit.core.score.ScoreTables;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/**
 * How the run's puzzles stand while the party is clearing, from the tab list.
 *
 * @param named     the puzzles somebody has found or finished, in the tab list's order
 * @param notFound  open ones nobody has found yet ("???" in the tab list)
 * @param notListed ones the tab list counts but has no line for; they could be in any state
 * @param solved    how many are done
 * @param cost      score points the failed ones cost
 */
public record PuzzleStatus(List<Puzzle> named, int notFound, int notListed, int solved, int cost) {
	/** A run whose tab list hasn't said anything about puzzles yet. */
	public static final PuzzleStatus UNKNOWN = new PuzzleStatus(List.of(), 0, 0, 0, 0);

	public PuzzleStatus {
		named = List.copyOf(named);
	}

	/**
	 * Empty when there is nothing to do or to know about: outside the clearing phase (no way back from the boss), on a
	 * run without puzzles, and once every puzzle is solved. A failed one keeps it, because it can be reset.
	 */
	public static Optional<PuzzleStatus> of(DungeonState s) {
		if (s == null || s.phase() != RunPhase.CLEARING) return Optional.empty();
		if (s.puzzles().isEmpty() && s.puzzleCount().isEmpty()) return Optional.of(UNKNOWN);
		List<Puzzle> named = new ArrayList<>();
		int notFound = 0, solved = 0, failed = 0;
		for (Puzzle p : s.puzzles()) {
			if (p.state() == Puzzle.State.SOLVED) solved++;
			if (p.state() == Puzzle.State.FAILED) failed++;
			if (p.revealed() || p.state() != Puzzle.State.PENDING) named.add(p);
			else notFound++;
		}
		int listed = s.puzzles().size();
		int notListed = Math.max(0, s.puzzleCount().orElse(listed) - listed);
		if (solved == listed && notListed == 0) return Optional.empty();
		Floor floor = s.floor().orElse(null);
		int cost = ScoreTables.scaled(floor, ScoreTables.PUZZLE_PENALTY * failed);
		return Optional.of(new PuzzleStatus(named, notFound, notListed, solved, cost));
	}

	public boolean known() {
		return !equals(UNKNOWN);
	}

	/** All puzzles of the run. */
	public int total() {
		return named.size() + notFound + notListed;
	}
}
