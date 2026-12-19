package dev.dungeonkit.mc;

import dev.dungeonkit.DungeonKit;
import dev.dungeonkit.core.config.Config;
import dev.dungeonkit.core.dungeon.DungeonState;
import dev.dungeonkit.core.event.EventBus;
import dev.dungeonkit.core.hud.HudPositions;
import dev.dungeonkit.core.hud.HudScale;
import dev.dungeonkit.core.hud.Rect;
import dev.dungeonkit.core.hud.ToastSpots;
import dev.dungeonkit.ui.Alerts;
import dev.dungeonkit.ui.Onboarding;
import dev.dungeonkit.ui.Toasts;
import dev.dungeonkit.ui.UiPrefs;
import dev.dungeonkit.ui.draw.UiDraw;
import dev.dungeonkit.ui.hud.HudLayout;
import dev.dungeonkit.ui.hud.HudRegistry;
import dev.dungeonkit.ui.hud.PanelFade;
import dev.dungeonkit.ui.hud.StepAside;
import java.util.function.Supplier;
import java.util.function.ToIntFunction;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.resources.Identifier;
import net.minecraft.util.Util;

/**
 * Draws every enabled HUD element in its live state at its saved position, every frame. Hidden while the HUD editor is
 * open (the editor draws the previews instead). Also hosts the mod's toasts (right edge, clear of the panels),
 * the centred alert (above the crosshair; panels under it fade) and fires the first-launch toast. Allocates nothing per
 * frame beyond what the elements do, and measures toast text only when a toast comes up.
 */
public final class HudRenderer {
	private final HudRegistry registry;
	private final HudPositions positions;
	private final Config config;
	private final Toasts toasts;
	private final Alerts alerts;
	private final Onboarding onboarding;
	private final Supplier<DungeonState> state;
	private final HudLayout layout = new HudLayout();
	private final ToastSpots spots = new ToastSpots();
	private final GameSidebar sidebar;
	private final PanelFade fade;
	/** Panels make way for the player list and the debug screen. */
	private final StepAside aside;

	/**
	 * @param prefs those of the HUD ({@link UiPrefs#hud})
	 * @param aside how the panels make way for the player list and the debug screen
	 */
	public HudRenderer(HudRegistry registry, Config config, Toasts toasts, Alerts alerts, Onboarding onboarding,
			Supplier<DungeonState> state, UiPrefs prefs, StepAside aside) {
		this.registry = registry;
		this.positions = config.hud();
		this.config = config;
		this.toasts = toasts;
		this.alerts = alerts;
		this.onboarding = onboarding;
		this.state = state;
		this.sidebar = new GameSidebar(config, state, layout);
		this.fade = new PanelFade(prefs);
		this.aside = aside;
	}

	/** Measures with the current font; one instance, so hosting toasts allocates nothing per frame. */
	private final ToIntFunction<String> textWidth = UiDraw::width;

	public void register(EventBus bus) {
		sidebar.register(bus);
		HudElementRegistry.addLast(Identifier.fromNamespaceAndPath(DungeonKit.MOD_ID, "elements"),
				(graphics, delta) -> render(graphics));
	}

	/** The global "HUD scale" option as a factor (100% = 1) at the window's GUI scale. */
	static float globalScale(Config config) {
		return HudScale.factor(config.global().integer(Config.HUD_SCALE), guiScale());
	}

	/** Real pixels per GUI pixel. */
	static int guiScale() {
		return Minecraft.getInstance().getWindow().getGuiScale();
	}

	private void render(GuiGraphicsExtractor g) {
		Minecraft mc = Minecraft.getInstance();
		long now = Util.getMillis();
		onboarding.update(state.get().inSkyblock(), now);
		LeavingScreen.draw(g, now, true);
		if (!(mc.gui.screen() instanceof HudEditorScreen)) renderElements(g, mc, now);
		LeavingScreen.draw(g, now, false);
		UiDraw.alert(g, mc.font, alerts, g.guiWidth() / 2, Alerts.top(g.guiHeight()), now);
		renderToasts(g, mc, now);
	}

	private void renderToasts(GuiGraphicsExtractor g, Minecraft mc, long now) {
		toasts.update(now);
		int w = g.guiWidth(), h = g.guiHeight();
		sidebar.displace(toasts, w, h);
		if (toasts.visible().isEmpty()) return;
		if (toasts.needsPlace(w, h)) {
			spots.begin(w, h);
			layout.occupy(spots);
			sidebar.occupy(spots, w, h);
			toasts.place(spots, w, h, textWidth);
		}
		UiDraw.toasts(g, mc.font, toasts, now);
	}

	private void renderElements(GuiGraphicsExtractor g, Minecraft mc, long now) {
		layout.update(registry.all(), positions, globalScale(config), g.guiWidth(), g.guiHeight());
		layout.displace(toasts);
		aside.update(config.global().bool(Config.MAKE_WAY), mc.options.keyPlayerList.isDown(),
				mc.debugEntries.isOverlayVisible(), now);
		if (aside.getHidden()) return;
		Rect room = sidebar.room(g.guiWidth(), g.guiHeight());
		Rect alert = alerts.area(g.guiWidth(), g.guiHeight(), textWidth, now);
		fade.begin();
		int floating = -1;
		for (int i = 0; i < layout.count(); i++) {
			if (registry.all().get(layout.element(i)).floats()) floating = i;
		}
		for (int i = 0; i < layout.count(); i++) {
			if (i != floating) draw(g, mc, i, room, alert, floating, now);
		}
		if (floating >= 0) draw(g, mc, floating, room, alert, -1, now);
	}

	private void draw(GuiGraphicsExtractor g, Minecraft mc, int i, Rect room, Rect alert, int floating, long now) {
		if (room != null && layout.covers(i, room)) return;
		UiDraw.scaledPanel(g, mc.font, layout.panel(i), layout.x(i), layout.y(i), layout.scale(i),
				fade.alpha(layout, i, alert, floating, now) * registry.all().get(layout.element(i)).opacity() * aside.getAlpha());
	}
}
