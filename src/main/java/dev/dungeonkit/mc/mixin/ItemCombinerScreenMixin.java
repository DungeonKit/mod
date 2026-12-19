package dev.dungeonkit.mc.mixin;

import com.mojang.renderpearl.api.pipeline.RenderPipeline;
import dev.dungeonkit.mc.screens.ContainerSkin;
import dev.dungeonkit.mc.screens.ScreenSkin;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.gui.screens.inventory.AnvilScreen;
import net.minecraft.client.gui.screens.inventory.SmithingScreen;
import net.minecraft.client.gui.screens.inventory.ItemCombinerScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.AbstractContainerMenu;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

/**
 * The anvil's and smithing table's frame (docs/DESIGN.md "Themed screens", "Machines"): {@code ItemCombinerScreen} blits the
 * texture for both; on a themed one the frame, cells and its shapes (hammer, plus, arrow) are drawn in its place. The name box
 * and the errors are {@code AnvilScreenMixin}'s and {@code SmithingScreenMixin}'s. Draw-only; anything that
 * throws turns the class back to vanilla for the session ({@code ScreenSkin.fail}).
 */
@Mixin(ItemCombinerScreen.class)
public abstract class ItemCombinerScreenMixin extends AbstractContainerScreen<AbstractContainerMenu> {
	protected ItemCombinerScreenMixin(AbstractContainerMenu menu, Inventory inventory, Component title) {
		super(menu, inventory, title);
	}

	@Redirect(method = "extractBackground", at = @At(value = "INVOKE",
			target = "Lnet/minecraft/client/gui/GuiGraphicsExtractor;blit(Lcom/mojang/renderpearl/api/pipeline/RenderPipeline;Lnet/minecraft/resources/Identifier;IIFFIIII)V"))
	private void dungeonkit$combiner(GuiGraphicsExtractor g, RenderPipeline pipeline, Identifier texture, int x, int y, float u, float v,
			int w, int h, int texW, int texH) {
		Screen self = this;
		if (!(self instanceof AnvilScreen || self instanceof SmithingScreen) || !ScreenSkin.container(self)) {
			g.blit(pipeline, texture, x, y, u, v, w, h, texW, texH);
			return;
		}
		try {
			ContainerSkin.machine(g, leftPos, topPos, imageWidth, imageHeight, menu.slots,
					self instanceof AnvilScreen ? ContainerSkin.Machine.ANVIL : ContainerSkin.Machine.SMITHING);
		} catch (Throwable e) {
			ScreenSkin.fail(self.getClass(), e);
			g.blit(pipeline, texture, x, y, u, v, w, h, texW, texH);
		}
	}
}
