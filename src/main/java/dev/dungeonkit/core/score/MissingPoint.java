package dev.dungeonkit.core.score;

import dev.dungeonkit.core.dungeon.DungeonState;
import dev.dungeonkit.core.model.Floor;
import dev.dungeonkit.core.model.Puzzle;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;
import java.util.OptionalInt;

/**
 * Score points a run hasn't got yet but still can get, as data: whoever shows them picks the words.
 *
 * @param name  the puzzle's name; empty for one nobody has found yet, and for the other kinds
 * @param count how many secrets or crypts are missing; 1 for a puzzle, each has an entry of its own
 * @param worth score points for all of {@code count}
 */
public record MissingPoint(Kind kind, Optional<String> name, int count, int worth) {
	/**
	 * In the order entries of the same worth are listed. {@code FAILED_PUZZLE} is a puzzle that failed: its points come back
	 * only if somebody resets it with an Architect's First Draft.
	 */
	public enum Kind { PUZZLE, FAILED_PUZZLE, SECRETS, CRYPTS }

	/**
	 * Everything still to get, most points first; of the secrets only those the run's {@link RunGoal} takes. What isn't known isn't listed, nor is a puzzle the tab list counts
	 * but doesn't show, which could be in any state. A failed one is listed as {@link Kind#FAILED_PUZZLE}.
	 */
	public static List<MissingPoint> of(DungeonState s) {
		if (s == null || !s.inDungeon()) return List.of();
		Floor floor = s.floor().orElse(null);
		List<MissingPoint> all = new ArrayList<>();
		for (Puzzle p : s.puzzles()) {
			if (p.state() == Puzzle.State.SOLVED) continue;
			Kind kind = p.state() == Puzzle.State.FAILED ? Kind.FAILED_PUZZLE : Kind.PUZZLE;
			all.add(new MissingPoint(kind, p.revealed() ? Optional.of(p.name()) : Optional.empty(), 1,
					ScoreTables.scaled(floor, ScoreTables.PUZZLE_PENALTY)));
		}
		OptionalInt needed = RunGoal.of(s).secrets();
		if (needed.isPresent()) {
			// Known only if the floor, the secrets found and their percentage are.
			int found = s.secretsFound().getAsInt();
			double percent = s.secretsPercent().getAsDouble();
			int count = needed.getAsInt() - found;
			int then = ScoreEstimate.secretsPart(floor,
					needed.getAsInt() * 100.0 / ScoreEstimate.secretsTotal(found, percent));
			int worth = ScoreTables.scaled(floor, then)
					- ScoreTables.scaled(floor, ScoreEstimate.secretsPart(floor, percent));
			if (count > 0) all.add(new MissingPoint(Kind.SECRETS, Optional.empty(), count, worth));
		}
		OptionalInt crypts = ScoreEstimate.bonus(s.crypts(), false); // crypts alone
		if (crypts.isPresent() && crypts.getAsInt() < ScoreTables.CRYPT_CAP) {
			int worth = ScoreTables.scaled(floor, ScoreTables.CRYPT_CAP) - ScoreTables.scaled(floor, crypts.getAsInt());
			all.add(new MissingPoint(Kind.CRYPTS, Optional.empty(), ScoreTables.CRYPT_CAP - crypts.getAsInt(), worth));
		}
		all.sort(Comparator.comparingInt(MissingPoint::worth).reversed()); // stable: ties stay in the order of Kind
		return List.copyOf(all);
	}
}
