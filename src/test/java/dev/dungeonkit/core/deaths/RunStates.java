package dev.dungeonkit.core.deaths;

import dev.dungeonkit.core.dungeon.DungeonState;
import dev.dungeonkit.core.dungeon.RunPhase;
import dev.dungeonkit.core.model.DungeonClass;
import dev.dungeonkit.core.model.Floor;
import dev.dungeonkit.core.model.PartyMember;
import java.util.List;
import java.util.Optional;
import java.util.OptionalDouble;
import java.util.OptionalInt;

/** States with only what a death log looks at. */
public final class RunStates {
	private RunStates() {}

	/** @param seconds run time; negative for unknown */
	public static DungeonState state(int floor, RunPhase phase, int seconds, PartyMember... party) {
		return new DungeonState(true, true, Optional.of(new Floor(false, floor)), phase, OptionalInt.empty(),
				seconds < 0 ? OptionalInt.empty() : OptionalInt.of(seconds), List.of(party), Optional.empty(),
				OptionalInt.empty(), OptionalDouble.empty(), OptionalInt.empty(), OptionalInt.empty(), OptionalInt.empty(),
				List.of(), 0, false, false, false, Optional.empty(), Optional.empty(), OptionalInt.empty(), Optional.empty());
	}

	public static PartyMember alive(String name) {
		return new PartyMember(name, Optional.of(DungeonClass.MAGE), OptionalInt.of(40), false);
	}

	public static PartyMember dead(String name) {
		return new PartyMember(name, Optional.empty(), OptionalInt.empty(), true);
	}

	/** In the tab list, but with something in the brackets that is neither a class nor DEAD. */
	public static PartyMember unreadable(String name) {
		return new PartyMember(name, Optional.empty(), OptionalInt.empty(), false);
	}
}
