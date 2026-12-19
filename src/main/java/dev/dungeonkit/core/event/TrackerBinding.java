package dev.dungeonkit.core.event;

import dev.dungeonkit.core.dungeon.DungeonState;
import dev.dungeonkit.core.dungeon.DungeonTracker;
import dev.dungeonkit.core.parse.ChatParser;
import java.util.function.BooleanSupplier;

/**
 * Wires a {@link DungeonTracker} to an {@link EventBus}: input events go in, {@link DungeonStateChanged} and every
 * parsed {@link dev.dungeonkit.core.parse.ChatEvent} come out. Chat events are posted after the state change so a
 * subscriber to either sees the updated {@link #state()}.
 */
public final class TrackerBinding {
	private final DungeonTracker tracker;
	private final EventBus bus;

	public TrackerBinding(DungeonTracker tracker, EventBus bus) {
		this.tracker = tracker;
		this.bus = bus;
		bus.subscribe(ChatLineEvent.class, e -> {
			DungeonState before = tracker.state();
			var parsed = tracker.onChatLine(e.plain());
			publishIfChanged(before);
			parsed.ifPresent(bus::post);
		});
		bus.subscribe(SubtitleEvent.class, e -> ChatParser.parseSubtitle(e.plain()).ifPresent(event -> {
			DungeonState before = tracker.state();
			tracker.onChat(event);
			publishIfChanged(before);
			bus.post(event);
		}));
		bus.subscribe(BossBarEvent.class, e -> apply(() -> tracker.onBossBar(e.plain())));
		bus.subscribe(ScoreboardEvent.class, e -> {
			if (tracker.backInAnotherRun(e.info())) apply(tracker::onWorldChange);
			apply(() -> tracker.onScoreboard(e.info()));
		});
		bus.subscribe(TabListEvent.class, e -> apply(() -> tracker.onTabList(e.info())));
		bus.subscribe(WorldChangeEvent.class, e -> apply(tracker::onWorldChange));
		bus.subscribe(TickEvent.class, e -> {
			DungeonState before = tracker.state();
			if (tracker.onTick()) publishIfChanged(before);
		});
	}

	public DungeonState state() {
		return tracker.state();
	}

	/** Sets the local player's name (on join) and publishes any resulting change, e.g. their class. */
	public void setLocalPlayer(String name) {
		DungeonState before = tracker.state();
		tracker.setLocalPlayer(name);
		publishIfChanged(before);
	}

	/** The local player's position (polled by the game glue while a run is on); publishes a move into the boss. */
	public void onPosition(double x, double y, double z) {
		DungeonState before = tracker.state();
		if (tracker.onPosition(x, y, z)) publishIfChanged(before);
	}

	private void apply(BooleanSupplier update) {
		DungeonState before = tracker.state();
		if (update.getAsBoolean()) publishIfChanged(before);
	}

	private void publishIfChanged(DungeonState before) {
		DungeonState now = tracker.state();
		if (!now.equals(before)) bus.post(new DungeonStateChanged(before, now));
	}
}
