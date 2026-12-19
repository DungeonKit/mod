package dev.dungeonkit.mc.mixin;

import com.mojang.renderpearl.api.pipeline.RenderPipeline;
import dev.dungeonkit.mc.screens.MenuSkin;
import dev.dungeonkit.mc.screens.ScreenSkin;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.AbstractScrollArea;
import net.minecraft.resources.Identifier;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

/**
 * Lists' scrollbars on the screens the title leads to: a track in the cell colour and a thumb in muted text in
 * place of the game's sprites, as the villager's. Only while {@code ScreenSkin.menuWidgetsNow()}; scrolling is the game's.
 */
@Mixin(AbstractScrollArea.class)
public abstract class ScrollbarMixin {
	@Redirect(method = "extractScrollbar", at = @At(value = "INVOKE",
			target = "Lnet/minecraft/client/gui/GuiGraphicsExtractor;blitSprite(Lcom/mojang/renderpearl/api/pipeline/RenderPipeline;Lnet/minecraft/resources/Identifier;IIII)V"))
	private void dungeonkit$scrollbar(GuiGraphicsExtractor g, RenderPipeline pipeline, Identifier sprite, int x, int y, int w, int h) {
		if (ScreenSkin.menuWidgetsNow()) {
			try {
				MenuSkin.scrollbar(g, sprite.getPath(), x, y, w, h);
				return;
			} catch (Throwable e) {
				var screen = Minecraft.getInstance().gui.screen();
				if (screen != null) ScreenSkin.fail(screen.getClass(), e);
			}
		}
		g.blitSprite(pipeline, sprite, x, y, w, h);
	}
}
