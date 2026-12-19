package dev.dungeonkit.mc.mixin;

import com.mojang.renderpearl.api.pipeline.RenderPipeline;
import dev.dungeonkit.mc.screens.ContainerSkin;
import dev.dungeonkit.mc.screens.ScreenSkin;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.gui.screens.inventory.ContainerScreen;
import net.minecraft.client.gui.screens.inventory.DispenserScreen;
import net.minecraft.client.gui.screens.inventory.HopperScreen;
import net.minecraft.client.gui.screens.inventory.ShulkerBoxScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.AbstractContainerMenu;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * The themed chest-like containers (docs/DESIGN.md "Themed screens", "Containers"): the game's texture is not blitted, and the
 * frame with a cell under every slot is drawn in its place. Draw-only: slots, clicks and labels stay the game's. Anything that
 * throws turns that screen class back to vanilla for the session ({@code ScreenSkin.fail}).
 */
@Mixin({ContainerScreen.class, ShulkerBoxScreen.class, HopperScreen.class, DispenserScreen.class})
public abstract class ContainerBackgroundMixin extends AbstractContainerScreen<AbstractContainerMenu> {
	protected ContainerBackgroundMixin(AbstractContainerMenu menu, Inventory inventory, Component title) {
		super(menu, inventory, title);
	}

	/** The game's texture, only when the screen isn't themed. */
	@Redirect(method = "extractBackground", at = @At(value = "INVOKE",
			target = "Lnet/minecraft/client/gui/GuiGraphicsExtractor;blit(Lcom/mojang/renderpearl/api/pipeline/RenderPipeline;Lnet/minecraft/resources/Identifier;IIFFIIII)V"))
	private void dungeonkit$texture(GuiGraphicsExtractor g, RenderPipeline pipeline, Identifier texture, int x, int y, float u, float v,
			int w, int h, int texW, int texH) {
		Screen self = this;
		if (!ScreenSkin.container(self)) g.blit(pipeline, texture, x, y, u, v, w, h, texW, texH);
	}

	@Inject(method = "extractBackground", at = @At("TAIL"))
	private void dungeonkit$frame(GuiGraphicsExtractor g, int mouseX, int mouseY, float partial, CallbackInfo ci) {
		Screen self = this;
		if (!ScreenSkin.container(self)) return;
		try {
			ContainerSkin.frame(g, leftPos, topPos, imageWidth, imageHeight, menu.slots, ScreenSkin.hidesFiller(self));
		} catch (Throwable e) {
			ScreenSkin.fail(self.getClass(), e);
		}
	}
}
