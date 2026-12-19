package dev.dungeonkit.core.hud;

/**
 * Whether the game draws its sidebar in a dungeon, and whether our panels make room for it (docs/DESIGN.md "Type and spacing"). Two texts over
 * each other help nobody, so one of them goes: the sidebar, because our panels say most of what it says; only in the
 * Wither King's phase the panels on it, because it lists the living dragons with their health and nothing of ours does.
 *
 * <p>Nothing flickers: a sidebar that was covered comes back only once it has been clear for {@link #BACK_MS}, however
 * often a panel came and went or changed its size; and the room the panels leave free in the last phase only grows.
 */
public final class SidebarRule {
	/** The option "Hide sidebar". */
	public enum Hide {
		IF_COVERED, NEVER, IN_RUNS
	}

	/** How long no panel may lie on a hidden sidebar before it is drawn again. */
	public static final long BACK_MS = 1_000;

	private boolean hidden;
	private long coveredAt;
	/** The largest the sidebar was in this last phase; {@code null} while no panel has to make room. */
	private SidebarSize room;

	/**
	 * Once per frame.
	 *
	 * @param size    the sidebar, {@code null} if there is none
	 * @param dragons it is the Wither King's phase
	 * @param covered a panel lies on it
	 */
	public void update(Hide hide, SidebarSize size, boolean inDungeon, boolean dragons, boolean covered, long now) {
		room = inDungeon && dragons && hide == Hide.IF_COVERED && size != null ? size.or(room) : null;
		if (!inDungeon || hide == Hide.NEVER || room != null) {
			hidden = false;
		} else if (hide == Hide.IN_RUNS) {
			hidden = true;
			coveredAt = now - BACK_MS; // choosing another setting shows at once what it does
		} else if (covered) {
			hidden = true;
			coveredAt = now;
		} else if (now - coveredAt >= BACK_MS) {
			hidden = false;
		}
	}

	/** The game's sidebar isn't drawn. */
	public boolean hidden() {
		return hidden;
	}

	/** What the panels have to leave free: one that lies on it isn't drawn. {@code null} for nothing. */
	public SidebarSize room() {
		return room;
	}
}
