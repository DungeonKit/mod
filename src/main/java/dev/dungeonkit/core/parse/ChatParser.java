package dev.dungeonkit.core.parse;

import dev.dungeonkit.core.model.SecondLife;
import dev.dungeonkit.core.text.Text;
import java.util.Optional;
import java.util.OptionalInt;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** Turns one chat line (raw or stripped) into a {@link ChatEvent}, or empty if it is not dungeon-relevant. */
public final class ChatParser {
	private static final String MORT_START = "[NPC] Mort: Here, I found this map when I first entered the dungeon.";
	private static final String BLOOD_OPEN = "The BLOOD DOOR has been opened!";
	private static final String WATCHER_LAST = "[BOSS] The Watcher: That will be enough for now.";
	private static final String WATCHER_DONE = "[BOSS] The Watcher: You have proven yourself. You may pass.";
	private static final Pattern BOSS = Pattern.compile("^\\[BOSS\\] ([^:]+): ");
	private static final Pattern TEAM_SCORE = Pattern.compile("^Team Score: (\\d+) \\((S\\+|[SABCD])\\)");
	private static final Pattern KEY_BY = Pattern.compile(
			"^(?:\\[[A-Z+]+\\] )?([A-Za-z0-9_]{1,16}) has obtained (Wither|Blood) Key!$");
	private static final Pattern KEY_ANON = Pattern.compile("^An? (Wither|Blood) Key was picked up!$");
	private static final Pattern KILLED_BY = Pattern.compile(
			"^☠ ([A-Za-z0-9_]{1,16}) (?:was|were) killed by (.+?)(?: and became a ghost)?\\.$");
	private static final Pattern DIED_OTHER = Pattern.compile(
			"^☠ ([A-Za-z0-9_]{1,16}) (?!reconnected)(.+?)(?: and became a ghost)?\\.$");
	/** Comes with every key, beside the lines above. Other dungeon mods read only this one. */
	private static final Pattern KEY_USABLE = Pattern.compile(
			"^RIGHT CLICK on .*\\b(WITHER door|BLOOD DOOR) to open it\\. This key can only be used to open \\d+ doors?!$");
	/** The score screen's first lines: "Master Mode The Catacombs - Floor VII", then "☠ Defeated Necron in 5m 12s". */
	private static final Pattern FLOOR_TITLE = Pattern.compile(
			"^(?:Master Mode )?(?:The )?Catacombs - (?:Floor [IVX]{1,3}|Entrance)$");
	private static final Pattern BOSS_DEFEATED = Pattern.compile("^☠ Defeated .+ in [\\dhms ]+(?:\\(NEW RECORD!\\))?$");

	/**
	 * Party-chat Mimic announcements from teammates' mods. Several wordings are in use; the text after the name must be
	 * one of them, case-insensitive, with optional trailing "!" / "." so ordinary chat mentioning the Mimic doesn't match.
	 */
	private static final Pattern MIMIC_PARTY = Pattern.compile(
			"^Party > (?:\\[[A-Z+]+\\] )?([A-Za-z0-9_]{1,16}) ?[^:]*: "
					+ "(?i:mimic (?:killed|dead|slain|obliterated|exorcised|destroyed|annihilated|annhilated)"
					+ "|child destroyed|breefing (?:killed|dead)|\\$SKYTILS-DUNGEON-SCORE-MIMIC\\$)[!.]*$");
	private static final Pattern MIMIC_CHARMED = Pattern.compile(
			"^CHARM You charmed a Mimic and captured (?:\\d+ Shards? from it|its Shard)\\.$");

	/**
	 * Energy Crystals in Maxor's phase (floor 7). "picked up" is a chat line and the count a subtitle (both from
	 * NoammAddons); "placed" is unverified.
	 */
	private static final Pattern CRYSTAL = Pattern.compile(
			"^(?:\\[[A-Z+]+\\] )?([A-Za-z0-9_]{1,16}) (picked up|placed) an Energy Crystal!$");
	private static final Pattern CRYSTALS_ACTIVE = Pattern.compile("^([0-2])/2 Energy Crystals are now active!$");

	/**
	 * Goldor's phase (wording from NoammAddons, {@code TerminalSection.kt} and {@code F7Titles.kt}). One reads these from chat,
	 * the other from the subtitle, so both are read here; {@code core.boss.SectionTracker} counts a repeated one once.
	 */
	private static final Pattern SECTION_TASK = Pattern.compile(
			"^(?:\\[[A-Z+]+\\] )?([A-Za-z0-9_]{1,16}) (?:activated|completed) a (terminal|device|lever)! \\(([1-9])/([1-9])\\)$");
	private static final String GATE_OPENING = "The gate will open in 5 seconds!";
	private static final String GATE_DESTROYED = "The gate has been destroyed!";
	private static final String CORE_OPENING = "The Core entrance is opening!";

	/**
	 * Something saved the player (wording from NoammAddons, {@code MaskTimers.kt}). The game may put a symbol before the
	 * mask's name ("Your ⚚ Bonzo's Mask"). No colon there: that would be somebody talking.
	 */
	private static final Pattern BONZO_SAVED = Pattern.compile("^Your (?:[^:]+ )?Bonzo's Mask saved your life!$");
	private static final String SPIRIT_SAVED = "Second Wind Activated! Your Spirit Mask saved your life!";
	private static final String PHOENIX_SAVED = "Your Phoenix Pet saved you from certain death!";

	private ChatParser() {}

	public static Optional<ChatEvent> parse(String raw) {
		String line = Text.cleanLine(raw);
		if (line.isEmpty()) return Optional.empty();

		if (line.equals(MORT_START)) return Optional.of(new ChatEvent.RunStarted());
		if (line.equals(BLOOD_OPEN)) return Optional.of(new ChatEvent.BloodOpened());
		if (line.equals(WATCHER_LAST)) return Optional.of(new ChatEvent.BloodLastMobs());
		if (line.equals(WATCHER_DONE)) return Optional.of(new ChatEvent.BloodCleared());
		if (line.equals("> EXTRA STATS <")) {
			return Optional.of(new ChatEvent.RunEnded(OptionalInt.empty(), Optional.empty()));
		}
		if (line.equals(SPIRIT_SAVED)) return Optional.of(new ChatEvent.LifeSaved(SecondLife.SPIRIT_MASK));
		if (line.equals(PHOENIX_SAVED)) return Optional.of(new ChatEvent.LifeSaved(SecondLife.PHOENIX_PET));

		Matcher m;
		if (BONZO_SAVED.matcher(line).matches()) return Optional.of(new ChatEvent.LifeSaved(SecondLife.BONZO_MASK));
		if (FLOOR_TITLE.matcher(line).matches()) {
			return Optional.of(new ChatEvent.RunEnded(OptionalInt.empty(), Optional.empty()));
		}
		if (BOSS_DEFEATED.matcher(line).matches()) {
			return Optional.of(new ChatEvent.RunEnded(OptionalInt.empty(), Optional.empty(), true));
		}
		if ((m = BOSS.matcher(line)).find()) {
			String speaker = m.group(1).strip();
			if (speaker.equals("The Watcher")) return Optional.empty();
			return Optional.of(new ChatEvent.BossDialogue(speaker, line.substring(m.end()).strip()));
		}
		if ((m = TEAM_SCORE.matcher(line)).find()) {
			return Optional.of(new ChatEvent.RunEnded(OptionalInt.of(Integer.parseInt(m.group(1))),
					Optional.of(m.group(2))));
		}
		if ((m = KEY_BY.matcher(line)).matches()) {
			return Optional.of(new ChatEvent.KeyPickedUp(key(m.group(2)), Optional.of(m.group(1))));
		}
		if ((m = KEY_ANON.matcher(line)).matches()) {
			return Optional.of(new ChatEvent.KeyPickedUp(key(m.group(1)), Optional.empty()));
		}
		if ((m = KEY_USABLE.matcher(line)).matches()) {
			return Optional.of(new ChatEvent.KeyUsable(m.group(1).startsWith("WITHER") ? ChatEvent.KeyType.WITHER
					: ChatEvent.KeyType.BLOOD));
		}
		if ((m = CRYSTAL.matcher(line)).matches()) {
			return Optional.of(m.group(2).equals("placed") ? new ChatEvent.CrystalPlaced(m.group(1))
					: new ChatEvent.CrystalPickedUp(m.group(1)));
		}
		Optional<ChatEvent> progress = bossProgress(line);
		if (progress.isPresent()) return progress;
		if ((m = MIMIC_PARTY.matcher(line)).matches()) {
			return Optional.of(new ChatEvent.MimicKilled(m.group(1)));
		}
		if (MIMIC_CHARMED.matcher(line).matches()) return Optional.of(new ChatEvent.MimicKilled("You"));
		if ((m = KILLED_BY.matcher(line)).matches()) {
			return Optional.of(new ChatEvent.PlayerDied(m.group(1), m.group(2)));
		}
		if ((m = DIED_OTHER.matcher(line)).matches()) {
			return Optional.of(new ChatEvent.PlayerDied(m.group(1), m.group(2)));
		}
		return Optional.empty();
	}

	/** The small line under the screen title. Hypixel counts the Energy Crystals and the terminals there. */
	public static Optional<ChatEvent> parseSubtitle(String raw) {
		return bossProgress(Text.cleanLine(raw));
	}

	/** What the floor 7 fight says in a subtitle, and perhaps in chat too. */
	private static Optional<ChatEvent> bossProgress(String line) {
		Matcher m;
		if ((m = CRYSTALS_ACTIVE.matcher(line)).matches()) {
			return Optional.of(new ChatEvent.CrystalsActive(Integer.parseInt(m.group(1))));
		}
		if ((m = SECTION_TASK.matcher(line)).matches()) {
			int done = Integer.parseInt(m.group(3)), total = Integer.parseInt(m.group(4));
			if (done > total) return Optional.empty();
			return Optional.of(new ChatEvent.SectionTask(m.group(1), task(m.group(2)), done, total));
		}
		return switch (line) {
			case GATE_OPENING -> Optional.of(new ChatEvent.GateOpening());
			case GATE_DESTROYED -> Optional.of(new ChatEvent.GateDestroyed());
			case CORE_OPENING -> Optional.of(new ChatEvent.CoreOpening());
			default -> Optional.empty();
		};
	}

	private static ChatEvent.TaskKind task(String s) {
		return switch (s) {
			case "terminal" -> ChatEvent.TaskKind.TERMINAL;
			case "device" -> ChatEvent.TaskKind.DEVICE;
			default -> ChatEvent.TaskKind.LEVER;
		};
	}

	private static ChatEvent.KeyType key(String s) {
		return s.equals("Wither") ? ChatEvent.KeyType.WITHER : ChatEvent.KeyType.BLOOD;
	}
}
