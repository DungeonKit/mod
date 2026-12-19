package dev.dungeonkit.mc.mixin;

import dev.dungeonkit.mc.screens.MenuSkin;
import dev.dungeonkit.mc.screens.ScreenSkin;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.AbstractStringWidget;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.components.StringWidget;
import net.minecraft.network.chat.Component;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * A menu screen's title in the window header's style: the screens the title leads to put their name in a
 * {@link StringWidget} at the top ({@code HeaderAndFooterLayout.addTitleHeader}); while {@code ScreenSkin.menuWidgetsNow()} that
 * one widget (its text is the screen's title) is drawn in the theme's window title colour with the window's rule under it, in
 * the same place. Text that doesn't fit (the game would clip it) and every other string widget stay the game's. Draw-only.
 */
@Mixin(AbstractStringWidget.class)
public abstract class StringWidgetMixin extends AbstractWidget {
	protected StringWidgetMixin(int x, int y, int w, int h, Component message) {
		super(x, y, w, h, message);
	}

	@Shadow
	protected abstract Font getFont();

	@Inject(method = "extractWidgetRenderState", at = @At("HEAD"), cancellable = true)
	private void dungeonkit$screenTitle(GuiGraphicsExtractor g, int mouseX, int mouseY, float a, CallbackInfo ci) {
		if (!((Object) this instanceof StringWidget) || !ScreenSkin.menuWidgetsNow()) return;
		var screen = Minecraft.getInstance().gui.screen();
		if (screen == null || !getMessage().equals(screen.getTitle())) return;
		try {
			if (MenuSkin.screenTitle(g, getFont(), getMessage(), getX(), getY(), getWidth(), getHeight())) ci.cancel();
		} catch (Throwable e) {
			ScreenSkin.fail(screen.getClass(), e);
		}
	}
}
