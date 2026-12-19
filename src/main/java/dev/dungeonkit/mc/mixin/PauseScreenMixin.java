package dev.dungeonkit.mc.mixin;

import dev.dungeonkit.core.hud.Rect;
import dev.dungeonkit.core.screens.PauseLayout;
import dev.dungeonkit.mc.screens.PauseSkin;
import dev.dungeonkit.mc.screens.ScreenSkin;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.StringWidget;
import net.minecraft.client.gui.screens.PauseScreen;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * The themed pause menu (docs/DESIGN.md "Themed screens", "Pause menu"): a window round the game's buttons with the title in
 * its header, and the DungeonKit row under them. Draw-only for the game's widgets: none of them moves, and the game's centred
 * title is only hidden while ours is drawn. The row's two buttons are the only widgets we add to another screen (docs/DESIGN.md "Pause menu").
 * Anything that throws turns the pause menu back to vanilla for the session ({@code ScreenSkin.fail}).
 */
@Mixin(PauseScreen.class)
public abstract class PauseScreenMixin extends Screen {
	@Unique
	private StringWidget dungeonkit$title;
	@Unique
	private String dungeonkit$titleText = "";
	@Unique
	private Button dungeonkit$settings, dungeonkit$hud;
	/** Worked out at the first frame after {@code init}, when other mods have added their buttons too. */
	@Unique
	private PauseLayout dungeonkit$layout;
	@Unique
	private boolean dungeonkit$laidOut;

	protected PauseScreenMixin(Component title) {
		super(title);
	}

	@Inject(method = "init", at = @At("TAIL"))
	private void dungeonkit$init(CallbackInfo ci) {
		dungeonkit$layout = null;
		dungeonkit$laidOut = false;
		dungeonkit$title = null;
		dungeonkit$settings = dungeonkit$hud = null;
		dungeonkit$titleText = title.getString();
		for (var child : children()) {
			if (child instanceof StringWidget w && w.getMessage() == title) dungeonkit$title = w;
		}
		Screen self = this;
		if (!ScreenSkin.dkRow(self)) return;
		dungeonkit$settings = addRenderableWidget(Button.builder(Component.literal("DungeonKit"), b -> ScreenSkin.openSettings())
				.bounds(0, 0, PauseLayout.ROW_W, PauseLayout.ROW_H).build());
		dungeonkit$hud = addRenderableWidget(Button.builder(Component.literal("HUD editor"), b -> ScreenSkin.openHudEditor())
				.bounds(0, 0, PauseLayout.ROW_W, PauseLayout.ROW_H).build());
		// Hidden until the first frame puts them under the game's buttons.
		dungeonkit$settings.visible = dungeonkit$hud.visible = false;
	}

	@Inject(method = "extractBackground", at = @At("TAIL"))
	private void dungeonkit$window(GuiGraphicsExtractor g, int mouseX, int mouseY, float partial, CallbackInfo ci) {
		Screen self = this;
		if (!ScreenSkin.themes(self)) return;
		try {
			if (!dungeonkit$laidOut) dungeonkit$layOut();
			if (dungeonkit$layout != null) PauseSkin.window(g, font, dungeonkit$layout, dungeonkit$titleText);
		} catch (Throwable e) {
			ScreenSkin.fail(self.getClass(), e);
		}
	}

	/** Before the widgets: the game's title and our row show only while the window is drawn. */
	@Inject(method = "extractRenderState", at = @At("HEAD"))
	private void dungeonkit$widgets(GuiGraphicsExtractor g, int mouseX, int mouseY, float partial, CallbackInfo ci) {
		Screen self = this;
		boolean ours = ScreenSkin.themes(self) && dungeonkit$layout != null;
		if (dungeonkit$title != null) dungeonkit$title.visible = !ours;
		boolean row = ours && dungeonkit$layout.getRow();
		if (dungeonkit$settings != null) dungeonkit$settings.visible = dungeonkit$hud.visible = row;
	}

	/** The window from the game's widgets (and other mods'), then the row under them. */
	@Unique
	private void dungeonkit$layOut() {
		dungeonkit$laidOut = true;
		List<Rect> widgets = new ArrayList<>();
		for (var child : children()) {
			if (child instanceof AbstractWidget w && w != dungeonkit$title && w != dungeonkit$settings && w != dungeonkit$hud && w.visible) {
				widgets.add(new Rect(w.getX(), w.getY(), w.getWidth(), w.getHeight()));
			}
		}
		dungeonkit$layout = PauseLayout.of(widgets, width, height, dungeonkit$settings != null);
		if (dungeonkit$layout != null && dungeonkit$layout.getRow()) {
			dungeonkit$settings.setPosition(dungeonkit$layout.getRowX(), dungeonkit$layout.getRowY());
			dungeonkit$hud.setPosition(dungeonkit$layout.getRowX2(), dungeonkit$layout.getRowY());
		}
	}
}
