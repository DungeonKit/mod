package dev.dungeonkit.core.dungeon;

import dev.dungeonkit.core.model.BossPhase;
import dev.dungeonkit.core.model.DungeonClass;
import dev.dungeonkit.core.model.Floor;
import dev.dungeonkit.core.model.PartyMember;
import dev.dungeonkit.core.model.Puzzle;
import dev.dungeonkit.core.text.TimeFormat;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.OptionalDouble;
import java.util.OptionalInt;

/**
 * Turns a {@link DungeonState} into label/value rows for debug output. Unknown values are {@link #UNKNOWN}, never 0
 * (docs/DESIGN.md "Preview"); labels are sentence case.
 */
public final class StateReport {
	public static final String UNKNOWN = "—";

	private StateReport() {}

	public record Row(String label, String value) {}

	public static List<Row> rows(DungeonState s) {
		List<Row> rows = new ArrayList<>();
		rows.add(new Row("Location", location(s)));
		if (!s.inDungeon()) return rows;
		rows.add(new Row("Phase", phase(s.phase())));
		rows.add(new Row("Class", s.localClass().map(DungeonClass::displayName).orElse(UNKNOWN)));
		rows.add(new Row("Time", time(s.elapsedSeconds())));
		rows.add(new Row("Cleared", cleared(s)));
		rows.add(new Row("Secrets", secrets(s.secretsFound(), s.secretsPercent())));
		rows.add(new Row("Crypts", count(s.crypts())));
		rows.add(new Row("Deaths", count(s.deaths())));
		rows.add(new Row("Puzzles", puzzles(s)));
		rows.add(new Row("Keys", "wither " + s.witherKeysPicked() + ", blood " + (s.bloodKeyPicked() ? "yes" : "no")));
		rows.add(new Row("Blood", blood(s)));
		rows.add(new Row("Boss", boss(s)));
		rows.add(new Row("Score", score(s)));
		rows.add(new Row("Party", party(s.party())));
		return rows;
	}

	static String location(DungeonState s) {
		if (s.inDungeon()) return "Dungeon " + s.floor().map(Floor::code).orElse(UNKNOWN);
		return s.inSkyblock() ? "SkyBlock" : "Not in SkyBlock";
	}

	/**
	 * Player-facing phase name, the same on every surface (Run overview, {@code /dk debug state}): Waiting, Clear, Boss,
	 * Done; {@link #UNKNOWN} outside a run. "Clear" and not "Clearing", because beside "10:00" on the Run panel there is room for 30 px.
	 */
	public static String phase(RunPhase p) {
		return switch (p) {
			case NONE -> UNKNOWN;
			case LOBBY -> "Waiting";
			case CLEARING -> "Clear";
			case BOSS -> "Boss";
			case END -> "Done";
		};
	}

	/** {@code m:ss}, or {@code h:mm:ss} from an hour up. */
	public static String time(OptionalInt seconds) {
		return seconds.isPresent() ? TimeFormat.seconds(seconds.getAsInt()) : UNKNOWN;
	}

	public static String percent(OptionalInt p) {
		return p.isPresent() ? p.getAsInt() + "%" : UNKNOWN;
	}

	public static String count(OptionalInt c) {
		return c.isPresent() ? Integer.toString(c.getAsInt()) : UNKNOWN;
	}

	public static String secrets(OptionalInt found, OptionalDouble pct) {
		if (found.isEmpty() && pct.isEmpty()) return UNKNOWN;
		String f = found.isPresent() ? Integer.toString(found.getAsInt()) : UNKNOWN;
		return f + secretsSuffix(pct);
	}

	/** What follows the found count: " (34%)", one decimal under 10% (" (6.5%)"), or nothing without a percentage. */
	private static String secretsSuffix(OptionalDouble pct) {
		if (pct.isEmpty()) return "";
		double p = pct.getAsDouble();
		String ps = p < 10 ? String.format(Locale.ROOT, "%.1f%%", p) : Math.round(p) + "%";
		return " (" + ps + ")";
	}

	/** "42%, 12 rooms". */
	private static String cleared(DungeonState s) {
		String percent = percent(s.clearedPercent());
		return s.completedRooms().isEmpty() ? percent : percent + ", " + s.completedRooms().getAsInt() + " rooms";
	}

	/** With whether the sidebar's percentage has the blood room in it yet, as the score estimate goes by that. */
	private static String blood(DungeonState s) {
		if (s.bloodCleared()) return s.bloodRoomCounted() ? "cleared, room counted" : "cleared, room not counted yet";
		return s.bloodOpened() ? "opened" : "closed";
	}

	/** Who it is, and once the run is over whether it was won: "Maxor, now Necron, defeated". */
	static String boss(DungeonState s) {
		if (s.phase() != RunPhase.END) return bossName(s);
		String end = s.won() ? "defeated" : "not defeated";
		return s.boss().isEmpty() ? end : bossName(s) + ", " + end;
	}

	/** The first boss to speak, then the floor 7 phase once it has moved past them: "Maxor, now Storm". */
	private static String bossName(DungeonState s) {
		if (s.boss().isEmpty()) return UNKNOWN;
		String first = s.boss().get();
		return s.bossPhase().map(BossPhase::speaker).filter(p -> !p.equals(first)).map(p -> first + ", now " + p)
				.orElse(first);
	}

	static String puzzles(DungeonState s) {
		if (s.puzzles().isEmpty()) return count(s.puzzleCount());
		StringBuilder b = new StringBuilder();
		for (Puzzle p : s.puzzles()) {
			if (!b.isEmpty()) b.append(", ");
			b.append(p.name()).append(' ').append(switch (p.state()) {
				case PENDING -> "…";
				case SOLVED -> "✔";
				case FAILED -> "✖";
			});
		}
		return b.toString();
	}

	static String score(DungeonState s) {
		if (s.score().isEmpty()) return UNKNOWN;
		Optional<String> rank = s.scoreRank();
		return s.score().getAsInt() + rank.map(r -> " (" + r + ")").orElse("");
	}

	static String party(List<PartyMember> party) {
		if (party.isEmpty()) return UNKNOWN;
		StringBuilder b = new StringBuilder();
		for (PartyMember m : party) {
			if (!b.isEmpty()) b.append(", ");
			b.append(m.name());
			m.dungeonClass().ifPresent(c -> b.append(' ').append(c.displayName()));
			if (m.dead()) b.append(" (dead)");
		}
		return b.toString();
	}
}
