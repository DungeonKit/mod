package dev.dungeonkit.mc.mixin;

import com.mojang.renderpearl.api.pipeline.RenderPipeline;
import dev.dungeonkit.mc.screens.MenuSkin;
import dev.dungeonkit.mc.screens.ScreenSkin;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.AbstractSliderButton;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

/**
 * Sliders (options' volume, FOV, brightness …) on a screen whose buttons are themed: the button's face for the
 * track and a plate for the handle, in place of the game's stone sprites. Only the sprites: value, dragging, keys and label
 * are the game's. Draw-only.
 */
@Mixin(AbstractSliderButton.class)
public abstract class SliderMixin extends AbstractWidget {
	protected SliderMixin(int x, int y, int w, int h, Component message) {
		super(x, y, w, h, message);
	}

	@Redirect(method = "extractWidgetRenderState", at = @At(value = "INVOKE", ordinal = 0,
			target = "Lnet/minecraft/client/gui/GuiGraphicsExtractor;blitSprite(Lcom/mojang/renderpearl/api/pipeline/RenderPipeline;Lnet/minecraft/resources/Identifier;IIIII)V"))
	private void dungeonkit$sliderTrack(GuiGraphicsExtractor g, RenderPipeline pipeline, Identifier sprite, int x, int y, int w, int h, int colour) {
		if (ScreenSkin.buttonsNow()) {
			try {
				MenuSkin.sliderTrack(g, x, y, w, h, active, isFocused(), alpha);
				return;
			} catch (Throwable e) {
				dungeonkit$fail(e);
			}
		}
		g.blitSprite(pipeline, sprite, x, y, w, h, colour);
	}

	@Redirect(method = "extractWidgetRenderState", at = @At(value = "INVOKE", ordinal = 1,
			target = "Lnet/minecraft/client/gui/GuiGraphicsExtractor;blitSprite(Lcom/mojang/renderpearl/api/pipeline/RenderPipeline;Lnet/minecraft/resources/Identifier;IIIII)V"))
	private void dungeonkit$sliderHandle(GuiGraphicsExtractor g, RenderPipeline pipeline, Identifier sprite, int x, int y, int w, int h, int colour) {
		if (ScreenSkin.buttonsNow()) {
			try {
				MenuSkin.sliderHandle(g, x, y, w, h, active, isHovered(), alpha);
				return;
			} catch (Throwable e) {
				dungeonkit$fail(e);
			}
		}
		g.blitSprite(pipeline, sprite, x, y, w, h, colour);
	}

	private static void dungeonkit$fail(Throwable e) {
		var screen = Minecraft.getInstance().gui.screen();
		if (screen != null) ScreenSkin.fail(screen.getClass(), e);
	}
}
