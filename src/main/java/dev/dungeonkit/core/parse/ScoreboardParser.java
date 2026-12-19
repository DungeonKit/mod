package dev.dungeonkit.core.parse;

import dev.dungeonkit.core.model.Floor;
import dev.dungeonkit.core.text.Text;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.OptionalInt;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Reads the SkyBlock sidebar. Input: the objective title and the visible lines top to bottom, raw or already
 * stripped (they are cleaned here either way).
 */
public final class ScoreboardParser {
	private static final Pattern CATACOMBS = Pattern.compile("The Catacombs \\((E|[FM][1-7])\\)");
	private static final Pattern CLEARED = Pattern.compile("^(?:Dungeon )?Cleared: (\\d{1,3})%");
	private static final Pattern ELAPSED = Pattern.compile(
			"^Time Elapsed: (?:(\\d+)h ?)?(?:(\\d+)m ?)?(?:(\\d+)s)?$");

	private ScoreboardParser() {}

	/** What the sidebar tells us. Unknown values are empty, never 0. */
	public record Info(boolean inSkyblock, boolean inDungeon, Optional<Floor> floor,
			OptionalInt clearedPercent, OptionalInt elapsedSeconds) {
		public static final Info NONE = new Info(false, false, Optional.empty(), OptionalInt.empty(), OptionalInt.empty());
	}

	public static Info parse(String title, List<String> lines) {
		String cleanTitle = Text.cleanLine(title).toUpperCase(Locale.ROOT);
		boolean skyblock = cleanTitle.contains("SKYBLOCK");
		if (!skyblock) return Info.NONE;

		boolean dungeon = false;
		Optional<Floor> floor = Optional.empty();
		OptionalInt cleared = OptionalInt.empty();
		OptionalInt elapsed = OptionalInt.empty();
		for (String raw : lines) {
			String line = Text.cleanLine(raw);
			Matcher m = CATACOMBS.matcher(line);
			// "Queued: The Catacombs (F7)" names the floor we are waiting for, not the one we are on.
			if (m.find() && !line.contains("Queue")) {
				dungeon = true;
				floor = Floor.parse(m.group(1));
				continue;
			}
			m = CLEARED.matcher(line);
			if (m.find()) {
				cleared = OptionalInt.of(Math.min(100, Integer.parseInt(m.group(1))));
				continue;
			}
			m = ELAPSED.matcher(line);
			if (m.matches() && (m.group(1) != null || m.group(2) != null || m.group(3) != null)) {
				int h = m.group(1) == null ? 0 : Integer.parseInt(m.group(1));
				int min = m.group(2) == null ? 0 : Integer.parseInt(m.group(2));
				int s = m.group(3) == null ? 0 : Integer.parseInt(m.group(3));
				elapsed = OptionalInt.of(h * 3600 + min * 60 + s);
			}
		}
		return new Info(true, dungeon, floor, cleared, elapsed);
	}
}
