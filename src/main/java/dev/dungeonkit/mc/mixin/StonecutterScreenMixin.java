package dev.dungeonkit.mc.mixin;

import com.mojang.renderpearl.api.pipeline.RenderPipeline;
import dev.dungeonkit.mc.screens.ContainerSkin;
import dev.dungeonkit.mc.screens.ScreenSkin;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.gui.screens.inventory.StonecutterScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.AbstractContainerMenu;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

/**
 * The themed stonecutter (docs/DESIGN.md "Themed screens", "Stonecutter"): the texture's blit replaced by the frame, the input
 * and result cells, the recipe list's well and its scroll track; the recipe buttons' sprites (tan, dark brown when chosen, pink
 * under the mouse) by plates, the scroller by a thumb. The recipes' items, their tooltips and every click are the game's.
 * Draw-only; anything that throws turns the class back to vanilla ({@code ScreenSkin.fail}).
 */
@Mixin(StonecutterScreen.class)
public abstract class StonecutterScreenMixin extends AbstractContainerScreen<AbstractContainerMenu> {
	protected StonecutterScreenMixin(AbstractContainerMenu menu, Inventory inventory, Component title) {
		super(menu, inventory, title);
	}

	@Redirect(method = "extractBackground", at = @At(value = "INVOKE",
			target = "Lnet/minecraft/client/gui/GuiGraphicsExtractor;blit(Lcom/mojang/renderpearl/api/pipeline/RenderPipeline;Lnet/minecraft/resources/Identifier;IIFFIIII)V"))
	private void dungeonkit$stonecutter(GuiGraphicsExtractor g, RenderPipeline pipeline, Identifier texture, int x, int y, float u, float v,
			int w, int h, int texW, int texH) {
		Screen self = this;
		if (!ScreenSkin.container(self)) {
			g.blit(pipeline, texture, x, y, u, v, w, h, texW, texH);
			return;
		}
		try {
			ContainerSkin.machine(g, leftPos, topPos, imageWidth, imageHeight, menu.slots, ContainerSkin.Machine.STONECUTTER);
		} catch (Throwable e) {
			ScreenSkin.fail(self.getClass(), e);
			g.blit(pipeline, texture, x, y, u, v, w, h, texW, texH);
		}
	}

	/** The scroller and the recipe buttons; the game's for anything else. */
	@Redirect(method = {"extractBackground", "extractButtons"}, at = @At(value = "INVOKE",
			target = "Lnet/minecraft/client/gui/GuiGraphicsExtractor;blitSprite(Lcom/mojang/renderpearl/api/pipeline/RenderPipeline;Lnet/minecraft/resources/Identifier;IIII)V"))
	private void dungeonkit$recipe(GuiGraphicsExtractor g, RenderPipeline pipeline, Identifier sprite, int x, int y, int w, int h) {
		Screen self = this;
		if (ScreenSkin.container(self)) {
			try {
				String path = sprite.getPath();
				if (ContainerSkin.scroller(g, path, x, y, w, h) || ContainerSkin.recipe(g, path, x, y, w, h)) return;
			} catch (Throwable e) {
				ScreenSkin.fail(self.getClass(), e);
			}
		}
		g.blitSprite(pipeline, sprite, x, y, w, h);
	}
}
