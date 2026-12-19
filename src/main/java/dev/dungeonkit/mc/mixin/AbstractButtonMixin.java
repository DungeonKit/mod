package dev.dungeonkit.mc.mixin;

import dev.dungeonkit.mc.screens.ScreenSkin;
import dev.dungeonkit.mc.screens.TitleSkin;
import java.util.function.Supplier;
import com.mojang.blaze3d.platform.InputConstants;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.AbstractButton;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.network.chat.Component;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Buttons on a themed screen get the theme's face in place of the game's sprite (docs/DESIGN.md "Themed screens"), every
 * button there, including ones other mods add; on any other screen nothing changes. Only the sprite: the label, clicks, keys
 * and narration are the game's.
 */
@Mixin(AbstractButton.class)
public abstract class AbstractButtonMixin extends AbstractWidget {
	@Shadow
	private Supplier<Boolean> overrideRenderHighlightedSprite;

	protected AbstractButtonMixin(int x, int y, int w, int h, Component message) {
		super(x, y, w, h, message);
	}

	/** Whether the left button is held: the game's own {@code isLeftPressed} is only kept with no screen open. */
	private static boolean dungeonkit$leftHeld() {
		var held = ((MouseHandlerAccessor) Minecraft.getInstance().mouseHandler).dungeonkit$activeButton();
		return held != null && held.button() == InputConstants.MOUSE_BUTTON_LEFT;
	}

	@Inject(method = "extractDefaultSprite", at = @At("HEAD"), cancellable = true)
	private void dungeonkit$face(GuiGraphicsExtractor g, CallbackInfo ci) {
		if (!ScreenSkin.buttonsNow()) return;
		try {
			boolean hot = overrideRenderHighlightedSprite != null ? overrideRenderHighlightedSprite.get() : isHovered();
			TitleSkin.button(g, getX(), getY(), getWidth(), getHeight(), active, hot, isFocused(), alpha, ScreenSkin.windowNow(),
				hot && dungeonkit$leftHeld());
			ci.cancel();
		} catch (Throwable e) {
			var screen = Minecraft.getInstance().gui.screen();
			if (screen != null) ScreenSkin.fail(screen.getClass(), e);
		}
	}
}
