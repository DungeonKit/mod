package dev.dungeonkit.core.dungeon;

import dev.dungeonkit.core.model.BossPhase;
import dev.dungeonkit.core.model.BossStep;
import dev.dungeonkit.core.model.DungeonClass;
import dev.dungeonkit.core.model.Floor;
import dev.dungeonkit.core.model.PartyMember;
import dev.dungeonkit.core.model.Puzzle;
import java.util.List;
import java.util.Optional;
import java.util.OptionalDouble;
import java.util.OptionalInt;

/**
 * Immutable snapshot of everything we know about the current dungeon run. Unknown values are empty, never 0,
 * so the UI can show "—" (docs/DESIGN.md "Preview").
 *
 * @param boss the first of the floor's bosses to speak
 * @param bossPhase floor 7 only: the furthest phase whose boss has spoken; never moves back during a run
 * @param completedRooms rooms done, from the tab list
 * @param bloodRoomCounted whether {@code clearedPercent} has the blood room in it: the sidebar follows the Watcher's
 *                         last line a moment later
 * @param won the score screen said "Defeated ..."; a lost run ends without it
 * @param bossStep floors 1 to 6 only: the furthest part of the fight whose line was heard ({@link BossStep}); never moves back
 * @param mimicKilled a teammate called the Mimic's kill in this run, on a floor that has one or an unknown floor; false
 *                    also when nobody called it or it happened before we joined
 */
public record DungeonState(
		boolean inSkyblock,
		boolean inDungeon,
		Optional<Floor> floor,
		RunPhase phase,
		OptionalInt clearedPercent,
		OptionalInt elapsedSeconds,
		List<PartyMember> party,
		Optional<DungeonClass> localClass,
		OptionalInt secretsFound,
		OptionalDouble secretsPercent,
		OptionalInt crypts,
		OptionalInt deaths,
		OptionalInt puzzleCount,
		List<Puzzle> puzzles,
		int witherKeysPicked,
		boolean bloodKeyPicked,
		boolean bloodOpened,
		boolean bloodCleared,
		Optional<String> boss,
		Optional<BossPhase> bossPhase,
		OptionalInt score,
		Optional<String> scoreRank,
		OptionalInt completedRooms,
		boolean bloodRoomCounted,
		boolean won,
		boolean mimicKilled,
		Optional<BossStep> bossStep) {

	public static final DungeonState OUTSIDE = new DungeonState(false, false, Optional.empty(), RunPhase.NONE,
			OptionalInt.empty(), OptionalInt.empty(), List.of(), Optional.empty(), OptionalInt.empty(),
			OptionalDouble.empty(), OptionalInt.empty(), OptionalInt.empty(), OptionalInt.empty(), List.of(), 0, false,
			false, false, Optional.empty(), Optional.empty(), OptionalInt.empty(), Optional.empty());

	/** A state whose rooms aren't counted ({@code completedRooms} unknown), of a run that isn't won. */
	public DungeonState(boolean inSkyblock, boolean inDungeon, Optional<Floor> floor, RunPhase phase,
			OptionalInt clearedPercent, OptionalInt elapsedSeconds, List<PartyMember> party,
			Optional<DungeonClass> localClass, OptionalInt secretsFound, OptionalDouble secretsPercent, OptionalInt crypts,
			OptionalInt deaths, OptionalInt puzzleCount, List<Puzzle> puzzles, int witherKeysPicked, boolean bloodKeyPicked,
			boolean bloodOpened, boolean bloodCleared, Optional<String> boss, Optional<BossPhase> bossPhase,
			OptionalInt score, Optional<String> scoreRank) {
		this(inSkyblock, inDungeon, floor, phase, clearedPercent, elapsedSeconds, party, localClass, secretsFound,
				secretsPercent, crypts, deaths, puzzleCount, puzzles, witherKeysPicked, bloodKeyPicked, bloodOpened,
				bloodCleared, boss, bossPhase, score, scoreRank, OptionalInt.empty(), false, false, false);
	}

	/** A state as the score screen and the tracker had it before the Mimic was kept: nobody called it. */
	public DungeonState(boolean inSkyblock, boolean inDungeon, Optional<Floor> floor, RunPhase phase,
			OptionalInt clearedPercent, OptionalInt elapsedSeconds, List<PartyMember> party,
			Optional<DungeonClass> localClass, OptionalInt secretsFound, OptionalDouble secretsPercent, OptionalInt crypts,
			OptionalInt deaths, OptionalInt puzzleCount, List<Puzzle> puzzles, int witherKeysPicked, boolean bloodKeyPicked,
			boolean bloodOpened, boolean bloodCleared, Optional<String> boss, Optional<BossPhase> bossPhase,
			OptionalInt score, Optional<String> scoreRank, OptionalInt completedRooms, boolean bloodRoomCounted,
			boolean won) {
		this(inSkyblock, inDungeon, floor, phase, clearedPercent, elapsedSeconds, party, localClass, secretsFound,
				secretsPercent, crypts, deaths, puzzleCount, puzzles, witherKeysPicked, bloodKeyPicked, bloodOpened,
				bloodCleared, boss, bossPhase, score, scoreRank, completedRooms, bloodRoomCounted, won, false);
	}

	/** A state of a run whose floor 1 to 6 boss hasn't said a {@link BossStep} line. */
	public DungeonState(boolean inSkyblock, boolean inDungeon, Optional<Floor> floor, RunPhase phase,
			OptionalInt clearedPercent, OptionalInt elapsedSeconds, List<PartyMember> party,
			Optional<DungeonClass> localClass, OptionalInt secretsFound, OptionalDouble secretsPercent, OptionalInt crypts,
			OptionalInt deaths, OptionalInt puzzleCount, List<Puzzle> puzzles, int witherKeysPicked, boolean bloodKeyPicked,
			boolean bloodOpened, boolean bloodCleared, Optional<String> boss, Optional<BossPhase> bossPhase,
			OptionalInt score, Optional<String> scoreRank, OptionalInt completedRooms, boolean bloodRoomCounted,
			boolean won, boolean mimicKilled) {
		this(inSkyblock, inDungeon, floor, phase, clearedPercent, elapsedSeconds, party, localClass, secretsFound,
				secretsPercent, crypts, deaths, puzzleCount, puzzles, witherKeysPicked, bloodKeyPicked, bloodOpened,
				bloodCleared, boss, bossPhase, score, scoreRank, completedRooms, bloodRoomCounted, won, mimicKilled,
				Optional.empty());
	}

	public DungeonState {
		party = List.copyOf(party);
		puzzles = List.copyOf(puzzles);
	}

	/** This state with the Mimic's kill called. */
	public DungeonState withMimicKilled() {
		return new DungeonState(inSkyblock, inDungeon, floor, phase, clearedPercent, elapsedSeconds, party, localClass,
				secretsFound, secretsPercent, crypts, deaths, puzzleCount, puzzles, witherKeysPicked, bloodKeyPicked,
				bloodOpened, bloodCleared, boss, bossPhase, score, scoreRank, completedRooms, bloodRoomCounted, won, true,
				bossStep);
	}

	public boolean inBoss() {
		return phase == RunPhase.BOSS;
	}

	public boolean runActive() {
		return phase == RunPhase.CLEARING || phase == RunPhase.BOSS;
	}
}
