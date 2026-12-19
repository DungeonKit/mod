package dev.dungeonkit.core.wording;

import dev.dungeonkit.core.dungeon.DungeonState;
import dev.dungeonkit.core.dungeon.RunBoundary;
import dev.dungeonkit.core.dungeon.RunPhase;
import dev.dungeonkit.core.event.ActionBarEvent;
import dev.dungeonkit.core.event.DungeonStateChanged;
import dev.dungeonkit.core.event.EventBus;
import dev.dungeonkit.core.event.TabListEvent;
import dev.dungeonkit.core.model.Floor;
import dev.dungeonkit.core.parse.ChatEvent;
import dev.dungeonkit.core.parse.RoomSecrets;
import java.util.ArrayList;
import java.util.EnumSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

/**
 * Which of the game's texts came in a run and which should have but didn't: a guessed wording that is wrong keeps its feature
 * silent, and nothing else tells. It hears what the parsers made of the text, so it works whether or not a feature is on.
 *
 * <p>Something is only missing in a run seen from its start without a break: what was said before joining isn't known. The
 * result stays readable through the hub and the next lobby, until the next run starts. Client thread only.
 */
public final class WordingCheck {
	/**
	 * One feature's texts.
	 *
	 * @param came    how many kinds came
	 * @param checked those and the missing ones
	 * @param missing what should have come, in the order of a run
	 */
	public record Row(String feature, int came, int checked, List<String> missing) {}

	private final Set<GameText> came = EnumSet.noneOf(GameText.class);
	/** The last state of the run this is about; {@code null} before the first one. */
	private DungeonState run;
	private boolean running, whole;

	/** To be called after the tracker's binding, so that a line's state is here before the line. */
	public void subscribe(EventBus bus) {
		bus.subscribe(DungeonStateChanged.class, e -> onState(e.current()));
		bus.subscribe(ChatEvent.class, this::onChat);
		bus.subscribe(TabListEvent.class, e -> {
			// The state's count can be our own, from the death lines.
			if (running && e.info().deaths().isPresent()) came.add(GameText.DEATH_COUNT);
		});
		bus.subscribe(ActionBarEvent.class, e -> {
			if (running && !came.contains(GameText.ROOM_SECRETS) && RoomSecrets.parse(e.plain()).isPresent()) {
				came.add(GameText.ROOM_SECRETS);
			}
		});
	}

	private void onState(DungeonState s) {
		if (!s.inDungeon() || s.phase() == RunPhase.LOBBY) {
			running = false;
			return;
		}
		if (running ? RunBoundary.newRun(run, s) : !RunBoundary.backIn(run, s)) {
			came.clear();
			whole = RunBoundary.freshStart(s);
		} else if (!running) {
			whole = false;
		}
		running = true;
		run = s;
		if (s.clearedPercent().isPresent()) came.add(GameText.CLEARED);
		if (s.elapsedSeconds().isPresent()) came.add(GameText.TIME);
		if (s.secretsPercent().isPresent()) came.add(GameText.SECRETS);
		if (s.crypts().isPresent()) came.add(GameText.CRYPTS);
		if (s.completedRooms().isPresent()) came.add(GameText.ROOMS);
		if (s.puzzleCount().isPresent()) came.add(GameText.PUZZLES);
		if (!s.party().isEmpty()) came.add(GameText.PARTY);
		// A boss named: a run in the boss by position alone has heard no boss line.
		if (s.phase() == RunPhase.BOSS && s.boss().isPresent()) came.add(s.bossPhase().map(GameText::of).orElse(GameText.BOSS));
	}

	private void onChat(ChatEvent event) {
		if (!running) return;
		switch (event) {
			case ChatEvent.RunStarted r -> came.add(GameText.START);
			case ChatEvent.BloodOpened o -> came.add(GameText.BLOOD_OPENED);
			case ChatEvent.BloodLastMobs l -> came.add(GameText.LAST_BLOOD_MOBS);
			case ChatEvent.BloodCleared c -> came.add(GameText.BLOOD_CLEARED);
			case ChatEvent.BossDialogue d -> { } // the state knows whether it is this floor's boss
			case ChatEvent.RunEnded e -> {
				if (e.won()) came.add(GameText.DEFEATED);
				if (e.score().isPresent()) came.add(GameText.TEAM_SCORE);
			}
			case ChatEvent.KeyPickedUp k -> key(k.key());
			case ChatEvent.KeyUsable k -> key(k.key());
			case ChatEvent.PlayerDied p -> came.add(GameText.DEATH);
			case ChatEvent.MimicKilled m -> came.add(GameText.MIMIC);
			case ChatEvent.CrystalPickedUp c -> came.add(GameText.CRYSTAL_PICKED_UP);
			case ChatEvent.CrystalPlaced c -> came.add(GameText.CRYSTAL_PLACED);
			case ChatEvent.CrystalsActive c -> came.add(GameText.CRYSTAL_COUNT);
			case ChatEvent.SectionTask t -> came.add(GameText.SECTION_TASK);
			// Whether both come at every gate isn't known, so one of them is enough.
			case ChatEvent.GateOpening g -> came.add(GameText.GATE);
			case ChatEvent.GateDestroyed g -> came.add(GameText.GATE);
			case ChatEvent.CoreOpening c -> came.add(GameText.CORE);
			case ChatEvent.LifeSaved l -> came.add(GameText.LIFE_SAVED);
		}
	}

	private void key(ChatEvent.KeyType key) {
		came.add(key == ChatEvent.KeyType.BLOOD ? GameText.BLOOD_KEY : GameText.WITHER_KEY);
	}

	/** A row per feature that was waiting for text: those with something missing first, else in a fixed order. */
	public List<Row> rows() {
		Map<String, Integer> counts = new LinkedHashMap<>();
		Map<String, List<String>> missing = new LinkedHashMap<>();
		for (GameText t : GameText.values()) {
			boolean here = came.contains(t);
			if (!here && !(whole && t.due(run, came))) continue;
			counts.merge(t.feature, here ? 1 : 0, Integer::sum);
			List<String> gone = missing.computeIfAbsent(t.feature, f -> new ArrayList<>());
			if (!here) gone.add(t.label);
		}
		List<Row> first = new ArrayList<>(), rest = new ArrayList<>();
		counts.forEach((feature, n) -> {
			List<String> gone = List.copyOf(missing.get(feature));
			(gone.isEmpty() ? rest : first).add(new Row(feature, n, n + gone.size(), gone));
		});
		first.addAll(rest);
		return first;
	}

	/** Whether there is a run to tell about. */
	public boolean seenRun() {
		return run != null;
	}

	/** Whether that run is still on, its score screen included. */
	public boolean running() {
		return running;
	}

	/** Whether that run was seen from its start without a break; nothing is called missing otherwise. */
	public boolean whole() {
		return whole;
	}

	/** Where that run was; empty if the sidebar never said. */
	public Optional<Floor> floor() {
		return run == null ? Optional.empty() : run.floor();
	}
}
