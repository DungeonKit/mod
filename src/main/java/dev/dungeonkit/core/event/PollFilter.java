package dev.dungeonkit.core.event;

import dev.dungeonkit.core.dungeon.DungeonState;
import java.util.List;
import java.util.Objects;

/**
 * Decides which polled sidebar / tab-list snapshots are worth posting. The glue polls both every few ticks; posting
 * only on change keeps the bus quiet, but a stale "last seen" value must never swallow a snapshot the tracker needs:
 * <ul>
 *   <li>A {@link WorldChangeEvent} forgets both, so the new world's lines are posted even if they match the old ones.</li>
 *   <li>A {@link DungeonStateChanged} that enters or leaves a dungeon forgets the tab list. One run can follow another
 *       between two polls, and the new one has to get the party list even if it is the same.</li>
 * </ul>
 * Accepted snapshots are copied, so the glue may pass one reusable scratch list every poll; {@link #sidebar()} and
 * {@link #tab()} return the accepted (immutable) copy for posting.
 * Not thread-safe: client thread only.
 */
public final class PollFilter {
	private String lastTitle;
	private List<String> lastSidebar;
	private List<String> lastTab;

	public PollFilter(EventBus bus) {
		bus.subscribe(WorldChangeEvent.class, e -> {
			forgetSidebar();
			forgetTab();
		});
		bus.subscribe(DungeonStateChanged.class, e -> {
			DungeonState a = e.previous(), b = e.current();
			if (a.inDungeon() != b.inDungeon()) forgetTab();
		});
	}

	/** Whether the tab list is worth reading at all: only in a dungeon, the tracker ignores it elsewhere. */
	public static boolean wantsTab(DungeonState state) {
		return state.inDungeon();
	}

	/** True (and remembers a copy) when this sidebar differs from the last one accepted. */
	public boolean sidebarChanged(String title, List<String> lines) {
		if (Objects.equals(title, lastTitle) && lines.equals(lastSidebar)) return false;
		lastTitle = title;
		lastSidebar = List.copyOf(lines);
		return true;
	}

	/** True (and remembers a copy) when this tab list differs from the last one accepted. */
	public boolean tabChanged(List<String> lines) {
		if (lines.equals(lastTab)) return false;
		lastTab = List.copyOf(lines);
		return true;
	}

	/** The last accepted sidebar lines (immutable), or null if forgotten. */
	public List<String> sidebar() {
		return lastSidebar;
	}

	/** The last accepted tab lines (immutable), or null if forgotten. */
	public List<String> tab() {
		return lastTab;
	}

	/** Forget the tab list, e.g. while it is not being polled, so the next poll is always posted. */
	public void forgetTab() {
		lastTab = null;
	}

	private void forgetSidebar() {
		lastTitle = null;
		lastSidebar = null;
	}
}
