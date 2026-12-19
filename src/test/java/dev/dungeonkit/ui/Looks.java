package dev.dungeonkit.ui;

import java.util.List;

/**
 * Looks for parameterized tests, now that {@link Look} isn't an enum: {@code @MethodSource("dev.dungeonkit.ui.Looks#themes")}
 * for each built-in theme as it starts (Competitive with its background), {@code #all} with Competitive's bare look, too.
 */
public final class Looks {
	private Looks() {}

	public static List<Look> themes() {
		return List.of(Look.CRYPTLIGHT, Look.ORBIT, Look.VIGIL, Look.COMPETITIVE);
	}

	public static List<Look> all() {
		return List.of(Look.CRYPTLIGHT, Look.ORBIT, Look.VIGIL, Look.COMPETITIVE, Look.COMPETITIVE_BARE);
	}
}
