package dev.dungeonkit.core.sample;

import dev.dungeonkit.core.dungeon.DungeonState;
import dev.dungeonkit.core.dungeon.RunPhase;
import dev.dungeonkit.core.model.BossPhase;
import dev.dungeonkit.core.model.DungeonClass;
import dev.dungeonkit.core.model.Floor;
import dev.dungeonkit.core.model.PartyMember;
import dev.dungeonkit.core.model.Puzzle;
import dev.dungeonkit.core.splits.Projection;
import dev.dungeonkit.core.splits.SPlusTime;
import dev.dungeonkit.core.splits.Split;
import dev.dungeonkit.core.splits.SplitTimes;
import java.util.List;
import java.util.Optional;
import java.util.OptionalDouble;
import java.util.OptionalInt;

/**
 * The one run all previews are about (docs/DESIGN.md "Preview"), so that panels side by side in the HUD editor never contradict each
 * other: floor 7 with five players, at three moments. {@link RunPhase#CLEARING}: 3:05, the blood room is done, one puzzle is open.
 * {@link RunPhase#BOSS}: 4:07, Maxor, the archer is dead. {@link RunPhase#END}: won at 6:47 with an S. Made up, nobody played it.
 */
public final class SampleRun {
	private SampleRun() {}

	public static final Floor FLOOR = new Floor(false, 7);
	/** Hypixel's "Team Score" at the end: what the estimate says as well. */
	static final int SCORE = 289;

	private static final SplitTimes CLEARED = SplitTimes.NONE.with(Split.BLOOD_OPEN, 62_300).with(Split.BLOOD_CLEARED, 151_800);
	private static final SplitTimes IN_BOSS = CLEARED.with(Split.BOSS, 220_400);
	/** Boss lost the most. */
	private static final SplitTimes FINISHED = IN_BOSS.with(Split.STORM, 258_100).with(Split.GOLDOR, 301_500)
			.with(Split.NECRON, 358_900).with(Split.END, 407_200);
	/** Best times from before the run: it is ahead at first, then a little behind, then further. */
	public static final SplitTimes BESTS = SplitTimes.NONE.with(Split.BLOOD_OPEN, 65_100).with(Split.BLOOD_CLEARED, 149_400)
			.with(Split.BOSS, 211_200).with(Split.STORM, 250_600).with(Split.GOLDOR, 292_300).with(Split.NECRON, 354_200)
			.with(Split.END, 402_500);
	/** Best segments from before the run, of several runs: none is slower than between two splits of {@link #BESTS}. */
	static final SplitTimes SEGMENTS = SplitTimes.NONE.with(Split.BLOOD_OPEN, 65_100).with(Split.BLOOD_CLEARED, 82_300)
			.with(Split.BOSS, 59_600).with(Split.STORM, 37_900).with(Split.GOLDOR, 40_200).with(Split.NECRON, 60_100)
			.with(Split.END, 46_600);
	/** {@link #SEGMENTS} added up. */
	public static final long POSSIBLE = 391_800;
	/** The run ends with an S, so it never had S+; the earliest S+ on the floor before it was in the boss. */
	public static final SPlusTime S_PLUS = new SPlusTime(SplitTimes.UNKNOWN, 251_300);

	/** Every class. */
	private static final List<PartyMember> PARTY = party(false);
	private static final List<PartyMember> ARCHER_DEAD = party(true);

	private static final List<Puzzle> ONE_OPEN = puzzles(Puzzle.State.PENDING);
	private static final List<Puzzle> ALL_SOLVED = puzzles(Puzzle.State.SOLVED);

	private static final DungeonState CLEARING = state(RunPhase.CLEARING, 82, 185, 24, 53.3, 3, ONE_OPEN);
	private static final DungeonState BOSS = state(RunPhase.BOSS, 100, 247, 31, 68.9, 5, ALL_SOLVED);
	private static final DungeonState END = state(RunPhase.END, 100, 407, 31, 68.9, 5, ALL_SOLVED);

	/** The run at that moment; there is none for the others. */
	public static DungeonState state(RunPhase at) {
		return pick(at, CLEARING, BOSS, END);
	}

	/** The splits that are known by then. */
	public static SplitTimes times(RunPhase at) {
		return pick(at, CLEARED, IN_BOSS, FINISHED);
	}

	/** Where the run is heading at that moment, unknown at its end. */
	public static long projected(RunPhase at) {
		Split since = pick(at, Split.BLOOD_CLEARED, Split.BOSS, Split.END);
		return Projection.of(SEGMENTS, FLOOR, since, times(at).get(since)).at(state(at).elapsedSeconds().orElseThrow() * 1000L);
	}

	public static List<PartyMember> party(RunPhase at) {
		return pick(at, PARTY, ARCHER_DEAD, PARTY);
	}

	/** How often a player has died by then; together they are the state's deaths. */
	public static int deaths(RunPhase at, String player) {
		return switch (player) {
			case "Notch" -> 1;
			case "jeb_" -> pick(at, 1, 2, 2);
			default -> 0;
		};
	}

	private static <T> T pick(RunPhase at, T clearing, T boss, T end) {
		return switch (at) {
			case CLEARING -> clearing;
			case BOSS -> boss;
			case END -> end;
			case NONE, LOBBY -> throw new IllegalArgumentException("No sample for " + at);
		};
	}

	private static DungeonState state(RunPhase at, int cleared, int seconds, int secrets, double secretsPercent, int crypts,
			List<Puzzle> puzzles) {
		boolean boss = at != RunPhase.CLEARING, end = at == RunPhase.END;
		List<PartyMember> party = party(at);
		int deaths = party.stream().mapToInt(m -> deaths(at, m.name())).sum();
		return new DungeonState(true, true, Optional.of(FLOOR), at, OptionalInt.of(cleared), OptionalInt.of(seconds), party,
				Optional.of(DungeonClass.MAGE), OptionalInt.of(secrets), OptionalDouble.of(secretsPercent), OptionalInt.of(crypts),
				OptionalInt.of(deaths), OptionalInt.of(puzzles.size()), puzzles, 3, true, true, true,
				boss ? Optional.of("Maxor") : Optional.empty(),
				end ? Optional.of(BossPhase.NECRON) : boss ? Optional.of(BossPhase.MAXOR) : Optional.empty(),
				end ? OptionalInt.of(SCORE) : OptionalInt.empty(), end ? Optional.of("S") : Optional.empty(),
				OptionalInt.empty(), true, end, boss); // the Mimic was called before the boss
	}

	/** The solved ones are two without a panel of ours, so that a puzzle's panel in the scene is never about one of them. */
	private static List<Puzzle> puzzles(Puzzle.State third) {
		return List.of(new Puzzle("Quiz", Puzzle.State.SOLVED), new Puzzle("Ice Fill", Puzzle.State.SOLVED),
				new Puzzle("Three Weirdos", third));
	}

	private static List<PartyMember> party(boolean archerDead) {
		return List.of(member("Steve", DungeonClass.MAGE, 42, false), member("Alex", DungeonClass.HEALER, 38, false),
				member("Notch", DungeonClass.BERSERK, 45, false), member("jeb_", DungeonClass.ARCHER, 40, archerDead),
				member("Dinnerbone", DungeonClass.TANK, 36, false));
	}

	private static PartyMember member(String name, DungeonClass cls, int level, boolean dead) {
		return new PartyMember(name, Optional.of(cls), OptionalInt.of(level), dead);
	}
}
