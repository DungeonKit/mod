package dev.dungeonkit.core.party;

import dev.dungeonkit.core.model.DungeonClass;
import java.util.List;
import java.util.Optional;
import java.util.OptionalInt;

/** What one line of a party message says about who is in the party. Produced by {@link PartyChat}. */
public sealed interface PartyLine {
	/**
	 * "Party Finder > Steve joined the dungeon group! (Mage Level 35)". The level is that of the class. Both are empty for
	 * a class we don't know.
	 */
	record JoinedGroup(String name, Optional<DungeonClass> dungeonClass, OptionalInt level) implements PartyLine {}

	/** The same for another kind of group (Kuudra): nothing about a dungeon class. */
	record JoinedOtherGroup(String name) implements PartyLine {}

	/** These are in the party; nothing is said about their classes. */
	record InParty(List<String> names) implements PartyLine {}

	/** The same, from {@code /p list}: nobody has just come. */
	record Listed(List<String> names) implements PartyLine {}

	/** These are not in the party any more. */
	record Left(List<String> names) implements PartyLine {}

	/** Offline, with a few minutes to come back before they are removed; or back online. */
	record Connection(String name, boolean online) implements PartyLine {}

	/** The local player went into somebody's party, so whatever was known is about another one. */
	record Entered(String leader) implements PartyLine {}

	/** The local player is in no party. */
	record Gone() implements PartyLine {}

	/** First line of {@code /p list}: everybody is named in the lines after it. */
	record ListStarts() implements PartyLine {}
}
