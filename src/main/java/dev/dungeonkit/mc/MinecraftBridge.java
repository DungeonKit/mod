package dev.dungeonkit.mc;

import dev.dungeonkit.DungeonKit;
import dev.dungeonkit.core.dungeon.RunPhase;
import dev.dungeonkit.core.event.ActionBarEvent;
import dev.dungeonkit.core.event.BossBarEvent;
import dev.dungeonkit.core.event.EventBus;
import dev.dungeonkit.core.event.HudRenderEvent;
import dev.dungeonkit.core.event.PollFilter;
import dev.dungeonkit.core.event.PollSelect;
import dev.dungeonkit.core.event.ScoreboardEvent;
import dev.dungeonkit.core.event.TabListEvent;
import dev.dungeonkit.core.event.TickEvent;
import dev.dungeonkit.core.event.TrackerBinding;
import dev.dungeonkit.core.parse.ScoreboardParser;
import dev.dungeonkit.core.parse.TabListParser;
import dev.dungeonkit.mc.mixin.BossHealthOverlayAccessor;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;
import java.util.function.BooleanSupplier;
import java.util.function.Consumer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.components.LerpingBossEvent;
import net.minecraft.client.multiplayer.ClientPacketListener;
import net.minecraft.client.multiplayer.PlayerInfo;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.world.level.GameType;
import net.minecraft.world.scores.DisplaySlot;
import net.minecraft.world.scores.Objective;
import net.minecraft.world.scores.PlayerScoreEntry;
import net.minecraft.world.scores.PlayerTeam;
import net.minecraft.world.scores.Scoreboard;
import net.minecraft.world.scores.TeamColor;

/**
 * Turns the game into plain {@code core.event} events: ticks, frames and what has to be polled here, text and world
 * changes in {@link GameEvents}. Everything runs on the client thread. Reads only:
 * never sends anything to the server.
 */
public final class MinecraftBridge {
	/** Sidebar and tab list are polled this often (ticks), and only posted when their text changed. */
	private static final int POLL_INTERVAL = 10;

	/** Same order as the sidebar renderer ({@code Hud.SCORE_DISPLAY_ORDER}, checked against 26.3). */
	static final Comparator<PlayerScoreEntry> SIDEBAR_ORDER =
			PollSelect.sidebarOrder(PlayerScoreEntry::value, PlayerScoreEntry::owner);
	/** Hypixel lays its tab columns out through this order, and the tab parser reads it top to bottom. */
	private static final Comparator<PlayerInfo> TAB_ORDER = PollSelect.tabOrder(PlayerInfo::getTabListOrder,
			p -> p.getGameMode() == GameType.SPECTATOR, p -> p.getTeam() == null ? "" : p.getTeam().getName(),
			p -> p.getProfile().name());

	private final EventBus bus;
	private final TrackerBinding tracker;
	/** "Debug logging" feature toggle: raw lines go to the log at info level while it is on. */
	private final BooleanSupplier rawLogging;
	private final TickEvent tickEvent = new TickEvent();
	private final HudRenderEvent hudEvent = new HudRenderEvent();

	/** Posts a snapshot only when it changed; forgets on world change and on entering/leaving a dungeon. */
	private final PollFilter pollFilter;
	private String localPlayer = "";

	// Reused every poll: an unchanged sidebar/tab only costs the vanilla text lookups, no lists.
	private final List<PlayerScoreEntry> sidebarEntries = new ArrayList<>();
	private final List<PlayerInfo> tabEntries = new ArrayList<>();
	private final List<String> scratchLines = new ArrayList<>(PollSelect.TAB_MAX_ENTRIES);

	public MinecraftBridge(EventBus bus, TrackerBinding tracker, BooleanSupplier rawLogging) {
		this.bus = bus;
		this.tracker = tracker;
		this.rawLogging = rawLogging;
		this.pollFilter = new PollFilter(bus);
	}

	public void register() {
		new GameEvents(bus, rawLogging, task -> Minecraft.getInstance().execute(task),
				() -> Minecraft.getInstance().level != null).register();
		// Each on its own, so the bus contains, logs and counts a failure, and the other polls go on.
		everyTicks(1, this::updateLocalPlayer);
		// Sidebar first: its post updates the tracker, which decides whether the rest is needed this poll.
		everyTicks(POLL_INTERVAL, this::pollSidebar);
		everyTicks(POLL_INTERVAL, this::pollTab);
		everyTicks(POLL_INTERVAL, this::pollBossBars);
		everyTicks(POLL_INTERVAL, this::pollPosition);
		ClientTickEvents.END_CLIENT_TICK.register(client -> bus.post(tickEvent.advance()));
		HudElementRegistry.addLast(Identifier.fromNamespaceAndPath(DungeonKit.MOD_ID, "hud"),
				(graphics, delta) -> bus.post(hudEvent.next(delta.getGameTimeDeltaPartialTick(false))));
	}

	/** Runs {@code poll} while the player is in a world. */
	private void everyTicks(int interval, Consumer<Minecraft> poll) {
		bus.subscribe(TickEvent.class, e -> {
			if (e.tick() % interval != 0) return;
			Minecraft client = Minecraft.getInstance();
			if (client.player != null && client.level != null) poll.accept(client);
		});
	}

	/** From {@code ClientPacketListenerMixin}, on the client thread; the usual way is the chat packet, see {@link GameEvents}. */
	public static void onActionBar(Component text) {
		DungeonKit.BUS.post(ActionBarEvent.of(text.getString()));
	}

	private void updateLocalPlayer(Minecraft client) {
		String name = client.player.getGameProfile().name();
		if (name.equals(localPlayer)) return;
		if (localPlayer.isEmpty() && !MixinReport.missing().isEmpty()) { // the first world since the game started
			DungeonKit.LOG.warn("Can't read: {}. A mixin did not apply to this game version, or another mod is in the way",
					String.join(", ", MixinReport.missing()));
		}
		localPlayer = name;
		tracker.setLocalPlayer(name);
	}

	private void pollSidebar(Minecraft client) {
		Scoreboard scoreboard = client.level.getScoreboard();
		Optional<Objective> objective = sidebarObjective(scoreboard, client.player.getScoreboardName());
		// No objective (world still loading): post nothing, so a live run is not reset.
		if (objective.isEmpty()) return;
		Objective o = objective.get();
		String title = o.getDisplayName().getString();
		List<String> lines = scratchLines;
		sidebarLines(scoreboard, o, sidebarEntries, lines);
		if (!pollFilter.sidebarChanged(title, lines)) return;
		List<String> accepted = pollFilter.sidebar();
		if (rawLogging.getAsBoolean()) DungeonKit.LOG.info("[sidebar] {} | {}", title, String.join(" | ", accepted));
		bus.post(new ScoreboardEvent(title, accepted, ScoreboardParser.parse(title, accepted)));
	}

	/** Mirrors the vanilla sidebar: a team-coloured slot wins over the plain sidebar slot. */
	static Optional<Objective> sidebarObjective(Scoreboard scoreboard, String player) {
		PlayerTeam team = scoreboard.getPlayersTeam(player);
		if (team != null) {
			Optional<TeamColor> color = team.getColor();
			if (color.isPresent()) {
				Objective teamObjective = scoreboard.getDisplayObjective(color.get().displaySlot());
				if (teamObjective != null) return Optional.of(teamObjective);
			}
		}
		return Optional.ofNullable(scoreboard.getDisplayObjective(DisplaySlot.SIDEBAR));
	}

	/**
	 * Fills {@code lines} with the sidebar as it is on screen, top to bottom. Hypixel keeps the text in the teams'
	 * prefixes and suffixes. {@code entries} is only scratch space, empty again afterwards.
	 */
	static void sidebarLines(Scoreboard scoreboard, Objective objective, List<PlayerScoreEntry> entries, List<String> lines) {
		PollSelect.top(scoreboard.listPlayerScores(objective), PlayerScoreEntry::isHidden, SIDEBAR_ORDER,
				PollSelect.SIDEBAR_MAX_LINES, entries);
		lines.clear();
		for (PlayerScoreEntry e : entries) {
			lines.add(PlayerTeam.formatNameForTeam(scoreboard.getPlayersTeam(e.owner()), e.ownerName()).getString());
		}
		entries.clear(); // don't pin last world's entries
	}

	/** Posts the name of every boss bar. Does nothing if the accessor mixin didn't apply; {@link MixinReport} says so. */
	/** Only before the boss: once in it, the tracker has nothing more to learn from where the player stands. */
	private void pollPosition(Minecraft client) {
		RunPhase phase = tracker.state().phase();
		if (phase != RunPhase.LOBBY && phase != RunPhase.CLEARING) return;
		tracker.onPosition(client.player.getX(), client.player.getY(), client.player.getZ());
	}

	private void pollBossBars(Minecraft client) {
		if (!tracker.state().inDungeon()) return;
		if (!(client.gui.hud.getBossOverlay() instanceof BossHealthOverlayAccessor overlay)) return;
		for (LerpingBossEvent bar : overlay.dungeonkit$bars().values()) {
			bus.post(BossBarEvent.of(bar.getName().getString()));
		}
	}

	private void pollTab(Minecraft client) {
		if (!PollFilter.wantsTab(tracker.state())) {
			pollFilter.forgetTab();
			return;
		}
		ClientPacketListener connection = client.getConnection();
		if (connection == null) return;
		var overlay = client.gui.hud.getTabList();
		PollSelect.top(connection.getListedOnlinePlayers(), info -> false, TAB_ORDER, PollSelect.TAB_MAX_ENTRIES,
				tabEntries);
		List<String> lines = scratchLines;
		lines.clear();
		for (PlayerInfo info : tabEntries) lines.add(overlay.getNameForDisplay(info).getString());
		tabEntries.clear();
		if (!pollFilter.tabChanged(lines)) return;
		List<String> accepted = pollFilter.tab();
		if (rawLogging.getAsBoolean()) DungeonKit.LOG.info("[tab] {}", String.join(" | ", accepted));
		bus.post(new TabListEvent(accepted, TabListParser.parse(accepted)));
	}
}
