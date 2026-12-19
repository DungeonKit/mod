package dev.dungeonkit.core.parse;

import dev.dungeonkit.core.model.SecondLife;
import java.util.Optional;
import java.util.OptionalInt;

/** Dungeon-relevant things a chat line can tell us. Produced by {@link ChatParser}. */
public sealed interface ChatEvent {
	/** Mort's opening line: the run has started. */
	record RunStarted() implements ChatEvent {}

	/** "The BLOOD DOOR has been opened!" */
	record BloodOpened() implements ChatEvent {}

	/**
	 * "[BOSS] The Watcher: That will be enough for now.": the Watcher sends no more mobs, the ones in the room are the last
	 * (NoammAddons {@code DungeonListener.kt} takes the room as cleared from here, and as done at "You may pass").
	 */
	record BloodLastMobs() implements ChatEvent {}

	/** The Watcher's final line: blood room cleared. */
	record BloodCleared() implements ChatEvent {}

	/**
	 * A "[BOSS]" line from any speaker other than The Watcher. The tracker decides whether it is this floor's boss
	 * ({@code Floor.bossNames()}), so the parser stays floor-agnostic. {@code text} is what follows "speaker: ", stripped.
	 */
	record BossDialogue(String boss, String text) implements ChatEvent {
		/** A line whose words don't matter (the boss bar, tests). */
		public BossDialogue(String boss) {
			this(boss, "");
		}
	}

	/**
	 * Score screen. Score and rank are present on the "Team Score" line, empty on the others (title, "EXTRA STATS").
	 * {@code won} only on "☠ Defeated ... in ...": a lost run has a score screen too.
	 */
	record RunEnded(OptionalInt score, Optional<String> rank, boolean won) implements ChatEvent {
		/** A line that doesn't say whether the run was won. */
		public RunEnded(OptionalInt score, Optional<String> rank) {
			this(score, rank, false);
		}
	}

	/** A Wither or Blood key was picked up. {@code player} is empty for the "A ... was picked up!" form. */
	record KeyPickedUp(KeyType key, Optional<String> player) implements ChatEvent {}

	/**
	 * "RIGHT CLICK on a WITHER door to open it. This key can only be used to open 1 door!": the party holds a key.
	 * Comes with a pickup, beside or instead of the line naming the player.
	 */
	record KeyUsable(KeyType key) implements ChatEvent {}

	/** " ☠ Name was killed by X and became a ghost." (the last part may be missing). {@code player} is "You" for the local player. */
	record PlayerDied(String player, String cause) implements ChatEvent {}

	/**
	 * A party member's mod announced the Mimic kill in party chat ("Party > [MVP+] Steve: Mimic killed!"); Hypixel
	 * prints no line of its own for a kill. {@code player} is the announcer, or "You" after charming it, which does
	 * have a line.
	 */
	record MimicKilled(String player) implements ChatEvent {}

	/** Floor 7, Maxor's phase: {@code player} took an Energy Crystal. {@code player} may be "You". */
	record CrystalPickedUp(String player) implements ChatEvent {}

	/** Floor 7, Maxor's phase: {@code player} put their Energy Crystal in place. {@code player} may be "You". */
	record CrystalPlaced(String player) implements ChatEvent {}

	/** Floor 7, Maxor's phase: the game's own count of crystals in place (subtitle "1/2 Energy Crystals are now active!"). */
	record CrystalsActive(int count) implements ChatEvent {}

	/**
	 * Floor 7, Goldor's phase: {@code player} did one of the section's tasks, and the game's own count after it:
	 * "Steve activated a terminal! (3/7)". {@code 1 <= done <= total}.
	 */
	record SectionTask(String player, TaskKind kind, int done, int total) implements ChatEvent {}

	/** Goldor's phase: "The gate will open in 5 seconds!" */
	record GateOpening() implements ChatEvent {}

	/** Goldor's phase: "The gate has been destroyed!", the way to the next section is free. */
	record GateDestroyed() implements ChatEvent {}

	/** Goldor's phase: "The Core entrance is opening!", all four sections are done. */
	record CoreOpening() implements ChatEvent {}

	/** "Your Bonzo's Mask saved your life!": the local player would have died, and {@code by} is on cooldown now. */
	record LifeSaved(SecondLife by) implements ChatEvent {}

	enum KeyType { WITHER, BLOOD }

	enum TaskKind { TERMINAL, DEVICE, LEVER }
}
