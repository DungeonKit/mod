package dev.dungeonkit.core.party;

import dev.dungeonkit.core.model.DungeonClass;
import dev.dungeonkit.core.text.Text;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.OptionalInt;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Reads the server's messages about the party. Not part of {@code ChatParser}: one message can have several lines (a rule
 * above and below, or the whole party list), and the dungeon tracker has no use for them.
 */
// Ported from NoammAddons (CC0): utils/PartyUtils.kt and features/impl/dungeon/PartyFinder.kt (the patterns)
public final class PartyChat {
	private static final String NAME = "(?:\\[[^\\]]+\\] )?(\\w{1,16})";

	private static final Pattern FINDER = line("Party Finder > " + NAME + " joined the (dungeon )?group! \\((.+)\\)");
	private static final Pattern CLASS_LEVEL = line("(\\w+) Level (\\d{1,3})");
	private static final Pattern JOINED = line(NAME + " joined the party\\.");
	private static final Pattern PARTYING_WITH = line("You'll be partying with: (.+)");
	private static final Pattern ENTERED = line("You have joined " + NAME + "(?:'s?)? party!");
	private static final Pattern LEFT = line(NAME + " (?:has left the party|has been removed from the party"
			+ "|was removed from (?:the|your) party because they disconnected)\\.");
	private static final Pattern KICKED_OFFLINE = line("Kicked (.+) because they were offline\\.");
	private static final Pattern LEADER_LEFT = line("The party was transferred to " + NAME + " because " + NAME + " left");
	private static final Pattern DISCONNECTED = line("(?:The party leader,? )?" + NAME
			+ " has disconnected, they have \\d+ minutes? to rejoin before (?:they are removed from the party|the party is disbanded)\\.");
	private static final Pattern REJOINED = line("(?:The party leader,? )?" + NAME + " has rejoined\\.");
	private static final Pattern DISBANDED = line(NAME + " has disbanded the party!");
	private static final Pattern KICKED = line("You have been kicked from the party by " + NAME);
	private static final String DISBANDED_PREFIX = "The party was disbanded because ";
	private static final Set<String> NO_PARTY = Set.of("You left the party.", "You are not in a party right now.",
			"You are not currently in a party.", "You are not in a party.");
	private static final Pattern LIST_HEADER = line("Party Members \\(\\d+\\)");
	private static final Pattern LIST_ENTRY = line("Party (?:Leader|Moderators|Members): (.+)");

	/** Between the names of a list: a comma, or the dot that says who is online. */
	private static final Pattern SEPARATOR = Pattern.compile("\\s*[,●]\\s*");
	private static final Pattern ONE_NAME = line(NAME);

	private PartyChat() {}

	private static Pattern line(String pattern) {
		return Pattern.compile("^" + pattern + "$");
	}

	/** What each line of {@code message} says, in order; empty for any other message. */
	public static List<PartyLine> parse(String message) {
		List<PartyLine> out = new ArrayList<>(0);
		message.lines().map(Text::cleanLine).forEach(l -> {
			PartyLine said = parseLine(l);
			if (said != null) out.add(said);
		});
		return out;
	}

	private static PartyLine parseLine(String line) {
		Matcher m;
		if (NO_PARTY.contains(line) || line.startsWith(DISBANDED_PREFIX) || DISBANDED.matcher(line).matches()
				|| KICKED.matcher(line).matches()) {
			return new PartyLine.Gone();
		}
		if ((m = FINDER.matcher(line)).matches()) {
			return m.group(2) == null ? new PartyLine.JoinedOtherGroup(m.group(1)) : group(m.group(1), m.group(3));
		}
		if ((m = JOINED.matcher(line)).matches()) return new PartyLine.InParty(List.of(m.group(1)));
		if ((m = PARTYING_WITH.matcher(line)).matches()) return new PartyLine.InParty(names(m.group(1)));
		if ((m = ENTERED.matcher(line)).matches()) return new PartyLine.Entered(m.group(1));
		if ((m = LEFT.matcher(line)).matches()) return new PartyLine.Left(List.of(m.group(1)));
		if ((m = KICKED_OFFLINE.matcher(line)).matches()) return new PartyLine.Left(names(m.group(1)));
		if ((m = LEADER_LEFT.matcher(line)).matches()) return new PartyLine.Left(List.of(m.group(2)));
		if ((m = DISCONNECTED.matcher(line)).matches()) return new PartyLine.Connection(m.group(1), false);
		if ((m = REJOINED.matcher(line)).matches()) return new PartyLine.Connection(m.group(1), true);
		if (LIST_HEADER.matcher(line).matches()) return new PartyLine.ListStarts();
		if ((m = LIST_ENTRY.matcher(line)).matches()) return new PartyLine.Listed(names(m.group(1)));
		return null;
	}

	private static PartyLine group(String name, String detail) {
		Matcher m = CLASS_LEVEL.matcher(detail);
		Optional<DungeonClass> cls = m.matches() ? DungeonClass.parse(m.group(1)) : Optional.empty();
		return new PartyLine.JoinedGroup(name, cls,
				cls.isPresent() ? OptionalInt.of(Integer.parseInt(m.group(2))) : OptionalInt.empty());
	}

	private static List<String> names(String list) {
		List<String> out = new ArrayList<>();
		for (String entry : SEPARATOR.split(list)) {
			Matcher m = ONE_NAME.matcher(entry.strip());
			if (m.matches()) out.add(m.group(1));
		}
		return List.copyOf(out);
	}
}
