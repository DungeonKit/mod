package dev.dungeonkit.core.event;

import dev.dungeonkit.core.parse.TabListParser;
import java.util.List;

/** The tab list changed. {@code lines} are the plain display names in tab order. */
public record TabListEvent(List<String> lines, TabListParser.Info info) {
	public TabListEvent {
		lines = List.copyOf(lines);
	}
}
