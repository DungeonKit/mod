package dev.dungeonkit.core.target;

import dev.dungeonkit.core.mobs.StarredName;
import dev.dungeonkit.core.model.DungeonClass;
import dev.dungeonkit.core.model.PartyMember;
import java.util.Objects;

/**
 * What the target card is about: the entity id it came from (so the same mob looked at again is not a new target), its
 * kind, its name as parsed, its health ({@code -1} when unknown) and maximum ({@code -1} when unknown), and for a
 * teammate a short line with class and level ({@code null} otherwise) and the class ({@code null} when unknown or not a teammate).
 */
public record Target(int id, TargetKind kind, String name, long health, long max, String detail, DungeonClass dungeonClass) {
	public Target {
		Objects.requireNonNull(kind);
		Objects.requireNonNull(name);
	}

	/** Anything but a teammate. */
	public Target(int id, TargetKind kind, String name, long health, long max) {
		this(id, kind, name, health, max, null, null);
	}

	/** A marked mob from its parsed name tag. */
	public static Target mob(int id, StarredName.Tag tag) {
		return new Target(id, TargetKind.of(tag.kind()), tag.name(), tag.health(), tag.max());
	}

	/** A teammate as the tab list has them; health from the game when known ({@code -1} otherwise). */
	public static Target teammate(int id, PartyMember m, long health, long max) {
		StringBuilder d = new StringBuilder();
		m.dungeonClass().ifPresent(c -> d.append(c.displayName()));
		if (m.classLevel().isPresent()) {
			if (!d.isEmpty()) d.append(' ');
			d.append(m.classLevel().getAsInt());
		}
		if (m.dead()) {
			if (!d.isEmpty()) d.append(", ");
			d.append("dead");
		}
		return new Target(id, TargetKind.TEAMMATE, m.name(), m.dead() ? 0 : health, max, d.isEmpty() ? null : d.toString(),
				m.dungeonClass().orElse(null));
	}

	/** Whether the health is known. */
	public boolean healthKnown() {
		return health >= 0;
	}

	/** Share of health left, 0..1, or {@code -1} when health or maximum is unknown. */
	public double fraction() {
		if (health < 0 || max <= 0) return -1;
		return Math.clamp(health / (double) max, 0.0, 1.0);
	}

	/** Whether the target is dead (its tag reads 0). */
	public boolean dead() {
		return health == 0;
	}
}
