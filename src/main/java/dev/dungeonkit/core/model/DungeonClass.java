package dev.dungeonkit.core.model;

import java.util.Locale;
import java.util.Optional;

public enum DungeonClass {
	HEALER("Healer"),
	MAGE("Mage"),
	BERSERK("Berserk"),
	ARCHER("Archer"),
	TANK("Tank");

	private final String displayName;

	DungeonClass(String displayName) {
		this.displayName = displayName;
	}

	public String displayName() {
		return displayName;
	}

	/** "H" for Healer; no two classes share one. */
	public String letter() {
		return displayName.substring(0, 1);
	}

	/** Parses a class name as shown in the tab list or chat ("Mage", "Berserker", case-insensitive). */
	public static Optional<DungeonClass> parse(String s) {
		if (s == null) return Optional.empty();
		return switch (s.strip().toLowerCase(Locale.ROOT)) {
			case "healer" -> Optional.of(HEALER);
			case "mage" -> Optional.of(MAGE);
			case "berserk", "berserker" -> Optional.of(BERSERK);
			case "archer" -> Optional.of(ARCHER);
			case "tank" -> Optional.of(TANK);
			default -> Optional.empty();
		};
	}
}
