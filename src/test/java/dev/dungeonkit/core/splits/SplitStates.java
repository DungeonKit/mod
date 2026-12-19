package dev.dungeonkit.core.splits;

import dev.dungeonkit.core.dungeon.DungeonState;
import dev.dungeonkit.core.dungeon.RunPhase;
import dev.dungeonkit.core.model.BossPhase;
import dev.dungeonkit.core.model.Floor;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.OptionalDouble;
import java.util.OptionalInt;

/** Builds tracker states for split tests (only the fields splits read matter). */
public final class SplitStates {
	public static final Floor F7 = new Floor(false, 7);
	public static final Floor M7 = new Floor(true, 7);
	public static final Floor M3 = new Floor(true, 3);

	private SplitStates() {}

	/** The end is a won one. */
	public static DungeonState at(Floor floor, RunPhase phase, Integer secs, boolean bloodOpen, boolean bloodCleared) {
		return at(floor, phase, secs, bloodOpen, bloodCleared, null);
	}

	public static DungeonState at(Floor floor, RunPhase phase, Integer secs, boolean bloodOpen, boolean bloodCleared,
			BossPhase bossPhase) {
		return new DungeonState(true, true, Optional.ofNullable(floor), phase, OptionalInt.empty(),
				secs == null ? OptionalInt.empty() : OptionalInt.of(secs), List.of(), Optional.empty(),
				OptionalInt.empty(), OptionalDouble.empty(), OptionalInt.empty(), OptionalInt.empty(),
				OptionalInt.empty(), List.of(), 0, false, bloodOpen, bloodCleared, Optional.empty(),
				Optional.ofNullable(bossPhase), OptionalInt.empty(), Optional.empty(), OptionalInt.empty(), false,
				phase == RunPhase.END);
	}

	/** A whole witnessed run on {@code floor}: lobby, start, blood open/cleared, boss, end at the given seconds. */
	public static List<DungeonState> run(Floor floor, int open, int cleared, int boss, int end) {
		return List.of(at(floor, RunPhase.LOBBY, null, false, false), at(floor, RunPhase.CLEARING, 0, false, false),
				at(floor, RunPhase.CLEARING, open - 1, false, false), at(floor, RunPhase.CLEARING, open, true, false),
				at(floor, RunPhase.CLEARING, cleared, true, true), at(floor, RunPhase.BOSS, boss, true, true),
				at(floor, RunPhase.END, end, true, true));
	}

	/** Blood already cleared, in the boss room, with {@code phase} the furthest boss heard. */
	public static DungeonState boss(Floor floor, int secs, BossPhase phase) {
		return at(floor, RunPhase.BOSS, secs, true, true, phase);
	}

	/**
	 * A whole witnessed floor 7 run with blood opened at 1:01 and cleared at 2:30: {@code boss} holds the second each
	 * phase starts, Maxor first (four phases on F7, five on M7).
	 */
	public static List<DungeonState> bossRun(Floor floor, int end, int... boss) {
		List<DungeonState> states = new ArrayList<>(run(floor, 61, 150, boss[0], end).subList(0, 5));
		for (int i = 0; i < boss.length; i++) states.add(boss(floor, boss[i], BossPhase.values()[i]));
		states.add(at(floor, RunPhase.END, end, true, true, BossPhase.values()[boss.length - 1]));
		return states;
	}
}
