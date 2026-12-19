package dev.dungeonkit.core.wording;

import dev.dungeonkit.core.dungeon.DungeonState;
import dev.dungeonkit.core.dungeon.RunPhase;
import dev.dungeonkit.core.model.BossPhase;
import dev.dungeonkit.core.model.Floor;
import java.util.Set;

/**
 * The kinds of game text {@link WordingCheck} looks out for, each with the feature that suffers first when it doesn't come.
 * The parsers know the words; here is only when a text should have come. In the order they are listed.
 *
 * <p>Left out is what comes only to a player who goes there: puzzles, terminals and starred mobs.
 */
enum GameText {
	CLEARED(Feature.OVERVIEW, "cleared"),
	TIME(Feature.OVERVIEW, "run time"),
	START(Feature.SPLITS, "run start"),
	BLOOD_OPENED(Feature.SPLITS, "blood opened"),
	BLOOD_CLEARED(Feature.SPLITS, "blood cleared"),
	BOSS(Feature.SPLITS, "boss entry"),
	MAXOR(Feature.SPLITS, "Maxor"),
	STORM(Feature.SPLITS, "Storm"),
	GOLDOR(Feature.SPLITS, "Goldor"),
	NECRON(Feature.SPLITS, "Necron"),
	WITHER_KING(Feature.SPLITS, "Wither King"),
	DEFEATED(Feature.SPLITS, "boss defeated"),
	SECRETS(Feature.SCORE, "secrets"),
	CRYPTS(Feature.SCORE, "crypts"),
	ROOMS(Feature.SCORE, "completed rooms"),
	DEATH_COUNT(Feature.SCORE, "deaths"),
	TEAM_SCORE(Feature.SCORE, "team score"),
	PARTY(Feature.TEAMMATES, "party"),
	DEATH(Feature.TEAMMATES, "death line"),
	PUZZLES(Feature.PUZZLES, "puzzle count"),
	WITHER_KEY(Feature.ALERTS, "Wither key"),
	BLOOD_KEY(Feature.ALERTS, "blood key"),
	MIMIC(Feature.ALERTS, "Mimic call"),
	LAST_BLOOD_MOBS(Feature.ALERTS, "last blood mobs"),
	CRYSTAL_PICKED_UP(Feature.CRYSTALS, "pickup"),
	CRYSTAL_PLACED(Feature.CRYSTALS, "placing"),
	CRYSTAL_COUNT(Feature.CRYSTALS, "count"),
	SECTION_TASK(Feature.SECTIONS, "terminals"),
	GATE(Feature.SECTIONS, "gate"),
	CORE(Feature.SECTIONS, "core opening"),
	LIFE_SAVED(Feature.SECOND_LIFE, "life saved"),
	ROOM_SECRETS(Feature.ROOM, "action bar");

	/** Names of the features as the settings have them (checked by {@code WordingNamesTest}; {@code core} can't see them). */
	private static final class Feature {
		static final String OVERVIEW = "Run overview", SPLITS = "Run splits", SCORE = "Score estimate", TEAMMATES = "Teammates",
				PUZZLES = "Puzzle status", ALERTS = "Run alerts", CRYSTALS = "Maxor crystals", SECTIONS = "Terminal progress",
				SECOND_LIFE = "Second-life timer", ROOM = "Room secrets";
	}

	final String feature;
	final String label;

	GameText(String feature, String label) {
		this.feature = feature;
		this.label = label;
	}

	static GameText of(BossPhase phase) {
		return switch (phase) {
			case MAXOR -> MAXOR;
			case STORM -> STORM;
			case GOLDOR -> GOLDOR;
			case NECRON -> NECRON;
			case WITHER_KING -> WITHER_KING;
		};
	}

	/**
	 * Whether this must have come by now in a run seen from its start without a break. False when it is open whether it
	 * comes at all: a Mimic nobody calls, "Defeated" in a lost run, and all that belongs to a floor we don't know.
	 *
	 * @param came what did come
	 */
	boolean due(DungeonState s, Set<GameText> came) {
		boolean pastClear = s.phase() == RunPhase.BOSS || s.won();
		return switch (this) {
			case CLEARED, TIME, START, SECRETS, CRYPTS, ROOMS, DEATH_COUNT, PARTY, PUZZLES, BLOOD_KEY, ROOM_SECRETS ->
					s.bloodOpened() || pastClear;
			case BLOOD_OPENED -> pastClear;
			// Whether the Watcher says it on the Entrance, where he is the boss, isn't known.
			// That he says it before every "You may pass" is read from NoammAddons, not seen in a capture yet.
			case BLOOD_CLEARED, LAST_BLOOD_MOBS -> pastClear && hasBoss(s);
			case BOSS -> s.won() && hasBoss(s) && !spokenBy(s, BossPhase.MAXOR);
			case MAXOR -> over(s, BossPhase.MAXOR);
			case STORM -> over(s, BossPhase.STORM);
			case GOLDOR -> over(s, BossPhase.GOLDOR);
			case NECRON -> over(s, BossPhase.NECRON);
			case WITHER_KING -> over(s, BossPhase.WITHER_KING);
			case CRYSTAL_PICKED_UP, CRYSTAL_PLACED, CRYSTAL_COUNT -> came.contains(MAXOR) && over(s, BossPhase.MAXOR);
			case SECTION_TASK, GATE, CORE -> came.contains(GOLDOR) && over(s, BossPhase.GOLDOR);
			case TEAM_SCORE -> s.phase() == RunPhase.END;
			case DEATH -> s.deaths().orElse(0) > 0;
			case DEFEATED, WITHER_KEY, MIMIC, LIFE_SAVED -> false;
		};
	}

	/** Whether {@code phase} exists on this floor and lies behind the party. */
	private static boolean over(DungeonState s, BossPhase phase) {
		return spokenBy(s, phase) && (s.won() || s.bossPhase().isPresent() && s.bossPhase().get().compareTo(phase) > 0);
	}

	private static boolean spokenBy(DungeonState s, BossPhase phase) {
		return s.floor().isPresent() && s.floor().get().bossNames().contains(phase.speaker());
	}

	private static boolean hasBoss(DungeonState s) {
		return s.floor().isPresent() && !s.floor().get().equals(Floor.ENTRANCE);
	}
}
