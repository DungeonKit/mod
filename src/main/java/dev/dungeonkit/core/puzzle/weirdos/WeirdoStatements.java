package dev.dungeonkit.core.puzzle.weirdos;

import java.util.List;
import java.util.regex.Pattern;

/**
 * Every line a Three Weirdos NPC can say, as data. Hypixel picks each NPC's line from a fixed set, and the set a line is
 * in decides the puzzle: the NPC saying one of {@link #REWARD_LINES} is the one whose chest has the reward (this is the
 * community-known rule, not a logic derivation; read literally, "The reward is not in my chest!" says the opposite).
 * The other two NPCs say one of {@link #OTHER_LINES}.
 *
 * <p>Wording from NoammAddons (features/impl/dungeon/solvers/puzzles/ThreeWeirdosSolver.kt), plus a few variants from
 * memory. Lines naming another NPC use {@code {name}}. Matching is on the whole statement after "[NPC] Name: ", with
 * any closing mark or none, because the reference leaves that open too.
 */
public final class WeirdoStatements {
	/** Lines said by the NPC whose chest has the reward. */
	static final List<String> REWARD_LINES = List.of(
			"The reward is not in my chest!",
			"At least one of them's lying, and the reward is not in my chest!",
			"At least one of them is lying, and the reward is not in my chest!",
			"At least one of them is lying, and the reward is not in {name}'s chest!",
			"My chest doesn't have the reward. We are all telling the truth.",
			"My chest has the reward and I'm telling the truth!",
			"The reward isn't in any of our chests.",
			"Both of them are telling the truth. Also, {name} has the reward in their chest!");

	/** Lines said by the two other NPCs: their chests are wrong. */
	static final List<String> OTHER_LINES = List.of(
			"One of us is telling the truth!",
			"They are both telling the truth. The reward isn't in {name}'s chest.",
			"We are all telling the truth!",
			"{name} is telling the truth and the reward is in his chest.",
			"{name} is telling the truth and the reward is in their chest.",
			"My chest doesn't have the reward. At least one of the others is telling the truth!",
			"One of the others is lying.",
			"They are both telling the truth, the reward is in {name}'s chest.",
			"They are both lying, the reward is in my chest!",
			"The reward is in my chest.",
			"The reward is not in my chest. They are both lying.",
			"{name} is telling the truth.",
			"My chest has the reward.");

	private static final Pattern REWARD_PATTERN = compile(REWARD_LINES);
	private static final Pattern OTHER_PATTERN = compile(OTHER_LINES);

	/** What a statement says about its speaker's chest. */
	public enum Kind { REWARD, WRONG, UNKNOWN }

	private WeirdoStatements() {}

	public static Kind classify(String statement) {
		String s = statement.strip();
		if (REWARD_PATTERN.matcher(s).matches()) return Kind.REWARD;
		if (OTHER_PATTERN.matcher(s).matches()) return Kind.WRONG;
		return Kind.UNKNOWN;
	}

	/** One alternation over the whole list; {@code {name}} matches an NPC name (letters, digits, _, spaces). */
	private static Pattern compile(List<String> lines) {
		StringBuilder sb = new StringBuilder("^(?:");
		for (int i = 0; i < lines.size(); i++) {
			if (i > 0) sb.append('|');
			String line = lines.get(i);
			String[] parts = line.substring(0, line.length() - 1).split("\\{name}", -1);
			for (int j = 0; j < parts.length; j++) {
				if (j > 0) sb.append("[A-Za-z0-9_ ]{1,24}");
				sb.append(Pattern.quote(parts[j]));
			}
		}
		return Pattern.compile(sb.append(")[.!]?$").toString());
	}
}
