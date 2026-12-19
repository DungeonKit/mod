package dev.dungeonkit.core;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import dev.dungeonkit.core.dungeon.DungeonState;
import dev.dungeonkit.core.dungeon.RunBoundary;
import dev.dungeonkit.core.dungeon.RunPhase;
import dev.dungeonkit.core.model.Floor;
import java.util.List;
import java.util.Optional;
import java.util.OptionalDouble;
import java.util.OptionalInt;
import org.junit.jupiter.api.Test;

class RunBoundaryTest {
	private static DungeonState state(Floor floor, RunPhase phase) {
		return new DungeonState(true, true, Optional.ofNullable(floor), phase, OptionalInt.empty(), OptionalInt.empty(), List.of(),
				Optional.empty(), OptionalInt.empty(), OptionalDouble.empty(), OptionalInt.empty(), OptionalInt.empty(),
				OptionalInt.empty(), List.of(), 0, false, false, false, Optional.empty(), Optional.empty(), OptionalInt.empty(),
				Optional.empty());
	}

	@Test
	void newRunRules() {
		Floor f7 = new Floor(false, 7);
		DungeonState clear = state(f7, RunPhase.CLEARING), boss = state(f7, RunPhase.BOSS), lobby = state(f7, RunPhase.LOBBY);
		DungeonState noFloor = state(null, RunPhase.LOBBY);
		assertFalse(RunBoundary.newRun(clear, boss));
		assertFalse(RunBoundary.newRun(lobby, lobby));
		assertFalse(RunBoundary.newRun(noFloor, lobby), "floor becoming known is the same run");
		assertTrue(RunBoundary.newRun(clear, state(new Floor(true, 7), RunPhase.CLEARING)), "Master Mode is a different floor");
		assertTrue(RunBoundary.newRun(boss, lobby));
	}
}
