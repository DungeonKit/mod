package dev.dungeonkit.core.deaths;

import dev.dungeonkit.core.dungeon.DungeonState;
import dev.dungeonkit.core.model.PartyMember;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.function.Supplier;

/**
 * Notices teammates who are back: the tab list showed them dead and now shows their class again. Someone missing from the
 * tab list, because they left or the read was incomplete, is neither. Never names the local player.
 */
public final class Revives {
	private final Supplier<String> localPlayer;
	private final Set<String> dead = new HashSet<>();

	public Revives(Supplier<String> localPlayer) {
		this.localPlayer = localPlayer;
	}

	/** Takes every published state; returns who came back with this one, in tab order. Only during a run. */
	public List<String> update(DungeonState s) {
		if (!s.runActive()) {
			dead.clear();
			return List.of();
		}
		List<String> back = List.of();
		for (PartyMember m : s.party()) {
			if (m.dead()) {
				dead.add(m.name());
			} else if (m.dungeonClass().isPresent() && dead.remove(m.name()) && !m.name().equals(localPlayer.get())) {
				if (back.isEmpty()) back = new ArrayList<>();
				back.add(m.name());
			}
		}
		return back;
	}

	/** Forgets who was dead: another run, or nobody was watching for a while. */
	public void reset() {
		dead.clear();
	}
}
