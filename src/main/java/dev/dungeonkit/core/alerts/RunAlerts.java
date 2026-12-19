package dev.dungeonkit.core.alerts;

import dev.dungeonkit.core.dungeon.DungeonState;
import dev.dungeonkit.core.dungeon.RunBoundary;
import dev.dungeonkit.core.model.Floor;
import dev.dungeonkit.core.parse.ChatEvent;
import java.util.EnumSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.function.Predicate;
import java.util.function.Supplier;

/**
 * Turns parsed chat events into run alerts ("Wither key", "Blood opened", "Last blood mobs", "Blood cleared", "Mimic dead").
 *
 * <p>Only during an active run (clearing or boss) in a dungeon: never in the lobby, after the score screen or outside.
 * Blood opened, Last blood mobs, Blood cleared and Mimic dead (only on floors that {@linkplain Floor#hasMimic() have one}) fire at most
 * once per run. Keys can be picked up many times a run, so they fire every time, except that the same key type within {@link #KEY_REPEAT_MS} counts as one pickup, unless the lines
 * name two players: a pickup can have up to three lines ("X has obtained Wither Key!", "A Wither Key was picked up!", and
 * which door the key opens). If the one with the name comes later, it {@linkplain AlertSpec#completes() completes} the
 * alert. Feed every published state to {@link #onState}, which resets at run boundaries.
 */
public final class RunAlerts {
	/** The Watcher's alert. */
	public static final AlertSpec BLOOD_CLEARED = new AlertSpec(RunAlert.WATCHER_DONE, "Blood cleared",
			Subtitle.explaining("The way to the boss is open"), AlertSpec.Tone.SUCCESS);

	/** The Watcher sends no more mobs. */
	public static final AlertSpec LAST_BLOOD_MOBS = new AlertSpec(RunAlert.LAST_BLOOD_MOBS, "Last blood mobs",
			Subtitle.explaining("No more will come"), AlertSpec.Tone.NEUTRAL);

	/** On the Entrance, whose boss is the Watcher himself. */
	private static final AlertSpec ENTRANCE_CLEARED = new AlertSpec(RunAlert.WATCHER_DONE, BLOOD_CLEARED.title(), null,
			BLOOD_CLEARED.tone());

	/** What the config screen shows while the alert of that kind is on; the first one that is, in this order. */
	private static final List<AlertSpec> SAMPLES = List.of(BLOOD_CLEARED,
			new AlertSpec(RunAlert.KEY, "Wither key", Subtitle.detail("Picked up by Steve"), AlertSpec.Tone.NEUTRAL),
			new AlertSpec(RunAlert.BLOOD_OPENED, "Blood opened", null, AlertSpec.Tone.BLOOD),
			LAST_BLOOD_MOBS,
			new AlertSpec(RunAlert.MIMIC_DEAD, "Mimic dead", Subtitle.detail("Called by Steve"), AlertSpec.Tone.SUCCESS));

	public static final long KEY_REPEAT_MS = 3_000;

	private static final String YOU = "You";

	private final Predicate<RunAlert> enabled;
	private final Supplier<String> localPlayer;
	private final Set<RunAlert> fired = EnumSet.noneOf(RunAlert.class);
	private DungeonState followed;
	private ChatEvent.KeyType lastKey;
	private long lastKeyAt;
	/** Who picked {@link #lastKey} up, {@code null} until a line says so. */
	private String lastCarrier;

	/**
	 * @param enabled whether an alert kind is switched on (read on every event, so toggles apply at once)
	 * @param localPlayer your own name, because the game names you like anybody else
	 */
	public RunAlerts(Predicate<RunAlert> enabled, Supplier<String> localPlayer) {
		this.localPlayer = localPlayer;
		this.enabled = enabled;
	}

	public void onState(DungeonState s) {
		if (s == null || !s.inDungeon()) {
			followed = null;
			reset();
			return;
		}
		if (followed != null && RunBoundary.newRun(followed, s)) reset();
		followed = s;
	}

	private void reset() {
		fired.clear();
		lastKey = null;
	}

	/**
	 * The alert for {@code event} given the state after it was applied, or empty. A disabled alert still counts as
	 * fired, so switching it on mid-run doesn't replay an old moment.
	 */
	public Optional<AlertSpec> onChat(ChatEvent event, DungeonState state, long nowMs) {
		if (state == null || !state.inDungeon() || !state.runActive()) return Optional.empty();
		AlertSpec spec = switch (event) {
			case ChatEvent.KeyPickedUp k -> key(k.key(), k.player(), nowMs);
			case ChatEvent.KeyUsable k -> key(k.key(), Optional.empty(), nowMs);
			case ChatEvent.BloodOpened b -> once(new AlertSpec(RunAlert.BLOOD_OPENED, "Blood opened", null,
					AlertSpec.Tone.BLOOD));
			case ChatEvent.BloodLastMobs l -> once(LAST_BLOOD_MOBS);
			case ChatEvent.BloodCleared c -> once(state.floor().equals(Optional.of(Floor.ENTRANCE)) ? ENTRANCE_CLEARED : BLOOD_CLEARED);
			case ChatEvent.MimicKilled m -> state.floor().map(Floor::hasMimic).orElse(true)
					? once(new AlertSpec(RunAlert.MIMIC_DEAD, "Mimic dead", Subtitle.detail(calledBy(m.player())), AlertSpec.Tone.SUCCESS))
					: null;
			default -> null;
		};
		if (spec == null || !enabled.test(spec.kind())) return Optional.empty();
		return Optional.of(spec);
	}

	/** The preview for a feature with these alerts on; empty if none is. */
	public static Optional<AlertSpec> sample(Predicate<RunAlert> on) {
		return SAMPLES.stream().filter(s -> on.test(s.kind())).findFirst();
	}

	private AlertSpec once(AlertSpec spec) {
		return fired.add(spec.kind()) ? spec : null;
	}

	/** "You" comes from the game's own line for a charmed Mimic, a name from the party chat. */
	private String calledBy(String player) {
		if (player.equals(YOU)) return "You charmed it";
		return "Called by " + (player.equals(localPlayer.get()) ? "you" : player);
	}

	private AlertSpec key(ChatEvent.KeyType key, Optional<String> player, long nowMs) {
		String carrier = player.map(p -> p.equals(localPlayer.get()) ? YOU : p).orElse(null);
		boolean recent = key == lastKey && nowMs - lastKeyAt >= 0 && nowMs - lastKeyAt < KEY_REPEAT_MS;
		// The window runs from the first line, so a stream of repeats can't extend it.
		if (recent && (carrier == null || carrier.equals(lastCarrier))) return null;
		boolean completes = recent && lastCarrier == null;
		if (!completes) lastKeyAt = nowMs;
		lastKey = key;
		lastCarrier = carrier;
		boolean blood = key == ChatEvent.KeyType.BLOOD;
		Subtitle subtitle = carrier == null ? null
				: Subtitle.detail(carrier.equals(YOU) ? "You picked it up" : "Picked up by " + carrier);
		return new AlertSpec(RunAlert.KEY, blood ? "Blood key" : "Wither key", subtitle,
				blood ? AlertSpec.Tone.BLOOD : AlertSpec.Tone.NEUTRAL, completes);
	}
}
