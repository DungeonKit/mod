package dev.dungeonkit.mc;

import dev.dungeonkit.core.config.Config;
import dev.dungeonkit.core.dungeon.DungeonState;
import dev.dungeonkit.core.event.EventBus;
import dev.dungeonkit.core.event.PollSelect;
import dev.dungeonkit.core.event.TickEvent;
import dev.dungeonkit.core.hud.Rect;
import dev.dungeonkit.core.hud.SidebarRule;
import dev.dungeonkit.core.hud.SidebarSize;
import dev.dungeonkit.core.hud.ToastSpots;
import dev.dungeonkit.core.model.BossPhase;
import dev.dungeonkit.ui.Toasts;
import dev.dungeonkit.ui.hud.HudLayout;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Supplier;
import java.util.function.ToIntFunction;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry;
import net.fabricmc.fabric.api.client.rendering.v1.hud.VanillaHudElements;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.numbers.NumberFormat;
import net.minecraft.network.chat.numbers.StyledFormat;
import net.minecraft.util.Util;
import net.minecraft.world.scores.Objective;
import net.minecraft.world.scores.PlayerScoreEntry;
import net.minecraft.world.scores.PlayerTeam;
import net.minecraft.world.scores.Scoreboard;

/**
 * Leaves out the game's own sidebar while {@link SidebarRule} says so. Only its drawing: {@link MinecraftBridge} reads the
 * scoreboard itself. Wraps whatever draws it at that moment, so a mod that replaced it earlier is left out with it; one
 * that replaces it later without drawing the original goes its own way.
 */
final class GameSidebar {
	/** Its text changes about once a second, so it is measured as often as it is read, not every frame. */
	private static final int MEASURE_INTERVAL = 10;

	private final Config config;
	private final Supplier<DungeonState> state;
	private final HudLayout layout;
	private final SidebarRule rule = new SidebarRule();
	private final List<PlayerScoreEntry> scratch = new ArrayList<>();
	private SidebarSize size;
	/** Whether it was drawn when toasts last looked. */
	private boolean drawnBefore;

	/** @param layout where our panels are; still that of the frame before when the game draws its sidebar */
	GameSidebar(Config config, Supplier<DungeonState> state, HudLayout layout) {
		this.config = config;
		this.state = state;
		this.layout = layout;
	}

	void register(EventBus bus) {
		bus.subscribe(TickEvent.class, e -> {
			if (e.tick() % MEASURE_INTERVAL == 0) measure(Minecraft.getInstance());
		});
		HudElementRegistry.replaceElement(VanillaHudElements.SCOREBOARD, original -> (g, delta) -> {
			update(g.guiWidth(), g.guiHeight());
			if (!rule.hidden()) original.extractRenderState(g, delta);
		});
	}

	private void measure(Minecraft mc) {
		size = null;
		if (mc.player == null || mc.level == null) return;
		Scoreboard board = mc.level.getScoreboard();
		MinecraftBridge.sidebarObjective(board, mc.player.getScoreboardName())
				.ifPresent(o -> size = measure(board, o, StyledFormat.SIDEBAR_DEFAULT, scratch, mc.font::width));
	}

	/**
	 * As {@code Hud.displayScoreboardSidebar} adds it up.
	 *
	 * @param usual   how scores look unless the server says otherwise
	 * @param scratch empty again afterwards
	 */
	static SidebarSize measure(Scoreboard board, Objective objective, NumberFormat usual, List<PlayerScoreEntry> scratch,
			ToIntFunction<Component> width) {
		NumberFormat format = objective.numberFormatOrDefault(usual);
		int colon = width.applyAsInt(Component.literal(": "));
		int widest = width.applyAsInt(objective.getDisplayName());
		PollSelect.top(board.listPlayerScores(objective), PlayerScoreEntry::isHidden, MinecraftBridge.SIDEBAR_ORDER,
				PollSelect.SIDEBAR_MAX_LINES, scratch);
		for (PlayerScoreEntry e : scratch) {
			Component text = PlayerTeam.formatNameForTeam(board.getPlayersTeam(e.owner()), e.ownerName());
			widest = Math.max(widest, SidebarSize.lineWidth(width.applyAsInt(text), width.applyAsInt(e.formatValue(format)), colon));
		}
		int lines = scratch.size();
		scratch.clear(); // don't pin last world's entries
		return new SidebarSize(widest, lines);
	}

	private void update(int screenW, int screenH) {
		DungeonState s = state.get();
		rule.update(config.global().choice(Config.HIDE_SIDEBAR, SidebarRule.Hide.class), size, s.inDungeon(),
				s.inBoss() && s.bossPhase().orElse(null) == BossPhase.WITHER_KING,
				size != null && layout.covers(size.on(screenW, screenH)), Util.getMillis());
	}

	/** What a panel has to leave free this frame, or {@code null}. */
	Rect room(int screenW, int screenH) {
		return rule.room() == null ? null : rule.room().on(screenW, screenH);
	}

	/** Once it is drawn again, a toast that got its spot while it wasn't moves off it, or leaves early. */
	void displace(Toasts toasts, int screenW, int screenH) {
		boolean drawn = size != null && !rule.hidden();
		if (drawn && !drawnBefore) {
			Rect r = size.on(screenW, screenH);
			toasts.displaceFrom(r.x(), r.y(), r.w(), r.h());
		}
		drawnBefore = drawn;
	}

	/** Tells {@code spots} where the sidebar is, if it is drawn. */
	void occupy(ToastSpots spots, int screenW, int screenH) {
		if (size == null || rule.hidden()) return;
		Rect r = size.on(screenW, screenH);
		spots.panel(r.x(), r.y(), r.w(), r.h());
	}
}
