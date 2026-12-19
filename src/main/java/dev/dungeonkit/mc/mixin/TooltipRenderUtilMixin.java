package dev.dungeonkit.mc.mixin;

import dev.dungeonkit.mc.screens.ScreenSkin;
import dev.dungeonkit.mc.screens.TooltipSkin;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.inventory.tooltip.TooltipRenderUtil;
import net.minecraft.resources.Identifier;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Tooltips on themed screens (docs/DESIGN.md "Themed screens", Pieces: Tooltip): the theme's plate in place of the game's
 * sprite, same size and place. An item with its own tooltip style keeps it; so does every tooltip on a screen we don't theme.
 * If drawing ours throws, the game's is drawn and tooltips stay the game's for the session.
 */
@Mixin(TooltipRenderUtil.class)
public abstract class TooltipRenderUtilMixin {
	private static boolean dungeonkit$failed;

	@Inject(method = "extractTooltipBackground", at = @At("HEAD"), cancellable = true)
	private static void dungeonkit$tooltip(GuiGraphicsExtractor g, int x, int y, int w, int h, Identifier style, CallbackInfo ci) {
		if (style != null || dungeonkit$failed || !ScreenSkin.tooltipsNow()) return;
		try {
			TooltipSkin.background(g, x, y, w, h);
			ci.cancel();
		} catch (Throwable e) {
			dungeonkit$failed = true;
			ScreenSkin.fail(TooltipRenderUtil.class, e);
		}
	}
}
