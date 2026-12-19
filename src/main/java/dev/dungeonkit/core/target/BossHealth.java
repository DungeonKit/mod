package dev.dungeonkit.core.target;

import dev.dungeonkit.core.model.Floor;
import java.util.Optional;

/**
 * A boss's health from its boss bar: the bar gives only a share (0..1), so the maximum comes from a table of the bosses whose
 * maximum is known, and the health is that share of it. Bars of other bosses give no target.
 *
 * <p>The maxima are ported from NoammAddons {@code features/impl/dungeon/BossBarHealth.kt} (CC0): The Watcher 8 + floor
 * number, Thorn 4 (Master Mode 6), Maxor 100M (800M), Storm 400M (1B), Goldor 750M (1.2B), Necron 1B (1.4B). As there, the
 * name must be the whole bar, after formatting codes are gone; what stands round it that is no letter doesn't count (spaces, and
 * marks like {@code ﴾ Wither King ﴿}, as our staged bar writes it).
 */
public final class BossHealth {
	private BossHealth() {}

	private static final String[] NAMES = {"The Watcher", "Thorn", "Maxor", "Storm", "Goldor", "Necron"};

	/** The boss's maximum health on {@code floor} (empty: unknown floor), or {@code -1} when the bar is no boss we know. */
	public static long max(String barName, Optional<Floor> floor) {
		if (barName == null) return -1;
		boolean master = floor.map(Floor::master).orElse(false);
		return switch (name(barName)) {
			case "The Watcher" -> 8 + floor.map(Floor::number).orElse(0);
			case "Thorn" -> master ? 6 : 4;
			case "Maxor" -> master ? 800_000_000L : 100_000_000L;
			case "Storm" -> master ? 1_000_000_000L : 400_000_000L;
			case "Goldor" -> master ? 1_200_000_000L : 750_000_000L;
			case "Necron" -> master ? 1_400_000_000L : 1_000_000_000L;
			default -> -1;
		};
	}

	/**
	 * The boss of a bar that is {@code progress} full (0..1, clamped), or {@code null} when its maximum is unknown. Its id is
	 * negative and the same for every bar of that boss, so the card doesn't take a bar that moves for a new target.
	 */
	public static Target of(String barName, float progress, Optional<Floor> floor) {
		long max = max(barName, floor);
		if (max < 0) return null;
		String name = name(barName);
		double share = Float.isNaN(progress) ? 0 : Math.clamp(progress, 0f, 1f);
		long health = Math.round(share * max);
		return new Target(id(name), TargetKind.BOSS, name, health, max);
	}

	/** The bar without what stands round the name that is no letter. */
	static String name(String bar) {
		int from = 0, to = bar.length();
		while (from < to && !Character.isLetter(bar.charAt(from))) from++;
		while (to > from && !Character.isLetter(bar.charAt(to - 1))) to--;
		return bar.substring(from, to);
	}

	/** {@code -1} for the first boss of the table, {@code -2} for the second, and so on. */
	static int id(String name) {
		for (int i = 0; i < NAMES.length; i++) {
			if (NAMES[i].equals(name)) return -1 - i;
		}
		throw new IllegalArgumentException(name);
	}
}
