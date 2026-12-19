package dev.dungeonkit.core.boss;

import dev.dungeonkit.core.dungeon.DungeonState;
import dev.dungeonkit.core.dungeon.RunBoundary;
import dev.dungeonkit.core.model.BossPhase;
import dev.dungeonkit.core.parse.ChatEvent;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.function.Supplier;

/**
 * The two Energy Crystals of Maxor's phase (floor 7): who carries or placed each one, how many are in place, and the
 * two moments worth an alert. Feed every published state to {@link #onState}, every chat event to {@link #onChat} and
 * the time to {@link #tick}; lines count only while the phase runs.
 *
 * <p>Three chat lines are read: picked up, placed, and the game's own count ("1/2 ... active"). Each works without the
 * others, so one missing or differently worded line doesn't break the count. When the count goes up while two players
 * carry a crystal, nobody is named until a later line settles who placed theirs.
 *
 * <p>The count is unknown after joining mid-phase (crystals may already be in place) until both crystals are accounted
 * for or the game says the count. A pickup after both were placed starts over: the laser used them up.
 */
public final class CrystalTracker {
	public static final int CRYSTALS = 2;
	/** A crystal carried for this long is late. */
	public static final long LATE_MS = 10_000;
	/** Lines this close together describe the same crystal (a repeated line, or "placed" next to the game's count). */
	public static final long REPEAT_MS = 500;

	/**
	 * One crystal that was picked up or placed.
	 *
	 * @param player who carries or placed it; {@code null} when that isn't known
	 * @param late carried for {@link #LATE_MS} or longer
	 */
	public record Crystal(String player, boolean placed, boolean late) {}

	public enum Kind {
		/** A crystal has been carried for {@link #LATE_MS} without being placed; once per pickup. */
		NOT_PLACED,
		/** Both crystals are in place. */
		LASER_READY
	}

	/** A moment worth an alert. {@code player} is the late carrier, {@code null} when unknown or not about a player. */
	public record Signal(Kind kind, String player) {}

	private static final Optional<Signal> READY = Optional.of(new Signal(Kind.LASER_READY, null));
	private static final String YOU = "You";
	private static final long NEVER = Long.MIN_VALUE;

	private static final class Entry {
		String player;
		boolean placed;
		boolean late;
		/** The game's count says one of two carriers placed theirs, not which one. */
		boolean unsure;
		long since;

		Entry(String player, boolean placed, long since) {
			this.player = player;
			this.placed = placed;
			this.since = since;
		}
	}

	private final Supplier<String> localPlayer;
	/** Never more than {@link #CRYSTALS}. */
	private final List<Entry> entries = new ArrayList<>(CRYSTALS);
	private DungeonState followed;
	private boolean startSeen;
	private boolean active;
	private boolean countKnown;
	private String lastPicker;
	private long lastPickAt = NEVER;
	private String lastPlacer;
	private long lastPlaceAt = NEVER;
	/** The entry the game's last count put in place: a placed line right after it is about the same crystal. */
	private Entry counted;
	private long countedAt = NEVER;
	private List<Crystal> snapshot = List.of();
	private int version;

	/** @param localPlayer the player's own username, for lines that say "You" */
	public CrystalTracker(Supplier<String> localPlayer) {
		this.localPlayer = localPlayer;
	}

	public void onState(DungeonState s) {
		if (s == null || !s.inDungeon()) {
			followed = null;
			startSeen = false;
			activate(false);
			return;
		}
		if (followed != null && RunBoundary.newRun(followed, s)) {
			followed = null;
			activate(false);
		}
		startSeen = RunBoundary.startSeen(startSeen, followed, s);
		followed = s;
		activate(s.inBoss() && s.bossPhase().isPresent() && s.bossPhase().get() == BossPhase.MAXOR);
	}

	private void activate(boolean on) {
		if (on == active) return;
		active = on;
		clear();
		countKnown = on && startSeen;
		changed();
	}

	private void clear() {
		entries.clear();
		lastPicker = null;
		lastPlacer = null;
		counted = null;
	}

	/** Applies a chat event; returns the alert it causes, if any. */
	public Optional<Signal> onChat(ChatEvent event, long nowMs) {
		if (!active) return Optional.empty();
		int before = placed();
		switch (event) {
			case ChatEvent.CrystalPickedUp e -> pickedUp(name(e.player()), nowMs);
			case ChatEvent.CrystalPlaced e -> placedBy(name(e.player()), nowMs);
			case ChatEvent.CrystalsActive e -> count(Math.clamp(e.count(), 0, CRYSTALS), nowMs);
			case ChatEvent.PlayerDied e -> died(name(e.player()));
			default -> {
				return Optional.empty();
			}
		}
		if (entries.size() == CRYSTALS) countKnown = true; // both accounted for
		changed();
		return before < CRYSTALS && placed() == CRYSTALS ? READY : Optional.empty();
	}

	private String name(String player) {
		if (!player.equals(YOU)) return player;
		String local = localPlayer.get();
		return local == null || local.isEmpty() ? player : local;
	}

	private void pickedUp(String player, long nowMs) {
		if (player.equals(lastPicker) && within(lastPickAt, nowMs)) return;
		lastPicker = player;
		lastPickAt = nowMs;
		if (placed() == CRYSTALS) entries.clear();
		Entry entry = new Entry(player, false, nowMs);
		if (entries.size() < CRYSTALS) {
			entries.add(entry);
			return;
		}
		// Both are spoken for, so this is one that was dropped and picked up again.
		for (int i = 0; i < entries.size(); i++) {
			Entry e = entries.get(i);
			if (e.placed || player.equals(e.player)) continue;
			entries.set(i, entry);
			return;
		}
	}

	private void placedBy(String player, long nowMs) {
		if (player.equals(lastPlacer) && within(lastPlaceAt, nowMs)) return;
		lastPlacer = player;
		lastPlaceAt = nowMs;
		if (counted != null && within(countedAt, nowMs)) {
			attribute(counted, player);
			counted = null;
			return;
		}
		for (Entry e : entries) {
			// They place theirs only now, so the one counted before was the other carrier's.
			if (e.unsure && e.placed && player.equals(e.player)) swapWithUnsureCarrier(e);
		}
		Entry mine = carriedBy(player);
		if (mine == null && entries.size() < CRYSTALS) {
			mine = new Entry(player, true, nowMs);
			entries.add(mine);
		}
		if (mine == null) mine = firstCarried(); // handed over without a pickup line
		if (mine == null) return;
		mine.player = player;
		mine.placed = true;
		settle();
	}

	/** {@code player} placed the crystal the game had just counted. */
	private void attribute(Entry entry, String player) {
		if (entry.unsure && !player.equals(entry.player)) swapWithUnsureCarrier(entry);
		entry.player = player;
		settle();
	}

	private void swapWithUnsureCarrier(Entry placed) {
		for (Entry e : entries) {
			if (e.placed || !e.unsure) continue;
			String player = e.player;
			long since = e.since;
			e.player = placed.player;
			e.since = placed.since;
			placed.player = player;
			placed.since = since;
			return;
		}
	}

	/** The game says {@code n} crystals are in place. */
	private void count(int n, long nowMs) {
		countKnown = true;
		if (n < placed()) entries.removeIf(e -> e.placed); // used up: a new round
		while (placed() < n) {
			Entry e = firstCarried();
			if (e == null) {
				if (entries.size() == CRYSTALS) return;
				e = new Entry(null, true, nowMs);
				entries.add(e);
			} else {
				Entry other = otherCarrier(e);
				e.placed = true;
				if (n == CRYSTALS) settle();
				else if (other != null) e.unsure = other.unsure = true;
			}
			counted = e;
			countedAt = nowMs;
		}
	}

	private void died(String player) {
		// An unsure carrier may have placed theirs: leave it to the next line.
		entries.removeIf(e -> !e.placed && !e.unsure && player.equals(e.player));
	}

	private void settle() {
		for (Entry e : entries) e.unsure = false;
	}

	private Entry carriedBy(String player) {
		for (Entry e : entries) if (!e.placed && player.equals(e.player)) return e;
		return null;
	}

	private Entry firstCarried() {
		for (Entry e : entries) if (!e.placed) return e;
		return null;
	}

	/** Someone else who carries a crystal too. */
	private Entry otherCarrier(Entry entry) {
		for (Entry e : entries) if (!e.placed && !Objects.equals(e.player, entry.player)) return e;
		return null;
	}

	private static boolean within(long then, long nowMs) {
		return then != NEVER && nowMs >= then && nowMs - then < REPEAT_MS;
	}

	/**
	 * Call every client tick: the alert for a crystal that just became late. Two that become late in the same tick are
	 * one signal, about the first; {@link #crystals()} has both. Allocates nothing otherwise.
	 */
	public Optional<Signal> tick(long nowMs) {
		Entry first = null;
		for (int i = 0; i < entries.size(); i++) {
			Entry e = entries.get(i);
			if (e.placed || e.late || nowMs - e.since < LATE_MS) continue;
			e.late = true;
			if (first == null) first = e;
		}
		if (first == null) return Optional.empty();
		changed();
		return Optional.of(new Signal(Kind.NOT_PLACED, first.unsure ? null : first.player));
	}

	private void changed() {
		List<Crystal> now = new ArrayList<>(entries.size());
		for (Entry e : entries) now.add(new Crystal(e.unsure ? null : e.player, e.placed, e.late && !e.placed));
		snapshot = List.copyOf(now);
		version++;
	}

	/** Whether Maxor's phase is running. */
	public boolean active() {
		return active;
	}

	/** Whether {@link #placed()} is the real count, not just the crystals seen since joining. */
	public boolean countKnown() {
		return countKnown;
	}

	/** Crystals in place, 0 to {@link #CRYSTALS}. */
	public int placed() {
		int n = 0;
		for (int i = 0; i < entries.size(); i++) if (entries.get(i).placed) n++;
		return n;
	}

	/** Crystals picked up or placed, oldest first; the same list until something changes. */
	public List<Crystal> crystals() {
		return snapshot;
	}

	/** Bumps when anything readable here may have changed. */
	public int version() {
		return version;
	}
}
