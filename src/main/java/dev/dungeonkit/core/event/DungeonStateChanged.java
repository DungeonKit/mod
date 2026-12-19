package dev.dungeonkit.core.event;

import dev.dungeonkit.core.dungeon.DungeonState;

/** The tracker's snapshot changed. {@code previous} and {@code current} are never equal. */
public record DungeonStateChanged(DungeonState previous, DungeonState current) {}
