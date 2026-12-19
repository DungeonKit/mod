package dev.dungeonkit.core.capture;

import dev.dungeonkit.core.dungeon.DungeonState;
import dev.dungeonkit.core.dungeon.RunPhase;
import dev.dungeonkit.core.event.ActionBarEvent;
import dev.dungeonkit.core.event.ChatLineEvent;
import dev.dungeonkit.core.event.DungeonStateChanged;
import dev.dungeonkit.core.event.EventBus;
import dev.dungeonkit.core.event.ScoreboardEvent;
import dev.dungeonkit.core.event.TabListEvent;
import dev.dungeonkit.core.event.TickEvent;
import dev.dungeonkit.core.event.WorldChangeEvent;
import dev.dungeonkit.core.model.PartyMember;
import java.nio.file.Path;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.function.Consumer;
import java.util.function.Function;
import java.util.function.LongSupplier;
import java.util.function.Supplier;

/**
 * Records one dungeon run's game text as test fixtures ({@code /dk capture}): the chat, every kind of
 * action bar text once, the sidebar and tab list once per phase, and the containers opened ({@link MenuLog}). Armed by
 * hand, it starts in the dungeon lobby and saves by itself once:
 * <ul>
 *   <li>{@link #AFTER_END_MS} after the run ended, so the score lines are in, or after the last reward chest
 *       was closed;</li>
 *   <li>on leaving the dungeon (world change, disconnect, another floor). A sidebar that merely stops showing the dungeon
 *       gets 3 s to come back: the tracker waits 2 s before it says so, and {@link #LEFT_GRACE_MS} come on top.</li>
 * </ul>
 * Leaving before the run began drops what there is and stays armed. Not thread-safe: client thread only.
 */
public final class CaptureRecorder {
	static final int MAX_CHAT_LINES = 5_000;
	/** Kinds of action bar text ({@link ActionBarShape}). */
	static final int MAX_ACTION_BARS = 200;
	static final long AFTER_END_MS = 10_000;
	static final long LEFT_GRACE_MS = 1_000;
	private static final long NEVER = Long.MAX_VALUE;

	public enum Stage { IDLE, ARMED, RECORDING }

	public record Status(Stage stage, int chatLines, int actionBars, int snapshots, int menus) {}

	/** {@code folder}: where it went; empty when it could not be written. */
	public record Saved(Optional<Path> folder) {}

	private final Supplier<DungeonState> state;
	private final Supplier<List<String>> players;
	private final Supplier<CaptureMenu> menu;
	private final LongSupplier clock;
	private final Supplier<LocalDateTime> date;
	private final Function<Capture, Optional<Path>> writer;
	private final Consumer<Saved> onSaved;

	private boolean armed;
	/** Null unless recording. */
	private Recording recording;
	private long saveAt = NEVER;
	// The dungeon's latest sidebar (title first) and tab list: both are only posted when they change.
	private List<String> lastSidebar;
	private List<String> lastTab;
	/** The last sidebar was without the dungeon. The tracker waits for it, but a tab list may be another place's already. */
	private boolean gap;

	/**
	 * @param players the names of the people in this world, the local player first; asked only while recording
	 * @param menu    the container on screen, or null; asked once per tick, only while recording
	 * @param onSaved told about a capture that ended by itself, not about {@link #stop()}
	 */
	public CaptureRecorder(Supplier<DungeonState> state, Supplier<List<String>> players,
			Supplier<CaptureMenu> menu, LongSupplier clock, Supplier<LocalDateTime> date,
			Function<Capture, Optional<Path>> writer, Consumer<Saved> onSaved) {
		this.state = state;
		this.players = players;
		this.menu = menu;
		this.clock = clock;
		this.date = date;
		this.writer = writer;
		this.onSaved = onSaved;
	}

	/** Call after the {@code TrackerBinding} has subscribed, so a line that changes the phase is recorded in the new one. */
	public void subscribe(EventBus bus) {
		bus.subscribe(DungeonStateChanged.class, e -> onState(e.current()));
		bus.subscribe(ChatLineEvent.class, e -> {
			if (recording != null) recording.chat(e.raw(), clock.getAsLong());
		});
		bus.subscribe(ActionBarEvent.class, e -> {
			if (recording != null) recording.actionBar(e.plain(), e.raw(), clock.getAsLong());
		});
		bus.subscribe(ScoreboardEvent.class, this::onSidebar);
		bus.subscribe(TabListEvent.class, this::onTab);
		bus.subscribe(WorldChangeEvent.class, e -> {
			end();
			forgetScreen();
		});
		// On its own, so a menu that can't be read doesn't keep the capture from ending.
		bus.subscribe(TickEvent.class, e -> lookAtMenu());
		bus.subscribe(TickEvent.class, e -> {
			if (recording != null && clock.getAsLong() >= saveAt) end();
		});
	}

	/** Whether an entry of the client's player list is a person, for the names passed to the constructor. */
	public static boolean isPlayer(String name, int uuidVersion) {
		return NameMask.isPlayer(name, uuidVersion);
	}

	public Status status() {
		if (recording != null) {
			return new Status(Stage.RECORDING, recording.chatLines(), recording.actionBars(), recording.snapshots(),
					recording.menus());
		}
		return new Status(armed ? Stage.ARMED : Stage.IDLE, 0, 0, 0, 0);
	}

	/** Records the next run, or the rest of this one when already in a dungeon. No effect while recording. */
	public void arm() {
		if (recording != null) return;
		armed = true;
		if (recordable(state.get())) start(state.get());
	}

	/** Saves what there is and disarms. Empty when nothing was being recorded. */
	public Optional<Saved> stop() {
		armed = false;
		return recording == null ? Optional.empty() : Optional.of(save());
	}

	private void lookAtMenu() {
		if (recording == null) return;
		long now = clock.getAsLong();
		CaptureMenu open = menu.get();
		recording.menu(open, now);
		if (open != null && recording.phase() == RunPhase.END) saveAt = Math.max(saveAt, now + AFTER_END_MS);
	}

	private void onState(DungeonState now) {
		if (recording != null && now.inDungeon() && anotherFloor(now)) {
			end();
			forgetScreen(); // the old run's; the new one's sidebar is posted right after this
		}
		if (recording == null) {
			if (armed && recordable(now)) start(now);
			return;
		}
		if (now.inDungeon()) {
			follow(now);
		} else if (recording.phase() != RunPhase.END) {
			saveAt = clock.getAsLong() + LEFT_GRACE_MS;
		}
	}

	/** On the score screen it is the next run that is wanted. */
	private static boolean recordable(DungeonState s) {
		return s.inDungeon() && s.phase() != RunPhase.END;
	}

	private void forgetScreen() {
		lastSidebar = null;
		lastTab = null;
	}

	/** A new run on the same floor always comes with a world change. */
	private boolean anotherFloor(DungeonState now) {
		return recording.floor().isPresent() && now.floor().isPresent() && !recording.floor().equals(now.floor());
	}

	private void start(DungeonState now) {
		recording = new Recording(clock.getAsLong(), date.get(), MAX_CHAT_LINES, MAX_ACTION_BARS);
		recording.phase(now.phase());
		follow(now);
		addPlayers();
		recording.fillMissing(lastSidebar, lastTab);
	}

	private void follow(DungeonState now) {
		now.floor().ifPresent(recording::floor);
		RunPhase was = recording.phase();
		// Forward only: after a longer gap in the sidebar the tracker starts again at clearing.
		if (now.phase().compareTo(was) > 0) {
			recording.fillMissing(lastSidebar, lastTab);
			recording.phase(now.phase());
		}
		if (recording.phase() != RunPhase.END) saveAt = NEVER;
		else if (was != RunPhase.END) saveAt = clock.getAsLong() + AFTER_END_MS;
	}

	private void onSidebar(ScoreboardEvent e) {
		gap = !e.info().inDungeon();
		if (gap) return;
		List<String> lines = new ArrayList<>(e.lines().size() + 1);
		lines.add(e.title());
		lines.addAll(e.lines());
		lastSidebar = lines;
		if (recording != null) recording.sidebar(lines);
	}

	private void onTab(TabListEvent e) {
		if (gap || !state.get().inDungeon()) return;
		lastTab = e.lines();
		if (recording == null) return;
		addPlayers();
		recording.tab(e.lines());
	}

	private void addPlayers() {
		players.get().forEach(recording::player);
		for (PartyMember m : state.get().party()) recording.player(m.name());
	}

	/** The capture ends by itself. */
	private void end() {
		if (recording == null) return;
		if (recording.phase() == RunPhase.LOBBY) {
			recording = null;
			saveAt = NEVER;
			return; // still armed
		}
		armed = false;
		onSaved.accept(save());
	}

	private Saved save() {
		Recording done = recording;
		recording = null; // first, so a failure here can't repeat every tick
		saveAt = NEVER;
		done.fillMissing(lastSidebar, lastTab);
		return new Saved(writer.apply(done.finish()));
	}
}
