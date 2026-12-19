package dev.dungeonkit.core.model;

import java.util.Optional;
import java.util.Set;

/**
 * A Catacombs floor. Entrance is number 0 (normal mode only); F1–F7 and M1–M7 otherwise.
 */
public record Floor(boolean master, int number) {
	public static final Floor ENTRANCE = new Floor(false, 0);

	public Floor {
		if (number < 0 || number > 7) throw new IllegalArgumentException("floor out of range: " + number);
		if (master && number == 0) throw new IllegalArgumentException("there is no Master Mode entrance");
	}

	/** Parses the short code Hypixel uses in "The Catacombs (F7)": {@code E}, {@code F1}–{@code F7}, {@code M1}–{@code M7}. */
	public static Optional<Floor> parse(String code) {
		if (code == null) return Optional.empty();
		String c = code.strip().toUpperCase(java.util.Locale.ROOT);
		if (c.equals("E")) return Optional.of(ENTRANCE);
		if (c.length() != 2) return Optional.empty();
		char mode = c.charAt(0);
		char digit = c.charAt(1);
		if ((mode != 'F' && mode != 'M') || digit < '1' || digit > '7') return Optional.empty();
		return Optional.of(new Floor(mode == 'M', digit - '0'));
	}

	private static final Set<String> F7_BOSSES = Set.of("Maxor", "Storm", "Goldor", "Necron");
	private static final Set<String> M7_BOSSES = Set.of("Maxor", "Storm", "Goldor", "Necron", "Wither King");

	/**
	 * The {@code [BOSS]} speakers whose first line means the party has entered this floor's boss room. Master Mode
	 * uses the same bosses as its normal floor, plus the Wither King on M7. Empty for the Entrance, whose only
	 * {@code [BOSS]} speaker is The Watcher; callers treat empty as "unknown" and fall back to a looser rule.
	 * Names as in the first lines NoammAddons waits for (features/impl/visual/RunSplits.kt).
	 */
	public Set<String> bossNames() {
		return switch (number) {
			case 1 -> Set.of("Bonzo");
			case 2 -> Set.of("Scarf");
			case 3 -> Set.of("The Professor");
			case 4 -> Set.of("Thorn");
			case 5 -> Set.of("Livid");
			case 6 -> Set.of("Sadan");
			case 7 -> master ? M7_BOSSES : F7_BOSSES;
			default -> Set.of();
		};
	}

	/** Whether a Mimic can be in the dungeon: from floor 6 on, as other dungeon mods count it. */
	public boolean hasMimic() {
		return number >= 6;
	}

	/** Short label, e.g. "F7", "M3", "E". */
	public String code() {
		if (number == 0) return "E";
		return (master ? "M" : "F") + number;
	}

	@Override
	public String toString() {
		return code();
	}
}
