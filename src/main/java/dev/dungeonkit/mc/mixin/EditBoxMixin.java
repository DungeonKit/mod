package dev.dungeonkit.mc.mixin;

import com.mojang.renderpearl.api.pipeline.RenderPipeline;
import dev.dungeonkit.mc.screens.MenuSkin;
import dev.dungeonkit.mc.screens.ScreenSkin;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

/**
 * Text fields on the screens the title leads to (world name, seed, server name and address, search boxes): the
 * anvil's name box in place of the game's bordered sprite. Only while {@code ScreenSkin.menuWidgetsNow()}; text, cursor,
 * selection and hint are the game's. Draw-only.
 */
@Mixin(EditBox.class)
public abstract class EditBoxMixin extends AbstractWidget {
	protected EditBoxMixin(int x, int y, int w, int h, Component message) {
		super(x, y, w, h, message);
	}

	@Redirect(method = "extractWidgetRenderState", at = @At(value = "INVOKE",
			target = "Lnet/minecraft/client/gui/GuiGraphicsExtractor;blitSprite(Lcom/mojang/renderpearl/api/pipeline/RenderPipeline;Lnet/minecraft/resources/Identifier;IIII)V"))
	private void dungeonkit$field(GuiGraphicsExtractor g, RenderPipeline pipeline, Identifier sprite, int x, int y, int w, int h) {
		if (ScreenSkin.menuWidgetsNow()) {
			try {
				MenuSkin.textField(g, x, y, w, h, isActive(), isFocused());
				return;
			} catch (Throwable e) {
				var screen = Minecraft.getInstance().gui.screen();
				if (screen != null) ScreenSkin.fail(screen.getClass(), e);
			}
		}
		g.blitSprite(pipeline, sprite, x, y, w, h);
	}
}
