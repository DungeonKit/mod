package dev.dungeonkit.core.party;

import dev.dungeonkit.core.model.PartyMember;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * The party as the teammate HUD shows it. The dungeon tab replaces a dead member's class with {@code (DEAD)}, so on
 * its own a death would also lose who was the healer; the roster remembers each member's class and level from when
 * they were last seen alive this run and fills them back in while they are dead.
 *
 * <p>Fed off the render path (one call per published state). {@link #update} returns the same list instance while the
 * tab's party is unchanged, so callers can detect changes by identity.
 */
public final class PartyRoster {
	private final Map<String, PartyMember> lastAlive = new HashMap<>();
	private List<PartyMember> input = List.of();
	private List<PartyMember> merged = List.of();

	/** Takes the tab list's party; returns it with dead members' class and level filled in where known. */
	public List<PartyMember> update(List<PartyMember> party) {
		if (party.equals(input)) return merged;
		input = List.copyOf(party);
		List<PartyMember> out = new ArrayList<>(input.size());
		for (PartyMember m : input) {
			if (!m.dead()) {
				if (m.dungeonClass().isPresent()) lastAlive.put(m.name(), m);
				out.add(m);
				continue;
			}
			PartyMember known = lastAlive.get(m.name());
			if (known != null && m.dungeonClass().isEmpty()) {
				out.add(new PartyMember(m.name(), known.dungeonClass(), known.classLevel(), true));
			} else {
				out.add(m);
			}
		}
		merged = List.copyOf(out);
		return merged;
	}

	/** The last {@link #update} result. */
	public List<PartyMember> party() {
		return merged;
	}

	/** Forgets everything: call when the player leaves the dungeon or a new run starts. */
	public void reset() {
		lastAlive.clear();
		input = List.of();
		merged = List.of();
	}

	/** Members not shown as dead. */
	public static int alive(List<PartyMember> party) {
		int n = 0;
		for (PartyMember m : party) if (!m.dead()) n++;
		return n;
	}
}
