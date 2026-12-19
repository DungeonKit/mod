package dev.dungeonkit.core.party;

import dev.dungeonkit.core.model.DungeonClass;
import dev.dungeonkit.core.model.PartyMember;
import java.util.ArrayList;
import java.util.Collection;
import java.util.EnumSet;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.OptionalInt;
import java.util.Set;
import java.util.function.Supplier;

/**
 * The party before a run, put together from chat ({@link PartyLine}); {@link PartyRoster} is the one in a run. It knows
 * only whom a line named: who was there before the local player came has none, so {@link #missing} answers only for five
 * known classes. After a run it knows everybody, because the dungeon's tab list names them ({@link #seenInRun}).
 *
 * <p>A class is the one last seen. Who swaps it between two runs is listed with the old one until then.
 *
 * <p>A "left" line that was missed shows when one more joins than a dungeon party holds. Nobody can tell who it was, so the
 * list starts again with the one who joined.
 */
public final class PartyLineup {
	/** Players in a full dungeon party. */
	public static final int FULL = 5;

	/** @param online false while the party waits for them to come back */
	public record Member(String name, Optional<DungeonClass> dungeonClass, OptionalInt level, boolean online) {
		private Member online(boolean now) {
			return now == online ? this : new Member(name, dungeonClass, level, now);
		}
	}

	private final Supplier<String> localPlayer;
	/** By lower-case name, in the order they came. */
	private final Map<String, Member> members = new LinkedHashMap<>();
	/** Everybody of this party whose class was seen, also who left or is being listed again. */
	private final Map<String, Member> seen = new HashMap<>();
	/** Who left since the dungeon was entered: its tab list may go on naming them. */
	private final Set<String> leftInRun = new HashSet<>();
	private int version;

	/** @param localPlayer the player's own username */
	public PartyLineup(Supplier<String> localPlayer) {
		this.localPlayer = localPlayer;
	}

	/** Takes one line. Returns whether somebody came or went, which is when the lineup is worth another look. */
	public boolean onLine(PartyLine line) {
		Set<String> before = Set.copyOf(members.keySet());
		List<Member> was = List.copyOf(members.values());
		switch (line) {
			case PartyLine.JoinedGroup j -> {
				if (isLocal(j.name())) clear(); // the local player's own line: this is another party
				join(new Member(j.name(), j.dungeonClass(), j.level(), true));
				if (others() >= FULL) {
					Member last = members.get(key(j.name()));
					clear();
					join(last);
				}
			}
			case PartyLine.JoinedOtherGroup j -> {
				if (isLocal(j.name())) clear();
				join(nameOnly(j.name()));
			}
			case PartyLine.InParty in -> in.names().forEach(n -> join(nameOnly(n)));
			case PartyLine.Listed l -> l.names().forEach(n -> join(nameOnly(n)));
			case PartyLine.Left l -> {
				if (l.names().stream().anyMatch(this::isLocal)) {
					clear();
				} else {
					for (String n : l.names()) {
						members.remove(key(n));
						leftInRun.add(key(n));
					}
				}
			}
			case PartyLine.Connection c -> {
				Member m = members.get(key(c.name()));
				if (m == null) join(nameOnly(c.name()));
				members.computeIfPresent(key(c.name()), (k, known) -> known.online(c.online()));
			}
			case PartyLine.Entered e -> {
				clear();
				join(nameOnly(e.leader()));
			}
			case PartyLine.Gone g -> clear();
			case PartyLine.ListStarts s -> members.clear();
		}
		if (!was.equals(List.copyOf(members.values()))) version++;
		return changesTheParty(line) && !before.equals(members.keySet());
	}

	/** {@code /p list} only says again who is there, and somebody offline is still in the party. */
	private static boolean changesTheParty(PartyLine line) {
		return !(line instanceof PartyLine.ListStarts || line instanceof PartyLine.Listed || line instanceof PartyLine.Connection);
	}

	/** The party enters a dungeon: whoever leaves from now on may stay in its tab list. */
	public void dungeonEntered() {
		leftInRun.clear();
	}

	/** The tab list of a run: everybody's class, also of those no line named. Nothing without a party: then it was a random team. */
	public void seenInRun(Collection<PartyMember> tab) {
		if (members.isEmpty()) return;
		List<Member> was = List.copyOf(members.values());
		List<Member> there = new ArrayList<>();
		for (PartyMember p : tab) {
			if (p.dungeonClass().isEmpty() || leftInRun.contains(key(p.name()))) continue;
			Member known = members.get(key(p.name()));
			Member m = new Member(p.name(), p.dungeonClass(), p.classLevel(), known == null || known.online());
			there.add(m);
			join(m);
		}
		if (others() >= FULL) { // a "left" line was missed, and here it is known who is there
			members.clear();
			there.forEach(this::join);
		}
		if (!was.equals(List.copyOf(members.values()))) version++;
	}

	/** Adds or updates; a name without a class keeps the one seen before. */
	private void join(Member m) {
		String key = key(m.name());
		leftInRun.remove(key);
		if (m.dungeonClass().isPresent()) seen.put(key, m);
		Member known = seen.get(key);
		members.put(key, known == null ? m : known.online(m.online()));
	}

	private void clear() {
		members.clear();
		seen.clear();
		leftInRun.clear();
	}

	private static Member nameOnly(String name) {
		return new Member(name, Optional.empty(), OptionalInt.empty(), true);
	}

	private static String key(String name) {
		return name.toLowerCase(Locale.ROOT);
	}

	private boolean isLocal(String name) {
		return name.equalsIgnoreCase(localPlayer.get());
	}

	/** Members without the local player, who is always one more. */
	private int others() {
		String local = localPlayer.get();
		return members.size() - (local != null && members.containsKey(key(local)) ? 1 : 0);
	}

	/** Changes whenever {@link #members} does. */
	public int version() {
		return version;
	}

	/** In the order they came. The local player is left out until their class is known: they know it themselves. */
	public List<Member> members() {
		return members.values().stream().filter(m -> m.dungeonClass().isPresent() || !isLocal(m.name())).toList();
	}

	/** Members whose class is known. */
	public static int known(List<Member> members) {
		return (int) members.stream().filter(m -> m.dungeonClass().isPresent()).count();
	}

	/** How many of them play {@code cls}. */
	public static int playing(List<Member> members, DungeonClass cls) {
		return (int) members.stream().filter(m -> m.dungeonClass().orElse(null) == cls).count();
	}

	/** The classes nobody plays; empty unless all five are known. */
	public static List<DungeonClass> missing(List<Member> members) {
		if (members.size() != FULL || known(members) != FULL) return List.of();
		EnumSet<DungeonClass> left = EnumSet.allOf(DungeonClass.class);
		members.forEach(m -> left.remove(m.dungeonClass().orElseThrow()));
		return List.copyOf(left);
	}
}
