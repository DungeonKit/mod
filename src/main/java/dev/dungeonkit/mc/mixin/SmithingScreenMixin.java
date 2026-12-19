package dev.dungeonkit.mc.mixin;

import com.mojang.renderpearl.api.pipeline.RenderPipeline;
import dev.dungeonkit.mc.screens.ContainerSkin;
import dev.dungeonkit.mc.screens.ScreenSkin;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.gui.screens.inventory.SmithingScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.AbstractContainerMenu;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

/**
 * The themed smithing table's error (docs/DESIGN.md "Themed screens", "Smithing table"): the game's sprite carries the texture's
 * grey, so on a themed table its cross is drawn in the danger colour over what it leaves of our arrow, as the anvil's. The frame
 * is {@code ItemCombinerScreenMixin}'s; the empty-slot icons, the armour stand and the onboarding tooltips are the game's.
 */
@Mixin(SmithingScreen.class)
public abstract class SmithingScreenMixin extends AbstractContainerScreen<AbstractContainerMenu> {
	protected SmithingScreenMixin(AbstractContainerMenu menu, Inventory inventory, Component title) {
		super(menu, inventory, title);
	}

	@Redirect(method = "extractErrorIcon", at = @At(value = "INVOKE",
			target = "Lnet/minecraft/client/gui/GuiGraphicsExtractor;blitSprite(Lcom/mojang/renderpearl/api/pipeline/RenderPipeline;Lnet/minecraft/resources/Identifier;IIII)V"))
	private void dungeonkit$smithingError(GuiGraphicsExtractor g, RenderPipeline pipeline, Identifier sprite, int x, int y, int w, int h) {
		Screen self = this;
		if (ScreenSkin.container(self)) {
			try {
				ContainerSkin.smithingError(g, leftPos, topPos);
				return;
			} catch (Throwable e) {
				ScreenSkin.fail(self.getClass(), e);
			}
		}
		g.blitSprite(pipeline, sprite, x, y, w, h);
	}
}
