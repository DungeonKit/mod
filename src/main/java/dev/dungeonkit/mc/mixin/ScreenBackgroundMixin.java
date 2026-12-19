package dev.dungeonkit.mc.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import dev.dungeonkit.mc.screens.ScreenSkin;
import dev.dungeonkit.mc.screens.TitleSkin;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

/**
 * The screens the title leads to (world select, server list, options …, {@code ScreenSkin.MENUS}) on the title's backdrop
 * (docs/DESIGN.md "Themed screens"): the panorama is our backdrop, the blur and the menu background texture are
 * left out. Only before a world is loaded (the game draws the panorama only then); exact classes only. Draw-only. Anything that
 * throws turns that screen class back to vanilla for the session. Java: a mixin on the game's {@code Screen}.
 */
@Mixin(Screen.class)
public abstract class ScreenBackgroundMixin {
	@Shadow
	public int width;
	@Shadow
	public int height;

	@Shadow
	protected abstract void extractPanorama(GuiGraphicsExtractor g, float partial);

	/** A redirect, not a wrap: MixinExtras' wraps land after {@code MixinReport} looks, so this one tells it the hook took hold. */
	@Redirect(method = "extractBackground", at = @At(value = "INVOKE",
			target = "Lnet/minecraft/client/gui/screens/Screen;extractPanorama(Lnet/minecraft/client/gui/GuiGraphicsExtractor;F)V"))
	private void dungeonkit$menuBackdrop(Screen screen, GuiGraphicsExtractor g, float partial) {
		if (ScreenSkin.menuBackdrop(screen)) {
			try {
				TitleSkin.menuBackdrop(g, screen);
				return;
			} catch (Throwable e) {
				ScreenSkin.fail(screen.getClass(), e);
			}
		}
		extractPanorama(g, partial);
	}

	@WrapOperation(method = "extractBackground", at = @At(value = "INVOKE",
			target = "Lnet/minecraft/client/gui/screens/Screen;extractBlurredBackground(Lnet/minecraft/client/gui/GuiGraphicsExtractor;)V"))
	private void dungeonkit$blur(Screen screen, GuiGraphicsExtractor g, Operation<Void> original) {
		if (!ScreenSkin.menuBackdrop(screen)) original.call(screen, g);
	}

	@WrapOperation(method = "extractBackground", at = @At(value = "INVOKE",
			target = "Lnet/minecraft/client/gui/screens/Screen;extractMenuBackground(Lnet/minecraft/client/gui/GuiGraphicsExtractor;)V"))
	private void dungeonkit$menuTexture(Screen screen, GuiGraphicsExtractor g, Operation<Void> original) {
		if (!ScreenSkin.menuBackdrop(screen)) original.call(screen, g);
	}
}
