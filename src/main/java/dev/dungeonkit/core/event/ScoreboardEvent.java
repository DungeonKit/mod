package dev.dungeonkit.core.event;

import dev.dungeonkit.core.parse.ScoreboardParser;
import java.util.List;

/**
 * The sidebar changed. Only posted while a sidebar objective exists, so a missing sidebar during world load never
 * resets a live run.
 */
public record ScoreboardEvent(String title, List<String> lines, ScoreboardParser.Info info) {
	public ScoreboardEvent {
		lines = List.copyOf(lines);
	}
}
