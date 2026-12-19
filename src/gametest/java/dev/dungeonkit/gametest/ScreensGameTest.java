package dev.dungeonkit.gametest;

import static dev.dungeonkit.gametest.GameSteps.SETTLE_TICKS;
import static dev.dungeonkit.gametest.GameSteps.check;
import static dev.dungeonkit.gametest.GameSteps.command;
import static dev.dungeonkit.gametest.GameSteps.guiScale;

import com.mojang.blaze3d.platform.InputConstants;
import com.mojang.blaze3d.platform.NativeImage;
import dev.dungeonkit.core.theme.ColourRole;
import dev.dungeonkit.core.hud.Rect;
import dev.dungeonkit.feature.terminal.TerminalHelperFeature;
import dev.dungeonkit.mc.ClickGuiScreen;
import dev.dungeonkit.mc.ConfigScreen;
import dev.dungeonkit.core.config.Category;
import dev.dungeonkit.ui.clickgui.ClickGuiLayout;
import dev.dungeonkit.ui.clickgui.ClickGuiModel;
import dev.dungeonkit.ui.clickgui.ClickModule;
import dev.dungeonkit.ui.clickgui.ClickPanel;
import dev.dungeonkit.core.theme.ThemeRegistry;
import dev.dungeonkit.mc.HudEditorScreen;
import dev.dungeonkit.mc.ThemePackFolder;
import dev.dungeonkit.ui.Look;
import dev.dungeonkit.ui.Theme;
import dev.dungeonkit.ui.config.ConfigScreenModel;
import dev.dungeonkit.ui.MenuColours;
import dev.dungeonkit.ui.hud.ButtonBar;
import dev.dungeonkit.ui.hud.EditorChrome;
import dev.dungeonkit.ui.hud.HudEditor;
import dev.dungeonkit.ui.hud.HudScene;
import java.io.IOException;
import java.lang.reflect.Field;
import java.nio.file.Files;
import java.nio.file.Path;
import dev.dungeonkit.DungeonKit;
import dev.dungeonkit.core.config.FeatureSettings;
import dev.dungeonkit.core.config.OptionValues;
import java.util.List;
import java.util.Locale;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.minecraft.client.gui.screens.PauseScreen;
import net.minecraft.util.Util;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.client.gui.screens.options.OptionsScreen;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.network.chat.contents.TranslatableContents;
import dev.dungeonkit.core.config.Config;
import dev.dungeonkit.mc.screens.ScreenSkin;

/**
 * Opens {@code /dk} and {@code /dk gui} with the commands a player types, and saves a picture of each at GUI scale 2 and 4 in
 * every theme, the HUD editor in every scene. It fails if a screen doesn't open or the button "Scene" doesn't work, or if the
 * wheel doesn't stop at a sharp size.
 */
final class ScreensGameTest {
	private static final int[] SCALES = {2, 4};
	private static final List<String> THEMES = List.of("cryptlight", "orbit", "vigil", "competitive");

	private ScreensGameTest() {}

	static void run(ClientGameTestContext context) {
		context.takeScreenshot("title");
		titleScreens(context);
		try (TestSingleplayerContext world = context.worldBuilder().create()) {
			context.waitTicks(SETTLE_TICKS);
			context.takeScreenshot("world");
			wheel(context);
			small(context);
			for (String theme : THEMES) {
				command(context, "dk set theme " + theme);
				for (int scale : SCALES) {
					guiScale(context, scale);
					String name = theme + "-scale" + scale;
					settings(context, name);
					clickGui(context, name);
					editor(context, name);
					if (scale == 2) emptyEditor(context, name);
					TerminalBoards.pictures(context, world.getServer(), name);
					TerminalBoards.practicePictures(context, name);
				}
				// The ClickGUI and the classic screen also at GUI scale 3.
				guiScale(context, 3);
				settings(context, theme + "-scale3");
				clickGui(context, theme + "-scale3");
			}
			TerminalBoards.clicksAndCloses(context, world.getServer());
			TerminalBoards.practicePlays(context, world.getServer());
			TerminalBoards.practiceOptions(context);
			pack(context);
			pauseMenus(context);
			ContainerScreens.pictures(context, world.getServer());
		}
		MenuScreens.INSTANCE.pictures(context);
	}

	/**
	 * The pause menu in each built-in theme at GUI scales 4 and 2, the mouse on "Options..." so a hovered button is
	 * in every picture: {@code pause-<theme>-s<scale>}. It fails if the menu isn't themed, its drawing fell back to vanilla or the
	 * DungeonKit row isn't there, and if a real click on "DungeonKit" doesn't open the settings.
	 */
	private static void pauseMenus(ClientGameTestContext context) {
		for (String theme : THEMES) {
			command(context, "dk set theme " + theme);
			for (int scale : new int[] {4, 2}) {
				guiScale(context, scale);
				context.getInput().pressKey(InputConstants.KEY_ESCAPE);
				context.waitForScreen(PauseScreen.class);
				check(context.computeOnClient(mc -> ScreenSkin.themes(mc.gui.screen())), "The pause menu isn't themed in " + theme);
				double[] at = widgetAt(context, "menu.options");
				context.getInput().setCursorPos(at[0], at[1]);
				context.waitTicks(SETTLE_TICKS);
				check(literalAt(context, "DungeonKit") != null, "No DungeonKit row in the pause menu in " + theme + " at " + scale);
				context.takeScreenshot("pause-" + theme + "-s" + scale);
				check(!context.computeOnClient(mc -> ScreenSkin.hasFailed(PauseScreen.class)), "The themed pause menu failed in " + theme);
				close(context);
			}
		}
		command(context, "dk set theme cryptlight");
		context.getInput().pressKey(InputConstants.KEY_ESCAPE);
		context.waitForScreen(PauseScreen.class);
		context.waitTicks(SETTLE_TICKS);
		double[] dk = literalAt(context, "DungeonKit");
		context.getInput().setCursorPos(dk[0], dk[1]);
		context.waitTick();
		context.getInput().pressMouse(InputConstants.MOUSE_BUTTON_LEFT);
		context.waitForScreen(ClickGuiScreen.class);
		awayWithTheMouse(context);
		close(context);
	}

	/** Real pixels of the middle of the open screen's visible widget labelled {@code label}, or null. */
	private static double[] literalAt(ClientGameTestContext context, String label) {
		return context.computeOnClient(mc -> {
			for (var child : mc.gui.screen().children()) {
				if (child instanceof AbstractWidget w && w.visible && w.getMessage().getString().equals(label)) {
					double scale = mc.getWindow().getGuiScale();
					return new double[] {(w.getX() + w.getWidth() / 2.0) * scale, (w.getY() + w.getHeight() / 2.0) * scale};
				}
			}
			return null;
		});
	}

	/**
	 * The title screen in each built-in theme at GUI scales 2 and 4, the mouse on "Multiplayer" so a hovered
	 * button is in every picture: {@code title-<theme>-s<scale>}. It fails if the screen isn't themed or its drawing fell
	 * back to vanilla, and if a real click on "Options..." doesn't open the options as before.
	 */
	private static void titleScreens(ClientGameTestContext context) {
		context.waitForScreen(TitleScreen.class);
		for (String theme : THEMES) {
			context.runOnClient(mc -> DungeonKit.CONFIG.global().set(Config.THEME, theme));
			check(context.computeOnClient(mc -> ScreenSkin.themes(mc.gui.screen())), "The title screen isn't themed in " + theme);
			for (int scale : new int[] {4, 2}) {
				guiScale(context, scale);
				double[] at = widgetAt(context, "menu.multiplayer");
				context.getInput().setCursorPos(at[0], at[1]);
				context.waitTicks(SETTLE_TICKS);
				context.takeScreenshot("title-" + theme + "-s" + scale);
				if (theme.equals("orbit")) pressed(context, scale);
			}
			check(!context.computeOnClient(mc -> ScreenSkin.hasFailed(TitleScreen.class)), "The themed title screen failed in " + theme);
		}
		context.runOnClient(mc -> DungeonKit.CONFIG.global().set(Config.THEME, "cryptlight"));
		double[] options = widgetAt(context, "menu.options");
		context.getInput().setCursorPos(options[0], options[1]);
		context.waitTick();
		context.getInput().pressMouse(InputConstants.MOUSE_BUTTON_LEFT);
		context.waitForScreen(OptionsScreen.class);
		context.getInput().pressKey(InputConstants.KEY_ESCAPE);
		context.waitForScreen(TitleScreen.class);
		context.getInput().setCursorPos(0, 0);
	}

	/**
	 * Orbit's press inset: the mouse held down on the empty sky, then dragged onto "Multiplayer" (a drag clicks
	 * nothing), so the button is hot and pressed in {@code title-orbit-pressed-s<scale>}; let go off it again.
	 */
	private static void pressed(ClientGameTestContext context, int scale) {
		double[] at = widgetAt(context, "menu.multiplayer");
		context.getInput().setCursorPos(4, 4);
		context.waitTick();
		context.getInput().holdMouse(InputConstants.MOUSE_BUTTON_LEFT);
		context.waitTick();
		context.getInput().setCursorPos(at[0], at[1]);
		context.waitTicks(3);
		context.takeScreenshot("title-orbit-pressed-s" + scale);
		context.getInput().setCursorPos(4, 4);
		context.waitTick();
		context.getInput().releaseMouse(InputConstants.MOUSE_BUTTON_LEFT);
		context.waitTick();
		check(context.computeOnClient(mc -> mc.gui.screen() instanceof TitleScreen), "A drag over Multiplayer left the title");
	}

	/** Real (window) pixels of the middle of the open screen's widget whose label has the translation key {@code key}. */
	private static double[] widgetAt(ClientGameTestContext context, String key) {
		double[] at = context.computeOnClient(mc -> {
			for (var child : mc.gui.screen().children()) {
				if (child instanceof AbstractWidget w && w.getMessage().getContents() instanceof TranslatableContents t
						&& t.getKey().equals(key)) {
					double scale = mc.getWindow().getGuiScale();
					return new double[] {(w.getX() + w.getWidth() / 2.0) * scale, (w.getY() + w.getHeight() / 2.0) * scale};
				}
			}
			return null;
		});
		check(at != null, "No widget " + key + " on the screen");
		return at;
	}

	/**
	 * A pack dropped into the themes folder is read by {@code /dk theme reload}, can be chosen by its id and is drawn: the editor's
	 * pictures in it (an orange Vigil, its menus orange too), then the folder is emptied again and Cryptlight is back.
	 */
	private static void pack(ClientGameTestContext context) {
		Path folder = ThemePackFolder.folder().resolve("Ember");
		Path odd = ThemePackFolder.folder().resolve("Odd"), broken = ThemePackFolder.folder().resolve("Broken");
		try {
			Files.createDirectories(folder);
			Files.writeString(folder.resolve("theme.json"), """
					{"format": 1, "name": "Ember", "extends": "vigil", "icons": "pack",
					 "colours": {"accent": "#FF8A3D", "title": "#FF8A3D", "textPrimary": "#FFF4EA", "surface": "#D9140C08",
					             "chatPrefix": "#FF8A3D", "raised": "#F2241309", "inset": "#D6180C05", "border": "#99A0522A",
					             "borderHover": "#FFC08060", "accentDeep": "#FFB0451A",
					             "danger": "#FFFF2BD6", "mage": "#FF1FD1B8", "gold": "#FFFFB000"},
					 "defaults": {"starred_mobs.panel": false}}
					""");
			// Its icon in the picker and two sigils of its own (Run's on the sample panel, the key's on the sample alert).
			ember(folder.resolve("pack.png"), 32);
			Files.createDirectories(folder.resolve("textures/sigils"));
			ember(folder.resolve("textures/sigils/run_info.png"), 16);
			ember(folder.resolve("textures/sigils/key.png"), 16);
			// One with a problem and one that can't be read, for the picker's picture.
			Files.createDirectories(odd);
			Files.writeString(odd.resolve("theme.json"), """
					{"name": "Odd", "extends": "competitive", "colours": {"accent": "red"}, "defaults": {"no_such": true}}
					""");
			Files.createDirectories(broken);
			Files.writeString(broken.resolve("theme.json"), "{");
		} catch (IOException e) {
			throw new AssertionError("Can't write the pack", e);
		}
		command(context, "dk theme reload");
		context.waitTicks(SETTLE_TICKS);
		check(ThemeRegistry.installed().find("ember").isPresent(), "The pack isn't read: " + ThemeRegistry.installed().allProblems());
		command(context, "dk set theme ember");
		String drawn = context.computeOnClient(mc -> Look.current().spec().id());
		check(drawn.equals("ember"), "The pack is chosen, but " + drawn + " is drawn");
		check(ThemeRegistry.installed().problems("odd").size() == 2, "Odd's problems: " + ThemeRegistry.installed().problems("odd"));
		check(ThemeRegistry.installed().find("broken").isEmpty(), "A broken pack can't be picked");
		check(ThemeRegistry.installed().images("ember").size() == 3, "Ember's pictures: " + ThemeRegistry.installed().images("ember")
				+ ThemeRegistry.installed().problems("ember"));
		int prefix = context.computeOnClient(mc -> Look.current().colour(ColourRole.CHAT_PREFIX));
		check(prefix == 0xFFFF8A3D, "[DK] isn't in Ember's chatPrefix: " + Integer.toHexString(prefix));
		int raised = context.computeOnClient(mc -> MenuColours.current().raised());
		check(raised == 0xF2241309, "The menus aren't in Ember's raised: " + Integer.toHexString(raised));
		// State and class colours reach the HUD: magenta danger, teal mage, amber gold.
		int danger = context.computeOnClient(mc -> Look.current().text(Theme.DANGER));
		int mage = context.computeOnClient(mc -> Look.current().paint(Theme.CLASS_MAGE));
		int goldDeep = context.computeOnClient(mc -> Look.current().paint(Theme.GOLD_DEEP));
		check(danger == 0xFFFF2BD6 && mage == 0xFF1FD1B8, "Ember's danger/mage don't reach the HUD: " + Integer.toHexString(danger)
				+ " " + Integer.toHexString(mage));
		check(goldDeep == Theme.GOLD_DEEP, "Ember leaves goldDeep: Vigil's, " + Integer.toHexString(goldDeep));
		// Accent words in chat lines and the wordmark's "Kit" are Ember's orange.
		int chatAccent = context.computeOnClient(mc -> Look.current().chat(Theme.ACCENT));
		int kit = context.computeOnClient(mc -> MenuColours.current().accent());
		check(chatAccent == 0xFFFF8A3D && kit == 0xFFFF8A3D, "Ember's accent doesn't reach chat or the brand: "
				+ Integer.toHexString(chatAccent) + " " + Integer.toHexString(kit));
		guiScale(context, 2);
		settings(context, "packs-scale2");
		editor(context, "ember-scale2");
		clickGui(context, "ember-scale2");
		// The theme drawn now (Ember) as a new pack: written, read back, the same theme under another name.
		command(context, "dk theme export Mine");
		Path mine = ThemePackFolder.folder().resolve("Mine");
		check(Files.isRegularFile(mine.resolve("theme.json")), "export wrote no file");
		check(ThemeRegistry.installed().problems("mine").isEmpty(), "Mine's problems: " + ThemeRegistry.installed().problems("mine"));
		check(ThemeRegistry.installed().find("mine").map(t -> t.colours().equals(ThemeRegistry.installed().find("ember").orElseThrow().colours()))
				.orElse(false), "export didn't read back as Ember");
		try {
			for (Path p : List.of(folder, odd, broken, mine)) {
				try (var all = Files.walk(p)) {
					for (Path q : all.sorted(java.util.Comparator.reverseOrder()).toList()) Files.delete(q);
				}
			}
		} catch (IOException e) {
			throw new AssertionError("Can't remove the pack", e);
		}
		command(context, "dk theme reload");
		drawn = context.computeOnClient(mc -> Look.current().spec().id());
		check(drawn.equals("cryptlight"), "With the pack gone " + drawn + " is drawn, not Cryptlight");
		command(context, "dk set theme cryptlight");
	}

	/**
	 * A small ember as a PNG, {@code size} px square: a flame of three oranges on a dark stone, drawn with the game's own
	 * {@link NativeImage} so the pack's pictures go the way a player's would.
	 */
	private static void ember(Path file, int size) throws IOException {
		try (NativeImage img = new NativeImage(size, size, true)) {
			float c = (size - 1) / 2f;
			for (int y = 0; y < size; y++) {
				for (int x = 0; x < size; x++) {
					float dx = Math.abs(x - c) / c, dy = (y - c) / c;
					// A drop: narrow at the top, round at the bottom.
					float width = dy < 0 ? (1 + dy) * 0.7f : (float) Math.sqrt(Math.max(0, 1 - dy * dy)) * 0.7f;
					int argb = 0;
					if (dx <= width) argb = dx < width * 0.35f && dy > -0.1f ? 0xFFFFE08A : dx < width * 0.7f ? 0xFFFF8A3D : 0xFFB8401A;
					else if (size > 16) argb = 0xFF1C120E;
					img.setPixel(x, y, argb);
				}
			}
			img.writeToFile(file);
		}
	}

	/**
	 * At GUI scale 3 one notch of the wheel over a panel gives each of the font's pixels three real ones instead of two. The panel keeps its
	 * place in the column, and no other lies on it.
	 */
	private static void wheel(ClientGameTestContext context) {
		guiScale(context, 3);
		command(context, "dk set hudScale 67");
		open(context, "dk gui", HudEditorScreen.class);
		HudEditor editor = context.computeOnClient(mc -> field(mc.gui.screen(), "editor", HudEditor.class));
		String id = editor.shown().getFirst().id();
		check(pixels(context, editor, id) == 2f, "67% draws " + pixels(context, editor, id) + " pixels for one, not 2");
		Rect r = context.computeOnClient(mc -> editor.rect(id));
		context.getInput().setCursorPos((r.x() + 20) * 3, (r.y() + 20) * 3);
		context.waitTick();
		context.getInput().scroll(1);
		context.waitTicks(SETTLE_TICKS);
		check(pixels(context, editor, id) == 3f, "After one notch " + pixels(context, editor, id) + " pixels for one, not 3");
		String on = context.computeOnClient(mc -> {
			Rect now = editor.rect(id);
			if (now.x() != r.x() || now.y() != r.y()) return "has moved to " + now;
			for (int i = 1; i < editor.shown().size(); i++) {
				Rect o = editor.rect(editor.shown().get(i).id());
				if (o.x() < now.right() && now.x() < o.right() && o.y() < now.bottom() && now.y() < o.bottom()) return "is under " + editor.shown().get(i).id();
			}
			return null;
		});
		check(on == null, "The scaled panel " + on);
		context.takeScreenshot("editor-wheel-scale3");
		click(context, HudEditor.BUTTON_RESET_ALL);
		close(context);
		command(context, "dk set hudScale 100");
	}

	/**
	 * A right click sets a panel small: its header line alone, a "Small" pill beside the scale in its name tag, and it keeps its
	 * place in the column. In every theme at GUI scale 4 ({@code editor-small-<theme>-s4}), and Cryptlight at 2. Undo puts it back.
	 */
	private static void small(ClientGameTestContext context) {
		for (String theme : THEMES) {
			for (int scale : new int[] {4, 2}) {
				if (scale == 2 && !theme.equals("cryptlight")) continue;
				command(context, "dk set theme " + theme);
				guiScale(context, scale);
				open(context, "dk gui", HudEditorScreen.class);
				HudEditor editor = context.computeOnClient(mc -> field(mc.gui.screen(), "editor", HudEditor.class));
				String id = editor.shown().getFirst().id();
				Rect r = context.computeOnClient(mc -> editor.rect(id));
				context.getInput().setCursorPos((r.x() + 4) * scale, (r.y() + 4) * scale);
				context.waitTick();
				context.getInput().pressMouse(InputConstants.MOUSE_BUTTON_RIGHT);
				context.waitTicks(SETTLE_TICKS);
				check(context.computeOnClient(mc -> editor.isSmall(id)), "A right click didn't set " + id + " small");
				Rect now = context.computeOnClient(mc -> editor.rect(id));
				check(now.x() == r.x() && now.y() == r.y() && now.h() <= 18 * 2 && now.h() < r.h(),
						"Small " + id + " is " + now + ", was " + r);
				context.takeScreenshot("editor-small-" + theme + "-s" + scale);
				check(context.computeOnClient(mc -> editor.undo() && !editor.isSmall(id)), "Undo didn't put " + id + " back");
				close(context);
			}
		}
		command(context, "dk set theme cryptlight");
		guiScale(context, 4);
	}

	/** Real pixels for one of the font's, at GUI scale 3. */
	private static float pixels(ClientGameTestContext context, HudEditor editor, String id) {
		return context.computeOnClient(mc -> editor.drawScale(id) * 3);
	}

	private static void settings(ClientGameTestContext context, String name) {
		open(context, "dk classic", ConfigScreen.class);
		context.takeScreenshot("settings-" + name);
		if (name.equals("cryptlight-scale2") || name.endsWith("scale4")) classicByHand(context, name);
		terminalCard(context, "settings-terminal-" + name);
		alertsCard(context, "settings-alerts-" + name);
		if (name.endsWith("scale2")) noMatch(context, "settings-nomatch-" + name);
		close(context);
	}

	/**
	 * {@code /dk clickgui}: the panels as they start, with a module of each panel open (General's settings, the
	 * Terminal helper's options), and a search. In the first theme a real click switches a module and back.
	 */
	private static OptionValues terminalOptions() {
		return DungeonKit.CONFIG.feature(TerminalHelperFeature.SPEC.id()).orElseThrow().options();
	}

	private static void clickGui(ClientGameTestContext context, String name) {
		open(context, "dk clickgui", ClickGuiScreen.class);
		context.takeScreenshot("clickgui-" + name);
		if (name.equals("cryptlight-scale2")) realClickSwitches(context);
		context.runOnClient(mc -> {
			ClickGuiModel model = ((ClickGuiScreen) mc.gui.screen()).model();
			for (ClickPanel p : model.panels()) {
				for (ClickModule m : p.modules()) {
					boolean open = m.id().equals(ConfigScreenModel.GLOBAL_ID) || m.id().equals(TerminalHelperFeature.SPEC.id());
					if (open != m.expanded()) model.toggleExpanded(p, m);
				}
			}
		});
		if (name.equals("cryptlight-scale2")) {
			// Mid-ease: the opening modules are between closed and open, and the drawn rows are clipped.
			context.waitTicks(1);
			context.takeScreenshot("clickgui-opening");
		}
		context.waitTicks(SETTLE_TICKS);
		boolean settled = context.computeOnClient(mc -> {
			ClickGuiModel model = ((ClickGuiScreen) mc.gui.screen()).model();
			ClickModule global = model.panels().getFirst().modules().getFirst();
			return global.expanded() && global.height() > ClickGuiLayout.MODULE_H;
		});
		check(settled, "The opened module never reached its height");
		context.takeScreenshot("clickgui-open-" + name);
		// One option off its default: its row shows the reset mark, then back.
		context.runOnClient(mc -> terminalOptions().set(TerminalHelperFeature.BLOCK_WRONG_KEY, true));
		context.waitTicks(SETTLE_TICKS);
		context.takeScreenshot("clickgui-reset-" + name);
		context.runOnClient(mc -> terminalOptions().set(TerminalHelperFeature.BLOCK_WRONG_KEY, false));
		if (name.equals("cryptlight-scale2") || name.endsWith("scale4")) {
			// Keyboard: real Tab presses reach the model, then the focus goes on to an option row of Terminal
			// helper, whose brackets and tooltip (beside them, not at the mouse) are pictured.
			// (Tab goes on from what was clicked last, so where it lands depends on the clicks before: only check it moves.)
			context.getInput().pressKey(InputConstants.KEY_TAB);
			ClickGuiModel.Hit first = context.computeOnClient(mc -> ((ClickGuiScreen) mc.gui.screen()).model().focus());
			context.getInput().pressKey(InputConstants.KEY_TAB);
			ClickGuiModel.Hit second = context.computeOnClient(mc -> ((ClickGuiScreen) mc.gui.screen()).model().focus());
			check(first.kind() != ClickGuiModel.Kind.NONE && !second.equals(first), "Real Tab presses move the ClickGUI's focus");
			context.runOnClient(mc -> {
				ClickGuiModel model = ((ClickGuiScreen) mc.gui.screen()).model();
				for (int i = 0; i < 300; i++) {
					model.focusNext(1);
					ClickGuiModel.Hit f = model.focus();
					if (f.row() != null && f.module().id().equals(TerminalHelperFeature.SPEC.id())) break;
				}
			});
			context.waitTicks(SETTLE_TICKS);
			check(context.computeOnClient(mc -> ((ClickGuiScreen) mc.gui.screen()).model().focusRect() != null),
					"The ClickGUI's focus reached an option row of Terminal helper");
			context.takeScreenshot("clickgui-focus-" + name);
		}
		context.runOnClient(mc -> ((ClickGuiScreen) mc.gui.screen()).model().paste("sound"));
		context.waitTicks(SETTLE_TICKS);
		boolean found = context.computeOnClient(mc -> {
			ClickGuiModel model = ((ClickGuiScreen) mc.gui.screen()).model();
			return model.searching() && model.panels().stream().anyMatch(model::shows);
		});
		check(found, "The ClickGUI search finds modules for \"sound\"");
		context.takeScreenshot("clickgui-search-" + name);
		if (name.equals("cryptlight-scale2") || name.endsWith("scale4")) {
			// A search that finds nothing says so instead of leaving an empty screen. Every theme at
			// GUI scale 4, where the line has the least room (checked in every theme).
			context.runOnClient(mc -> {
				ClickGuiModel model = ((ClickGuiScreen) mc.gui.screen()).model();
				model.clearSearch();
				model.paste("zzqx");
			});
			context.waitTicks(SETTLE_TICKS);
			check(context.computeOnClient(mc -> ((ClickGuiScreen) mc.gui.screen()).model().noMatch()),
					"The ClickGUI says when a search finds nothing");
			context.takeScreenshot("clickgui-nomatch-" + name);
		}
		context.getInput().pressKey(InputConstants.KEY_ESCAPE); // clears the search
		context.waitTicks(SETTLE_TICKS);
		boolean stillOpen = context.computeOnClient(mc -> mc.gui.screen() instanceof ClickGuiScreen s && !s.model().searching());
		check(stillOpen, "The first Esc only clears the ClickGUI search");
		close(context);
		if (name.equals("cryptlight-scale2")) settingsWays(context);
	}

	/**
	 * Plain {@code /dk} opens the ClickGUI, moved and folded panels are there again on the next open,
	 * "Reset" puts them back, the "Classic" button opens the classic screen, and with "ClickGUI" off {@code /dk} opens
	 * the classic screen.
	 */
	private static void settingsWays(ClientGameTestContext context) {
		open(context, "dk", ClickGuiScreen.class);
		int[] moved = context.computeOnClient(mc -> {
			ClickGuiModel m = ((ClickGuiScreen) mc.gui.screen()).model();
			ClickPanel p = m.panel(Category.BOSS);
			m.press(p.header().x() + 3, p.header().y() + 3, ClickGuiModel.LEFT);
			m.drag(5000, 5000);
			m.release();
			m.fold(m.panel(Category.ALERTS), true);
			return new int[] {p.box().x(), p.box().y()};
		});
		context.waitTicks(SETTLE_TICKS);
		context.takeScreenshot("clickgui-moved");
		close(context);
		open(context, "dk", ClickGuiScreen.class);
		context.waitTicks(SETTLE_TICKS);
		boolean back = context.computeOnClient(mc -> {
			ClickGuiModel m = ((ClickGuiScreen) mc.gui.screen()).model();
			ClickPanel p = m.panel(Category.BOSS);
			return p.box().x() == moved[0] && p.box().y() == moved[1] && m.panel(Category.ALERTS).folded();
		});
		check(back, "Moved and folded ClickGUI panels are where they were left after reopening");
		double[] reset = buttonAt(context, ClickGuiModel.Kind.RESET);
		context.getInput().setCursorPos(reset[0], reset[1]);
		context.waitTick();
		context.getInput().pressMouse(InputConstants.MOUSE_BUTTON_LEFT);
		context.waitTicks(2);
		boolean clean = context.computeOnClient(mc -> {
			ClickGuiModel m = ((ClickGuiScreen) mc.gui.screen()).model();
			return m.places().isEmpty() && m.folds().isEmpty();
		});
		check(clean, "The Reset button puts every panel back");
		double[] classic = buttonAt(context, ClickGuiModel.Kind.CLASSIC);
		context.getInput().setCursorPos(classic[0], classic[1]);
		context.waitTick();
		context.takeScreenshot("clickgui-buttons");
		context.getInput().pressMouse(InputConstants.MOUSE_BUTTON_LEFT);
		context.waitForScreen(ConfigScreen.class);
		awayWithTheMouse(context);
		close(context);
		command(context, "dk toggle click_gui");
		open(context, "dk", ConfigScreen.class);
		close(context);
		command(context, "dk toggle click_gui");
		open(context, "dk", ClickGuiScreen.class);
		boolean fresh = context.computeOnClient(mc -> ((ClickGuiScreen) mc.gui.screen()).model().places().isEmpty());
		check(fresh, "After Reset the ClickGUI opens with the start layout");
		close(context);
	}

	/** Real (window) pixels of the middle of a ClickGUI button. */
	private static double[] buttonAt(ClientGameTestContext context, ClickGuiModel.Kind kind) {
		return context.computeOnClient(mc -> {
			Rect r = ((ClickGuiScreen) mc.gui.screen()).model().button(kind);
			double scale = mc.getWindow().getGuiScale();
			return new double[] {(r.x() + r.w() / 2.0) * scale, (r.y() + r.h() / 2.0) * scale};
		});
	}

	/** A real left click on the first Boss module switches its feature; a second one switches it back. */
	private static void realClickSwitches(ClientGameTestContext context) {
		double[] at = context.computeOnClient(mc -> {
			ClickPanel p = ((ClickGuiScreen) mc.gui.screen()).model().panel(Category.BOSS);
			Rect r = p.moduleRow(p.modules().getFirst());
			double scale = mc.getWindow().getGuiScale();
			return new double[] {(r.x() + r.w() / 2.0) * scale, (r.y() + r.h() / 2.0) * scale};
		});
		java.util.function.Function<net.minecraft.client.Minecraft, Boolean> on = mc ->
				((ClickGuiScreen) mc.gui.screen()).model().panel(Category.BOSS).modules().getFirst().on();
		boolean before = context.computeOnClient(on::apply);
		context.getInput().setCursorPos(at[0], at[1]);
		context.waitTick();
		context.getInput().pressMouse(InputConstants.MOUSE_BUTTON_LEFT);
		context.waitTicks(2);
		context.takeScreenshot("clickgui-clicked");
		check(context.computeOnClient(on::apply) != before, "A left click on a ClickGUI module switches it");
		context.getInput().pressMouse(InputConstants.MOUSE_BUTTON_LEFT);
		context.waitTicks(2);
		check(context.computeOnClient(on::apply) == before, "A second click switches it back");
		awayWithTheMouse(context);
	}

	/**
	 * The classic screen by real keys and a real click. With "Terminal helper" searched, two real Tabs reach its
	 * header and its switch, two real Enters switch it off and on again (brackets pictured: {@code settings-focus-<name>}),
	 * then two real clicks on the switch do the same, and the click takes the focus away.
	 */
	private static void classicByHand(ClientGameTestContext context, String name) {
		String id = TerminalHelperFeature.SPEC.id();
		context.runOnClient(mc -> field(mc.gui.screen(), "model", ConfigScreenModel.class).paste("Terminal helper"));
		context.waitTicks(SETTLE_TICKS);
		java.util.function.Function<net.minecraft.client.Minecraft, ConfigScreenModel.Hit> focus =
				mc -> field(mc.gui.screen(), "model", ConfigScreenModel.class).focus();
		java.util.function.Function<net.minecraft.client.Minecraft, Boolean> on =
				mc -> DungeonKit.CONFIG.feature(id).orElseThrow().enabled();
		boolean before = context.computeOnClient(on::apply);
		context.getInput().pressKey(InputConstants.KEY_TAB);
		ConfigScreenModel.Hit first = context.computeOnClient(focus::apply);
		check(first.kind() == ConfigScreenModel.Kind.CARD_HEADER && first.card().id().equals(id),
				"A real Tab in the classic screen reaches the found card's header, not " + first.kind());
		context.getInput().pressKey(InputConstants.KEY_TAB);
		ConfigScreenModel.Hit second = context.computeOnClient(focus::apply);
		check(second.kind() == ConfigScreenModel.Kind.TOGGLE, "A second real Tab reaches its switch, not " + second.kind());
		context.getInput().pressKey(InputConstants.KEY_RETURN);
		context.waitTicks(2);
		check(context.computeOnClient(on::apply) != before, "A real Enter on the switch switches the feature");
		context.getInput().pressKey(InputConstants.KEY_RETURN);
		context.waitTicks(SETTLE_TICKS);
		check(context.computeOnClient(on::apply) == before, "A second real Enter switches it back");
		context.takeScreenshot("settings-focus-" + name);
		double[] at = context.computeOnClient(mc -> {
			ConfigScreenModel model = field(mc.gui.screen(), "model", ConfigScreenModel.class);
			Rect r = model.cards().getFirst().toggle();
			double scale = mc.getWindow().getGuiScale();
			return new double[] {(r.x() + r.w() / 2.0) * scale, (r.y() + r.h() / 2.0) * scale};
		});
		context.getInput().setCursorPos(at[0], at[1]);
		context.waitTick();
		context.getInput().pressMouse(InputConstants.MOUSE_BUTTON_LEFT);
		context.waitTicks(2);
		check(context.computeOnClient(on::apply) != before, "A real click on the switch switches the feature");
		check(context.computeOnClient(focus::apply).kind() == ConfigScreenModel.Kind.NONE, "A click takes the focus away");
		context.getInput().pressMouse(InputConstants.MOUSE_BUTTON_LEFT);
		context.waitTicks(2);
		check(context.computeOnClient(on::apply) == before, "A second real click switches it back");
		awayWithTheMouse(context);
		context.runOnClient(mc -> field(mc.gui.screen(), "model", ConfigScreenModel.class).clearSearch());
		context.waitTicks(SETTLE_TICKS);
	}

	/**
	 * Alerts with its first card open, for the sliders, choices and the alert sample; then back to All. The card is shut
	 * again, so the next pictures start as before.
	 */
	private static void alertsCard(ClientGameTestContext context, String picture) {
		String id = context.computeOnClient(mc -> {
			ConfigScreenModel model = field(mc.gui.screen(), "model", ConfigScreenModel.class);
			model.selectCategory(Category.ALERTS);
			model.layout(mc.getWindow().getGuiScaledWidth(), mc.getWindow().getGuiScaledHeight());
			String first = model.cards().get(0).id();
			if (!model.isExpanded(first)) model.toggleExpanded(first);
			return first;
		});
		context.waitTicks(SETTLE_TICKS);
		context.takeScreenshot(picture);
		context.runOnClient(mc -> {
			ConfigScreenModel model = field(mc.gui.screen(), "model", ConfigScreenModel.class);
			if (model.isExpanded(id)) model.toggleExpanded(id);
			model.selectCategory(null);
		});
		context.waitTicks(SETTLE_TICKS);
	}

	/** A search that matches nothing, for the empty state. */
	private static void noMatch(ClientGameTestContext context, String picture) {
		context.runOnClient(mc -> field(mc.gui.screen(), "model", ConfigScreenModel.class).paste("zombie horse"));
		context.waitTicks(SETTLE_TICKS);
		context.takeScreenshot(picture);
		context.runOnClient(mc -> field(mc.gui.screen(), "model", ConfigScreenModel.class).clearSearch());
		context.waitTicks(SETTLE_TICKS);
	}

	/** The Terminal helper card found by the search and opened: its chest pieces and the board preview. */
	private static void terminalCard(ClientGameTestContext context, String picture) {
		context.runOnClient(mc -> {
			ConfigScreenModel model = field(mc.gui.screen(), "model", ConfigScreenModel.class);
			model.paste("Terminal helper");
			if (!model.isExpanded(TerminalHelperFeature.SPEC.id())) model.toggleExpanded(TerminalHelperFeature.SPEC.id());
		});
		context.waitTicks(SETTLE_TICKS);
		boolean board = context.computeOnClient(mc -> {
			ConfigScreenModel model = field(mc.gui.screen(), "model", ConfigScreenModel.class);
			return model.isExpanded(TerminalHelperFeature.SPEC.id());
		});
		check(board, "The Terminal helper card is open");
		context.takeScreenshot(picture);
		context.runOnClient(mc -> field(mc.gui.screen(), "model", ConfigScreenModel.class).clearSearch()); // else Esc clears it
	}

	private static void editor(ClientGameTestContext context, String name) {
		open(context, "dk gui", HudEditorScreen.class);
		for (HudScene scene : HudScene.values()) {
			HudScene shown = context.computeOnClient(mc -> field(mc.gui.screen(), "editor", HudEditor.class).scene());
			check(shown == scene, "The editor shows " + shown + ", not " + scene);
			context.takeScreenshot("editor-" + name + "-" + scene.name().toLowerCase(Locale.ROOT));
			click(context, HudEditor.BUTTON_SCENE);
		}
		// once the hint has had its time, the header steps aside from the panels under it (GUI scale 4).
		boolean covered = context.computeOnClient(mc -> {
			Rect h = field(mc.gui.screen(), "chrome", EditorChrome.class).header();
			return field(mc.gui.screen(), "editor", HudEditor.class).anyElementIn(h.x(), h.y(), h.w(), h.h());
		});
		boolean read = !covered;
		for (int i = 0; i < 400 && !read; i += 10) {
			context.waitTicks(10);
			read = context.computeOnClient(mc -> field(mc.gui.screen(), "chrome", EditorChrome.class).aside(
					field(mc.gui.screen(), "editor", HudEditor.class), Util.getMillis()));
		}
		check(read, "The editor's header steps aside from the panels under it");
		context.waitTicks(SETTLE_TICKS);
		context.takeScreenshot("editor-" + name + "-read");
		close(context);
	}

	/**
	 * The HUD editor with every feature switched off: in the scene Clearing nothing is drawn, so it says
	 * so in one line. Every feature is switched back as it was.
	 */
	private static void emptyEditor(ClientGameTestContext context, String name) {
		List<String> wereOn = context.computeOnClient(mc -> {
			List<String> on = DungeonKit.CONFIG.features().stream().filter(FeatureSettings::enabled).map(FeatureSettings::id).toList();
			DungeonKit.CONFIG.features().forEach(f -> f.setEnabled(false));
			return on;
		});
		try {
			open(context, "dk gui", HudEditorScreen.class);
			click(context, HudEditor.BUTTON_SCENE);
			context.waitTicks(SETTLE_TICKS);
			String note = context.computeOnClient(mc -> field(mc.gui.screen(), "editor", HudEditor.class).emptyNote());
			check(HudEditor.EMPTY_ALL_OFF.equals(note), "The empty editor says: " + note);
			context.takeScreenshot("editor-empty-" + name);
			close(context);
		} finally {
			context.runOnClient(mc -> wereOn.forEach(id -> DungeonKit.CONFIG.feature(id).orElseThrow().setEnabled(true)));
		}
	}

	/** Presses one of the editor's buttons with the mouse, and takes the mouse away again: its tooltip would be in the picture. */
	private static void click(ClientGameTestContext context, int button) {
		double[] at = context.computeOnClient(mc -> {
			Rect r = field(mc.gui.screen(), "buttons", ButtonBar.class).rect(button);
			double scale = mc.getWindow().getGuiScale();
			return new double[] {(r.x() + r.w() / 2.0) * scale, (r.y() + r.h() / 2.0) * scale};
		});
		context.getInput().setCursorPos(at[0], at[1]);
		context.waitTick();
		context.getInput().pressMouse(InputConstants.MOUSE_BUTTON_LEFT);
		context.waitTick();
		awayWithTheMouse(context);
	}

	private static void open(ClientGameTestContext context, String command, Class<? extends Screen> screen) {
		command(context, command);
		context.waitForScreen(screen);
		awayWithTheMouse(context);
	}

	/** Into the top left corner: the panels keep a margin there, so nothing is hovered. */
	private static void awayWithTheMouse(ClientGameTestContext context) {
		context.getInput().setCursorPos(0, 0);
		context.waitTicks(SETTLE_TICKS);
	}

	private static void close(ClientGameTestContext context) {
		context.getInput().pressKey(InputConstants.KEY_ESCAPE);
		context.waitForScreen(null);
		context.waitTicks(SETTLE_TICKS);
	}

	private static <T> T field(Object owner, String name, Class<T> type) {
		try {
			Field f = owner.getClass().getDeclaredField(name);
			f.setAccessible(true);
			return type.cast(f.get(owner));
		} catch (ReflectiveOperationException e) {
			throw new AssertionError(e);
		}
	}
}
