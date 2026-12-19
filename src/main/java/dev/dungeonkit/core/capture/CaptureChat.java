package dev.dungeonkit.core.capture;

import dev.dungeonkit.core.parse.ChatEvent;
import dev.dungeonkit.core.parse.ChatParser;
import dev.dungeonkit.core.text.Text;
import java.util.List;
import java.util.Set;
import java.util.function.Consumer;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Stream;

/**
 * Tells game text from what people wrote, so a capture holds no conversations. A message may have several lines; one
 * private line leaves the whole message out.
 */
final class CaptureChat {
	/** Real ranks only: "[NPC] Mort" and "[BOSS] Storm" look the same but are the game speaking. */
	private static final String RANK = "\\[(?:VIP\\+?|MVP\\+{0,2}|YOUTUBE|PIG\\+*|HELPER|MOD|GM|ADMIN|OWNER|MOJANG|EVENTS|ዞ)\\]";
	private static final String NAME = "(?<name>[A-Za-z0-9_]{1,16})";
	private static final Pattern RANKED = Pattern.compile(RANK + " " + NAME);
	/** Tags the game itself speaks under. */
	private static final String GAME_TAG = "\\[(?:BOSS|NPC|STATUE|CROWD|SKULL)\\]";
	private static final Pattern GAME_SPEAKER = Pattern.compile("^" + GAME_TAG + " [^:]+:");
	/** One-word labels of game lines ("Deaths: 3"), which look like a player without a rank speaking. */
	private static final Set<String> GAME_LABELS = Set.of("Deaths", "Secrets", "Crypts", "Puzzles", "Score", "Time", "Skill",
			"Explore", "Speed", "Bonus", "Total", "Rewards", "Cooldown", "Warning", "WARNING", "Tip", "Note", "NOTE");

	/** What may stand before a name (emblems, a tag) and after it. */
	private static final String BEFORE = "(?:[^\\w\\s\\[]+ )*(?<tag>\\[[^\\]]+\\] )?";
	private static final String AFTER = "(?: [^\\w\\s:\\[]+| \\[[^\\]]+\\])*:(?: |$)";

	private static final Pattern PRIVATE = Pattern.compile("^(?:From|To) " + BEFORE + NAME + AFTER);
	private static final Pattern CHANNEL = Pattern.compile("^(?:Guild|G|Officer|O|Friend|F|Co-op|C) > ");
	private static final Pattern PARTY = Pattern.compile("^(?:Party|P) > ");
	private static final Pattern PARTY_NAME = Pattern.compile(PARTY.pattern() + BEFORE + NAME);
	private static final Pattern PARTY_FINDER = Pattern.compile("^Party Finder > " + BEFORE + NAME + " ");

	/** "[312] ✿ [MVP+] Steve ♲: ...": a level or a rank in front is enough, whatever follows up to the colon. */
	private static final Pattern RANKED_SPEECH = Pattern.compile(
			"^(?:\\[\\d+\\] |(?:[^\\w\\s\\[]+ )*" + RANK + " ).*:(?: |$)");
	/** "✿ [TAG] Steve ♲: ...", all but the name optional. */
	private static final Pattern SPEAKER = Pattern.compile("^" + BEFORE + NAME + AFTER);

	/** Messages that name people without a rank. Wording from memory and from NoammAddons {@code PartyUtils.kt}. */
	private static final List<Pattern> SOCIAL = Stream.of(
			"^" + BEFORE + NAME + " (?:joined the party|has (?:left the party|been removed from the party|disconnected"
					+ "|rejoined|invited you|disbanded the party|promoted|demoted|sent you)|was removed from|invited)\\b",
			" has (?:promoted|demoted) " + BEFORE + NAME + " to Party ",
			" invited " + BEFORE + NAME + " to the party!",
			"^The party invite to " + BEFORE + NAME + " has expired",
			"^The party leader,? " + BEFORE + NAME + " has (?:disconnected|rejoined)",
			"^Party Leader, " + BEFORE + NAME + ", summoned you",
			"^You have been kicked from the party by " + BEFORE + NAME,
			"^You have joined " + BEFORE + NAME + "'s? party",
			"^The party was transferred to " + BEFORE + NAME,
			"^The party was transferred to .* because " + BEFORE + NAME + " left",
			"^Friend request from " + BEFORE + NAME).map(Pattern::compile).toList();
	private static final Pattern NAME_LIST = Pattern.compile(
			"^(?:Party (?:Leader|Moderators|Members)|You'll be partying with): (?<list>.*)");
	private static final Pattern KICKED_OFFLINE = Pattern.compile("^Kicked (?<list>.+) because they were offline");
	private static final Pattern LIST_SEPARATOR = Pattern.compile("[^A-Za-z0-9_]+");
	private static final Pattern RANK_TAG = Pattern.compile(RANK);

	private CaptureChat() {}

	/** Whether {@code raw} may be recorded, as far as its form tells; {@link #speakers} helps with the rest. */
	static boolean keep(String raw) {
		return raw.lines().map(Text::cleanLine).allMatch(CaptureChat::keepLine);
	}

	private static boolean keepLine(String line) {
		if (PRIVATE.matcher(line).find() || CHANNEL.matcher(line).find()) return false;
		if (PARTY.matcher(line).find()) return ChatParser.parse(line).isPresent();
		return !RANKED_SPEECH.matcher(line).find();
	}

	/** Where the words start in a line the game speaks ("[BOSS] Storm: ..."), 0 for any other line. */
	static int afterGameSpeaker(String line) {
		return line.indexOf('[') >= 0 && GAME_SPEAKER.matcher(Text.cleanLine(line)).find() ? line.indexOf(':') + 1 : 0;
	}

	/**
	 * The single words in front of a colon in {@code raw}: someone without a rank talking, or the label of a game line.
	 * Only for what {@link #keep} lets through; a known name settles it, and so does {@link #isLabel}.
	 */
	static List<String> speakers(String raw) {
		return raw.lines().map(Text::cleanLine).filter(line -> !GAME_SPEAKER.matcher(line).find())
				.map(SPEAKER::matcher).filter(Matcher::find).map(m -> m.group("name")).toList();
	}

	static boolean isLabel(String word) {
		return GAME_LABELS.contains(word);
	}

	/** Passes on every player name {@code raw} gives away by its form. */
	static void names(String raw, Consumer<String> out) {
		raw.lines().map(Text::cleanLine).forEach(line -> namesInLine(line, out));
	}

	private static void namesInLine(String line, Consumer<String> out) {
		// These lines are never written, so their names would only use up numbers.
		if (PRIVATE.matcher(line).find() || CHANNEL.matcher(line).find()) return;
		Matcher ranked = RANKED.matcher(line);
		while (ranked.find()) emit(ranked.group("name"), out);
		for (Pattern p : new Pattern[] {PARTY_NAME, PARTY_FINDER}) {
			Matcher m = p.matcher(line);
			if (m.find()) emit(m.group("name"), out);
		}
		for (Pattern p : SOCIAL) {
			Matcher m = p.matcher(line);
			if (m.find()) emit(m.group("name"), out);
		}
		for (Pattern p : new Pattern[] {NAME_LIST, KICKED_OFFLINE}) {
			Matcher list = p.matcher(line);
			if (!list.find()) continue;
			String unranked = RANK_TAG.matcher(list.group("list")).replaceAll(" ");
			LIST_SEPARATOR.splitAsStream(unranked).filter(s -> !s.isEmpty()).forEach(s -> emit(s, out));
		}
		ChatEvent event = ChatParser.parse(line).orElse(null);
		switch (event) {
			case ChatEvent.KeyPickedUp e -> e.player().ifPresent(p -> emit(p, out));
			case ChatEvent.PlayerDied e -> emit(e.player(), out);
			case ChatEvent.CrystalPickedUp e -> emit(e.player(), out);
			case ChatEvent.CrystalPlaced e -> emit(e.player(), out);
			case ChatEvent.SectionTask e -> emit(e.player(), out);
			case null, default -> { }
		}
	}

	private static void emit(String name, Consumer<String> out) {
		if (!name.equals(NameMask.YOU)) out.accept(name);
	}
}
