package dev.dungeonkit.core.parse;

import dev.dungeonkit.core.model.DungeonClass;
import dev.dungeonkit.core.model.PartyMember;
import dev.dungeonkit.core.model.Puzzle;
import dev.dungeonkit.core.text.Text;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.OptionalDouble;
import java.util.OptionalInt;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Reads the dungeon tab list: party members and the run stat lines. Input lines may be raw or stripped.
 */
public final class TabListParser {
	/**
	 * "[312] Name ♲ (Mage XXXV)", "[45] [MVP+] Name (DEAD)", "[1] Name (EMPTY)", "[312] ✿ Name (Mage)" (an emblem
	 * symbol between the level and the name is skipped, and so is anything in brackets).
	 */
	private static final Pattern MEMBER = Pattern.compile(
			"^\\[(\\d+)\\]\\s+(?:[^\\w\\s\\[(]+\\s+)?(?:\\[[^\\]]+\\]\\s+)*([A-Za-z0-9_]{1,16})(?:\\s[^(]*)?\\s*\\(([^)]+)\\)$");
	private static final Pattern SECRETS_COUNT = Pattern.compile("^Secrets Found: (\\d+)$");
	private static final Pattern SECRETS_PERCENT = Pattern.compile("^Secrets Found: (\\d+(?:\\.\\d+)?)%$");
	private static final Pattern COMPLETED_ROOMS = Pattern.compile("^Completed Rooms: (\\d+)$");
	private static final Pattern CRYPTS = Pattern.compile("^Crypts: (\\d+)$");
	private static final Pattern DEATHS = Pattern.compile("^(?:Team )?Deaths: \\(?(\\d+)\\)?$");
	private static final Pattern PUZZLE_COUNT = Pattern.compile("^Puzzles: \\((\\d+)\\)$");
	private static final Pattern PUZZLE = Pattern.compile("^(.+?): \\[([✔✖✦])\\]");

	private TabListParser() {}

	public record Info(List<PartyMember> members, OptionalInt secretsFound, OptionalDouble secretsPercent,
			OptionalInt crypts, OptionalInt deaths, OptionalInt puzzleCount, List<Puzzle> puzzles,
			OptionalInt completedRooms) {
		public static final Info EMPTY = new Info(List.of(), OptionalInt.empty(), OptionalDouble.empty(),
				OptionalInt.empty(), OptionalInt.empty(), OptionalInt.empty(), List.of(), OptionalInt.empty());
	}

	public static Info parse(List<String> lines) {
		Map<String, PartyMember> members = new LinkedHashMap<>();
		List<Puzzle> puzzles = new ArrayList<>();
		OptionalInt secrets = OptionalInt.empty();
		OptionalDouble secretsPct = OptionalDouble.empty();
		OptionalInt crypts = OptionalInt.empty();
		OptionalInt deaths = OptionalInt.empty();
		OptionalInt puzzleCount = OptionalInt.empty();
		OptionalInt completedRooms = OptionalInt.empty();

		for (String raw : lines) {
			String line = Text.cleanLine(raw);
			if (line.isEmpty()) continue;
			Matcher m = MEMBER.matcher(line);
			if (m.matches()) {
				parseMember(m.group(2), m.group(3)).ifPresent(p -> members.putIfAbsent(p.name(), p));
				continue;
			}
			if ((m = SECRETS_COUNT.matcher(line)).matches()) {
				secrets = OptionalInt.of(Integer.parseInt(m.group(1)));
			} else if ((m = SECRETS_PERCENT.matcher(line)).matches()) {
				secretsPct = OptionalDouble.of(Double.parseDouble(m.group(1)));
			} else if ((m = CRYPTS.matcher(line)).matches()) {
				crypts = OptionalInt.of(Integer.parseInt(m.group(1)));
			} else if ((m = COMPLETED_ROOMS.matcher(line)).matches()) {
				completedRooms = OptionalInt.of(Integer.parseInt(m.group(1)));
			} else if ((m = DEATHS.matcher(line)).matches()) {
				deaths = OptionalInt.of(Integer.parseInt(m.group(1)));
			} else if ((m = PUZZLE_COUNT.matcher(line)).matches()) {
				puzzleCount = OptionalInt.of(Integer.parseInt(m.group(1)));
			} else if ((m = PUZZLE.matcher(line)).find()) {
				puzzles.add(new Puzzle(m.group(1).strip(), puzzleState(m.group(2).charAt(0))));
			}
		}
		return new Info(List.copyOf(members.values()), secrets, secretsPct, crypts, deaths, puzzleCount,
				List.copyOf(puzzles), completedRooms);
	}

	/** Parses the bracketed part: "Mage XXXV", "Tank 42", "Healer", "DEAD". Empty slots return empty. */
	static Optional<PartyMember> parseMember(String name, String bracket) {
		String b = bracket.strip();
		if (b.equalsIgnoreCase("EMPTY")) return Optional.empty();
		if (b.equalsIgnoreCase("DEAD")) {
			return Optional.of(new PartyMember(name, Optional.empty(), OptionalInt.empty(), true));
		}
		String[] parts = b.split("\\s+");
		Optional<DungeonClass> cls = DungeonClass.parse(parts[0]);
		OptionalInt level = parts.length > 1 ? parseLevel(parts[1]) : OptionalInt.empty();
		return Optional.of(new PartyMember(name, cls, level, false));
	}

	/** Accepts decimal ("35") or Roman ("XXXV") levels. */
	static OptionalInt parseLevel(String s) {
		if (s.chars().allMatch(Character::isDigit)) return OptionalInt.of(Integer.parseInt(s));
		int total = 0;
		int prev = 0;
		for (int i = s.length() - 1; i >= 0; i--) {
			int v = switch (s.charAt(i)) {
				case 'I' -> 1;
				case 'V' -> 5;
				case 'X' -> 10;
				case 'L' -> 50;
				case 'C' -> 100;
				default -> -1;
			};
			if (v < 0) return OptionalInt.empty();
			total += v < prev ? -v : v;
			prev = Math.max(prev, v);
		}
		return total > 0 ? OptionalInt.of(total) : OptionalInt.empty();
	}

	private static Puzzle.State puzzleState(char c) {
		return switch (c) {
			case '✔' -> Puzzle.State.SOLVED;
			case '✖' -> Puzzle.State.FAILED;
			default -> Puzzle.State.PENDING;
		};
	}
}
