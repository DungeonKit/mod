package dev.dungeonkit.core.dungeon;

import dev.dungeonkit.core.model.BossPhase;
import dev.dungeonkit.core.model.BossStep;
import dev.dungeonkit.core.model.DungeonClass;
import dev.dungeonkit.core.model.Floor;
import dev.dungeonkit.core.model.PartyMember;
import dev.dungeonkit.core.model.Puzzle;
import dev.dungeonkit.core.parse.ChatEvent;
import dev.dungeonkit.core.parse.ChatParser;
import dev.dungeonkit.core.parse.ScoreboardParser;
import dev.dungeonkit.core.parse.TabListParser;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.OptionalDouble;
import java.util.OptionalInt;

/**
 * Folds scoreboard, tab-list and chat input into a {@link DungeonState}. Not thread-safe: call from the client
 * thread only. Every {@code on...} method returns true when the snapshot changed.
 *
 * <p>Phase rules:
 * <ul>
 *   <li>Sidebar shows "The Catacombs (..)" → at least {@link RunPhase#LOBBY}.</li>
 *   <li>Mort's opening line, or a non-zero "Time Elapsed" while in LOBBY (reconnect mid-run) → CLEARING.</li>
 *   <li>Dialogue from this floor's boss ({@link Floor#bossNames()}) while in a dungeon → BOSS. When the floor is
 *       not known yet (or has no boss list), any {@code [BOSS]} speaker other than The Watcher counts.</li>
 *   <li>On floor 7 each boss's first line also moves {@link DungeonState#bossPhase()} on. It only goes forward: a late
 *       line from an earlier boss changes nothing.</li>
 *   <li>On floors 1 to 6 the line that starts a later part of the fight ({@link BossStep}) moves
 *       {@link DungeonState#bossStep()} on, forward only as well; it needs the floor known.</li>
 *   <li>Standing in this floor's boss room ({@link BossRooms}) while in LOBBY or CLEARING → BOSS, with no boss named yet
 *       (a rejoin after the first line, or a boss that hasn't spoken). Its first line names it.</li>
 *   <li>On M7 the Wither King's boss bar starts his phase too: he may not speak at its start.</li>
 *   <li>A teammate's Mimic call during the run, where the floor has a Mimic or isn't known → {@link DungeonState#mimicKilled()}.</li>
 *   <li>The score screen (floor title, "Defeated", "> EXTRA STATS <" or "Team Score:") → END.</li>
 *   <li>World change → {@link DungeonState#OUTSIDE} at once.</li>
 *   <li>Sidebar without the dungeon, or not SkyBlock's any more → outside after {@link #EXIT_TICKS}. It may be half
 *       updated, so until then the run goes on: chat, tab list and boss bars count as always.</li>
 * </ul>
 */
public final class DungeonTracker {
	/** How long the sidebar may be without the dungeon before the run is over: 2 s. */
	public static final int EXIT_TICKS = 40;
	private static final String WITHER_KING_BAR = "wither king";

	private DungeonState state = DungeonState.OUTSIDE;
	private String localPlayer = "";
	/** Whether this run's tab list has a death count; until it does, deaths are counted from chat. */
	private boolean tabHasDeaths;
	/** Lines about Wither keys of each kind: who has it, that it was picked up, which door it opens. One key can have all three. */
	private int keyNamedLines, keyNamelessLines, keyDoorLines;
	/** Where the sidebar says we are while it is without the dungeon (the "gap"); null while it shows the dungeon. */
	private DungeonState exit;
	private int gapTicks;

	public DungeonState state() {
		return state;
	}

	/** The local player's username, used to pick their class out of the party list. */
	public void setLocalPlayer(String name) {
		localPlayer = name == null ? "" : name;
		set(withLocalClass(state));
	}

	public boolean onWorldChange() {
		return set(DungeonState.OUTSIDE);
	}

	/**
	 * One client tick. Ends the run once the sidebar has been without the dungeon for {@link #EXIT_TICKS}; unchanged
	 * sidebars are not posted, so no later one would do it.
	 */
	public boolean onTick() {
		if (exit == null || ++gapTicks < EXIT_TICKS) return false;
		return set(exit);
	}

	/**
	 * Whether this sidebar ends a gap with a run time earlier than before it: another run, although no world change was
	 * seen. The old run has to be left before {@code info} is applied, because the same floor and phase would look like
	 * the same run to every feature.
	 */
	public boolean backInAnotherRun(ScoreboardParser.Info info) {
		return exit != null && info.inDungeon() && info.elapsedSeconds().isPresent() && state.elapsedSeconds().isPresent()
				&& info.elapsedSeconds().getAsInt() < state.elapsedSeconds().getAsInt();
	}

	public boolean onScoreboard(ScoreboardParser.Info info) {
		if (!info.inDungeon()) {
			DungeonState next = DungeonState.OUTSIDE;
			if (info.inSkyblock()) next = copy(next).inSkyblock(true).build();
			if (!state.inDungeon()) return set(next);
			if (exit == null) gapTicks = 0;
			exit = next;
			return false;
		}
		exit = null;
		B b = copy(state).inSkyblock(true).inDungeon(true);
		// A different floor in the sidebar means a new instance we did not see a world change for.
		if (state.floor().isPresent() && info.floor().isPresent() && !state.floor().equals(info.floor())) {
			b = copy(DungeonState.OUTSIDE).inSkyblock(true).inDungeon(true);
			forgetRun();
		}
		if (info.floor().isPresent()) b.floor = info.floor();
		if (b.phase == RunPhase.NONE) b.phase = RunPhase.LOBBY;
		if (info.clearedPercent().isPresent()) {
			// The first change after the Watcher's last line is taken for his room, as other dungeon mods do.
			if (b.bloodCleared && b.clearedPercent.isPresent() && !b.clearedPercent.equals(info.clearedPercent())) {
				b.bloodRoomCounted = true;
			}
			b.clearedPercent = info.clearedPercent();
		}
		if (info.elapsedSeconds().isPresent()) {
			b.elapsedSeconds = info.elapsedSeconds();
			if (b.phase == RunPhase.LOBBY && info.elapsedSeconds().getAsInt() > 0) b.phase = RunPhase.CLEARING;
		}
		return set(b.build());
	}

	public boolean onTabList(TabListParser.Info info) {
		if (!state.inDungeon()) return false;
		B b = copy(state);
		if (!info.members().isEmpty()) b.party = info.members();
		if (info.secretsFound().isPresent()) b.secretsFound = info.secretsFound();
		if (info.secretsPercent().isPresent()) b.secretsPercent = info.secretsPercent();
		if (info.crypts().isPresent()) b.crypts = info.crypts();
		if (info.deaths().isPresent()) {
			b.deaths = info.deaths();
			tabHasDeaths = true;
		}
		if (info.puzzleCount().isPresent()) b.puzzleCount = info.puzzleCount();
		if (!info.puzzles().isEmpty()) b.puzzles = info.puzzles();
		if (info.completedRooms().isPresent()) b.completedRooms = info.completedRooms();
		return set(withLocalClass(b.build()));
	}

	/** Parses and applies a chat line. Returns the event it produced, if any, so callers can fire alerts. */
	public Optional<ChatEvent> onChatLine(String line) {
		Optional<ChatEvent> event = ChatParser.parse(line);
		event.ifPresent(this::onChat);
		return event;
	}

	public boolean onChat(ChatEvent event) {
		B b = copy(state);
		switch (event) {
			case ChatEvent.RunStarted r -> {
				// Mort only speaks inside a dungeon, so trust it even if the sidebar has not caught up yet.
				b.inSkyblock = true;
				b.inDungeon = true;
				if (b.phase == RunPhase.NONE || b.phase == RunPhase.LOBBY) b.phase = RunPhase.CLEARING;
				if (b.deaths.isEmpty()) b.deaths = OptionalInt.of(0);
			}
			case ChatEvent.BloodOpened o -> {
				if (!state.inDungeon()) return false;
				b.bloodOpened = true;
			}
			case ChatEvent.BloodLastMobs l -> {
				return false; // only Run alerts uses it
			}
			case ChatEvent.BloodCleared c -> {
				if (!state.inDungeon()) return false;
				b.bloodOpened = true;
				b.bloodCleared = true;
			}
			case ChatEvent.BossDialogue d -> {
				// Guard: "[BOSS]" lines also appear outside dungeons (e.g. Kuudra, slayers).
				if (!state.inDungeon() || state.phase() == RunPhase.END) return false;
				if (!isFloorBoss(state.floor(), d.boss())) return false;
				b.phase = RunPhase.BOSS;
				// The first speaker; a run that went into the boss by position has none yet.
				if (b.boss.isEmpty()) b.boss = Optional.of(d.boss());
				Optional<BossPhase> phase = BossPhase.bySpeaker(d.boss());
				if (phase.isPresent() && (b.bossPhase.isEmpty() || phase.get().compareTo(b.bossPhase.get()) > 0)) {
					b.bossPhase = phase;
				}
				BossStep step = BossStep.of(state.floor().orElse(null), d.boss(), d.text());
				if (step != null && (b.bossStep.isEmpty() || step.compareTo(b.bossStep.get()) > 0)) {
					b.bossStep = Optional.of(step);
				}
			}
			case ChatEvent.RunEnded e -> {
				if (!state.inDungeon()) return false;
				b.phase = RunPhase.END;
				if (e.score().isPresent()) b.score = e.score();
				if (e.rank().isPresent()) b.scoreRank = e.rank();
				if (e.won()) b.won = true;
			}
			case ChatEvent.KeyPickedUp k -> {
				if (!state.inDungeon()) return false;
				if (k.key() == ChatEvent.KeyType.BLOOD) b.bloodKeyPicked = true;
				else if (k.player().isPresent()) keyNamedLines++;
				else keyNamelessLines++;
				b.witherKeysPicked = witherKeys();
			}
			case ChatEvent.KeyUsable k -> {
				if (!state.inDungeon()) return false;
				if (k.key() == ChatEvent.KeyType.WITHER) keyDoorLines++;
				else b.bloodKeyPicked = true;
				b.witherKeysPicked = witherKeys();
			}
			case ChatEvent.MimicKilled mk -> {
				// Only during the run, and only where a Mimic can be (an unknown floor may have one), as RunAlerts.
				if (!state.runActive() || !state.floor().map(Floor::hasMimic).orElse(true)) return false;
				b.mimicKilled = true;
			}
			case ChatEvent.CrystalPickedUp c -> {
				return false; // core.boss.CrystalTracker keeps the crystals
			}
			case ChatEvent.CrystalPlaced c -> {
				return false;
			}
			case ChatEvent.CrystalsActive c -> {
				return false;
			}
			case ChatEvent.SectionTask t -> {
				return false; // core.boss.SectionTracker keeps the sections
			}
			case ChatEvent.GateOpening g -> {
				return false;
			}
			case ChatEvent.GateDestroyed g -> {
				return false;
			}
			case ChatEvent.CoreOpening c -> {
				return false;
			}
			case ChatEvent.LifeSaved l -> {
				return false; // core.life.SecondLifeTimers keeps the cooldowns
			}
			case ChatEvent.PlayerDied p -> {
				// Unknown deaths stay unknown: joined part-way, there may have been others before.
				if (tabHasDeaths || !state.runActive() || state.deaths().isEmpty()) return false;
				b.deaths = OptionalInt.of(state.deaths().getAsInt() + 1);
			}
		}
		return set(b.build());
	}

	/**
	 * Where the local player stands. In this floor's boss room ({@link BossRooms}) the run is in the boss, even when no
	 * boss has spoken: joined again after the first line, or a boss that waits. Only moves forward, from the lobby or
	 * the clearing; the boss's name and the floor 7 phase still come from its lines.
	 */
	public boolean onPosition(double x, double y, double z) {
		if (!state.inDungeon() || state.floor().isEmpty()) return false;
		if (state.phase() != RunPhase.LOBBY && state.phase() != RunPhase.CLEARING) return false;
		if (!BossRooms.contains(state.floor().get(), x, y, z)) return false;
		B b = copy(state);
		b.phase = RunPhase.BOSS;
		return set(b.build());
	}

	/** The name over a boss bar. */
	public boolean onBossBar(String name) {
		// Only with the floor known: anywhere else isFloorBoss lets every name through.
		if (state.floor().isEmpty() || !state.floor().get().bossNames().contains(BossPhase.WITHER_KING.speaker())) {
			return false;
		}
		if (!name.toLowerCase(Locale.ROOT).contains(WITHER_KING_BAR)) return false;
		return onChat(new ChatEvent.BossDialogue(BossPhase.WITHER_KING.speaker()));
	}

	private int witherKeys() {
		return Math.max(keyDoorLines, Math.max(keyNamedLines, keyNamelessLines));
	}

	private void forgetRun() {
		tabHasDeaths = false;
		keyNamedLines = 0;
		keyNamelessLines = 0;
		keyDoorLines = 0;
	}

	/** Whether {@code speaker} is this floor's boss; with no floor (or no list for it) every speaker counts. */
	static boolean isFloorBoss(Optional<Floor> floor, String speaker) {
		if (floor.isEmpty()) return true;
		var names = floor.get().bossNames();
		return names.isEmpty() || names.contains(speaker);
	}

	private DungeonState withLocalClass(DungeonState s) {
		Optional<DungeonClass> cls = Optional.empty();
		for (PartyMember m : s.party()) {
			if (m.name().equalsIgnoreCase(localPlayer) && m.dungeonClass().isPresent()) {
				cls = m.dungeonClass();
				break;
			}
		}
		// Keep the last known class while the local player is dead (tab shows DEAD without a class).
		if (cls.isEmpty() && s.localClass().isPresent() && s.inDungeon()) return s;
		if (cls.equals(s.localClass())) return s;
		B b = copy(s);
		b.localClass = cls;
		return b.build();
	}

	private boolean set(DungeonState next) {
		if (!next.inDungeon()) {
			forgetRun();
			exit = null;
		}
		if (next.equals(state)) return false;
		state = next;
		return true;
	}

	private static B copy(DungeonState s) {
		return new B(s);
	}

	/** Mutable builder; package-private fields keep the fold logic short. */
	private static final class B {
		boolean inSkyblock, inDungeon;
		Optional<Floor> floor;
		RunPhase phase;
		OptionalInt clearedPercent, elapsedSeconds;
		List<PartyMember> party;
		Optional<DungeonClass> localClass;
		OptionalInt secretsFound;
		OptionalDouble secretsPercent;
		OptionalInt crypts, deaths, puzzleCount;
		List<Puzzle> puzzles;
		int witherKeysPicked;
		boolean bloodKeyPicked, bloodOpened, bloodCleared;
		Optional<String> boss;
		Optional<BossPhase> bossPhase;
		Optional<BossStep> bossStep;
		OptionalInt score;
		Optional<String> scoreRank;
		OptionalInt completedRooms;
		boolean bloodRoomCounted, won, mimicKilled;

		B(DungeonState s) {
			inSkyblock = s.inSkyblock();
			inDungeon = s.inDungeon();
			floor = s.floor();
			phase = s.phase();
			clearedPercent = s.clearedPercent();
			elapsedSeconds = s.elapsedSeconds();
			party = s.party();
			localClass = s.localClass();
			secretsFound = s.secretsFound();
			secretsPercent = s.secretsPercent();
			crypts = s.crypts();
			deaths = s.deaths();
			puzzleCount = s.puzzleCount();
			puzzles = s.puzzles();
			witherKeysPicked = s.witherKeysPicked();
			bloodKeyPicked = s.bloodKeyPicked();
			bloodOpened = s.bloodOpened();
			bloodCleared = s.bloodCleared();
			boss = s.boss();
			bossPhase = s.bossPhase();
			bossStep = s.bossStep();
			score = s.score();
			scoreRank = s.scoreRank();
			completedRooms = s.completedRooms();
			bloodRoomCounted = s.bloodRoomCounted();
			won = s.won();
			mimicKilled = s.mimicKilled();
		}

		B inSkyblock(boolean v) {
			inSkyblock = v;
			return this;
		}

		B inDungeon(boolean v) {
			inDungeon = v;
			return this;
		}

		DungeonState build() {
			return new DungeonState(inSkyblock, inDungeon, floor, phase, clearedPercent, elapsedSeconds, party,
					localClass, secretsFound, secretsPercent, crypts, deaths, puzzleCount, puzzles, witherKeysPicked,
					bloodKeyPicked, bloodOpened, bloodCleared, boss, bossPhase, score, scoreRank, completedRooms,
					bloodRoomCounted, won, mimicKilled, bossStep);
		}
	}
}
