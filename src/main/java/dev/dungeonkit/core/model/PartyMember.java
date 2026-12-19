package dev.dungeonkit.core.model;

import java.util.Optional;
import java.util.OptionalInt;

/**
 * One teammate as shown in the dungeon tab list.
 *
 * @param name        Minecraft username
 * @param dungeonClass class, empty when the tab only says DEAD or the class is unknown
 * @param classLevel  class level, empty when not shown
 * @param dead        true when the tab shows {@code (DEAD)}
 */
public record PartyMember(String name, Optional<DungeonClass> dungeonClass, OptionalInt classLevel, boolean dead) {
	public PartyMember {
		java.util.Objects.requireNonNull(name);
		java.util.Objects.requireNonNull(dungeonClass);
		java.util.Objects.requireNonNull(classLevel);
	}
}
