package dev.dungeonkit.core.boss;

import dev.dungeonkit.core.dungeon.DungeonState;
import dev.dungeonkit.core.dungeon.RunBoundary;
import dev.dungeonkit.core.model.BossPhase;
import dev.dungeonkit.core.parse.ChatEvent;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * The four sections of Goldor's phase (floor 7): how many of the current one's terminals, devices and levers are done, by
 * whom, and what its gate does. Feed every published state to {@link #onState} and every chat event to {@link #onChat}; lines
 * count only while the phase runs, until the core opens.
 *
 * <p>The game says the count and the total with every task, and its numbers win. A section is over when its tasks and its
 * gate are done, in either order; the fourth has no gate. If the gate's line was missed, a count that falls or another
 * total starts the next one.
 *
 * <p>The same line may come as chat and as a subtitle, so one that comes again within {@link #REPEAT_MS} is ignored. That
 * matters most for the one that ends a section: its repeat would otherwise count for the next.
 *
 * <p>The gate's own block ({@link GoldorGates}, fed to {@link #onGateBlock}) can say that it fell, too, for when its line doesn't
 * come. Its line within {@link #GATE_LINE_MS} after that is the same gate, not the next one's.
 *
 * <p>After joining part-way the section, and so the count, is unknown until the game says one.
 */
public final class SectionTracker {
	/** The same line this soon after is the same task or gate, not another. */
	public static final long REPEAT_MS = 2_000;
	/** The gate's line this soon after its block said it fell is about that gate. */
	public static final long GATE_LINE_MS = 5_000;

	/** Tasks of sections 1 to 4 (from NoammAddons, {@code TerminalSection.kt}), for the time before the game's first count. */
	private static final int[] TOTALS = {7, 8, 7, 7};
	/** The one section with eight tasks: such a total says which section it is. */
	private static final int SECOND = 2, SECOND_TOTAL = TOTALS[SECOND - 1];

	/** A task somebody did in the current section. */
	public record Task(String player, ChatEvent.TaskKind kind) {}

	public enum Gate {
		/** Nothing to say: tasks are open, there is no gate, or its state isn't known. */
		NONE,
		/** Every task is done and the gate still stands. */
		CLOSED,
		/** The game said that it opens in 5 seconds. */
		OPENING
	}

	private DungeonState followed;
	private boolean startSeen;
	private boolean inPhase;
	private boolean coreOpen;
	/** 1 to 4, or 0 when it isn't known which. */
	private int section;
	/** Seen from its start, so a gate that fell would have been heard. */
	private boolean whole;
	private int done;
	/** 0 while unknown. */
	private int total;
	private boolean gateOpening;
	private boolean gateDestroyed;
	/** The current gate's block last said that it stands. */
	private boolean gateStanding;
	/** When a gate's block last said it fell, and its line hasn't come since; -1 when not. Kept into the next section. */
	private long fellAtMs = -1;
	private List<Task> tasks = List.of();
	private final Map<ChatEvent, Long> heard = new HashMap<>();
	private int version;

	public void onState(DungeonState s) {
		if (s == null || !s.inDungeon()) {
			followed = null;
			startSeen = false;
			enter(false, false);
			return;
		}
		DungeonState before = followed;
		if (before != null && RunBoundary.newRun(before, s)) {
			before = null;
		}
		followed = s;
		startSeen = RunBoundary.startSeen(startSeen, before, s);
		boolean stormSeen = before != null && before.bossPhase().filter(p -> p.compareTo(BossPhase.GOLDOR) < 0).isPresent();
		enter(s.inBoss() && s.bossPhase().filter(p -> p == BossPhase.GOLDOR).isPresent(), startSeen || stormSeen);
	}

	private void enter(boolean on, boolean fromItsStart) {
		if (on == inPhase) return;
		inPhase = on;
		coreOpen = false;
		fellAtMs = -1;
		startSection(on && fromItsStart ? 1 : 0);
		version++;
	}

	private void startSection(int number) {
		section = number;
		whole = number != 0;
		total = number == 0 ? 0 : TOTALS[number - 1];
		done = 0;
		gateOpening = false;
		gateDestroyed = false;
		gateStanding = false;
		tasks = List.of();
	}

	private void nextSection() {
		startSection(section == 0 || section == TOTALS.length ? 0 : section + 1);
	}

	/** Applies a chat event, from the chat or a subtitle. */
	public void onChat(ChatEvent event, long nowMs) {
		if (!active()) return;
		switch (event) {
			case ChatEvent.SectionTask t -> {
				if (repeated(t, nowMs)) return;
				task(t);
			}
			case ChatEvent.GateOpening g -> {
				if (repeated(g, nowMs)) return;
				gateOpening = true;
			}
			case ChatEvent.GateDestroyed g -> {
				if (repeated(g, nowMs) || lineOfAFallSeen(nowMs)) return;
				gateDestroyed = true;
			}
			case ChatEvent.CoreOpening c -> coreOpen = true;
			default -> {
				return;
			}
		}
		endIfDone();
		version++;
	}

	private void endIfDone() {
		if (total > 0 && done == total && gateDestroyed) nextSection();
	}

	/** Whether the gate's block said it fell a moment ago; the line that says so counts once, with the block. */
	private boolean lineOfAFallSeen(long nowMs) {
		boolean seen = fellAtMs >= 0 && nowMs - fellAtMs < GATE_LINE_MS;
		fellAtMs = -1;
		return seen;
	}

	/**
	 * Which section's gate block is worth a look ({@link GoldorGates#spot}): the current one's while it may still stand, else 0
	 * (no gate, it fell, the section is unknown, or not the phase).
	 */
	public int gateToRead() {
		return active() && !gateDestroyed && section > 0 && section < TOTALS.length ? section : 0;
	}

	/**
	 * Which section's gate to outline: the current one's while its tasks are all done and its block last said it stands, else 0.
	 * Goes as soon as the gate falls (block or line) or its block can't be read.
	 */
	public int gateToOutline() {
		int gate = gateToRead();
		return gate != 0 && gateStanding && total > 0 && done == total ? gate : 0;
	}

	/** What the block of section {@code gate}'s gate says; only {@link GoldorGates.Reading#GONE} of {@link #gateToRead()} counts. */
	public void onGateBlock(int gate, GoldorGates.Reading reading, long nowMs) {
		if (gate == 0 || gate != gateToRead()) return;
		boolean standing = reading == GoldorGates.Reading.STANDING;
		if (standing != gateStanding) {
			gateStanding = standing;
			version++;
		}
		if (reading != GoldorGates.Reading.GONE) return;
		gateDestroyed = true;
		fellAtMs = nowMs;
		endIfDone();
		version++;
	}

	private boolean repeated(ChatEvent event, long nowMs) {
		heard.values().removeIf(at -> nowMs - at >= REPEAT_MS);
		return heard.putIfAbsent(event, nowMs) != null;
	}

	private void task(ChatEvent.SectionTask t) {
		if (done > 0 && (t.done() < done || t.total() != total)) nextSection();
		total = t.total();
		if (total == SECOND_TOTAL) section = SECOND;
		else if (section == SECOND) section = 0;
		// A second task with the same count: the game's number stands, and whoever did it is named.
		done = t.done();
		List<Task> all = new ArrayList<>(tasks);
		all.add(new Task(t.player(), t.kind()));
		tasks = List.copyOf(all);
	}

	/** Whether the sections are being played: Goldor's phase, until the core opens. */
	public boolean active() {
		return inPhase && !coreOpen;
	}

	/** 1 to 4, or 0 while it isn't known which. */
	public int section() {
		return section;
	}

	/** Tasks of the current section; 0 while the count is unknown. */
	public int total() {
		return total;
	}

	/** How many of them are done; only means something while {@link #total()} is known. */
	public int done() {
		return done;
	}

	public Gate gate() {
		if (gateDestroyed || total > 0 && done < total) return Gate.NONE;
		if (gateOpening) return Gate.OPENING;
		return total > 0 && whole && section > 0 && section < TOTALS.length ? Gate.CLOSED : Gate.NONE;
	}

	/** Who did what in the current section, oldest first, as far as it was seen; the same list until it changes. */
	public List<Task> tasks() {
		return tasks;
	}

	/** Bumps when anything readable here may have changed. */
	public int version() {
		return version;
	}
}
