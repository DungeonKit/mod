package dev.dungeonkit.mc.mixin;

import com.mojang.renderpearl.api.pipeline.RenderPipeline;
import dev.dungeonkit.mc.screens.ContainerSkin;
import dev.dungeonkit.mc.screens.ScreenSkin;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.inventory.AbstractRecipeBookScreen;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.client.gui.screens.recipebook.RecipeBookComponent;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.InventoryMenu;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyArg;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * The themed player inventory (docs/DESIGN.md "Themed screens", "Containers"): the game's texture is not blitted; the frame,
 * cells, the player's plate and the crafting arrow are drawn in its place, before the game draws the player on the plate. The
 * recipe book, its button and the effects beside the inventory stay the game's. "Crafting" in the theme where the game passes
 * its grey. Draw-only; anything that throws turns the inventory back to vanilla for the session ({@code ScreenSkin.fail}).
 */
@Mixin(InventoryScreen.class)
public abstract class InventoryScreenMixin extends AbstractRecipeBookScreen<InventoryMenu> {
	protected InventoryScreenMixin(InventoryMenu menu, RecipeBookComponent<?> book, Inventory inventory, Component title) {
		super(menu, book, inventory, title);
	}

	/** The game's texture, only when the inventory isn't themed. */
	@Redirect(method = "extractBackground", at = @At(value = "INVOKE",
			target = "Lnet/minecraft/client/gui/GuiGraphicsExtractor;blit(Lcom/mojang/renderpearl/api/pipeline/RenderPipeline;Lnet/minecraft/resources/Identifier;IIFFIIII)V"))
	private void dungeonkit$texture(GuiGraphicsExtractor g, RenderPipeline pipeline, Identifier texture, int x, int y, float u, float v,
			int w, int h, int texW, int texH) {
		Screen self = this;
		if (!ScreenSkin.container(self)) {
			g.blit(pipeline, texture, x, y, u, v, w, h, texW, texH);
			return;
		}
		try {
			ContainerSkin.inventory(g, leftPos, topPos, imageWidth, imageHeight, menu.slots);
		} catch (Throwable e) {
			ScreenSkin.fail(self.getClass(), e);
			g.blit(pipeline, texture, x, y, u, v, w, h, texW, texH);
		}
	}

	@ModifyArg(method = "extractLabels", at = @At(value = "INVOKE",
			target = "Lnet/minecraft/client/gui/GuiGraphicsExtractor;text(Lnet/minecraft/client/gui/Font;Lnet/minecraft/network/chat/Component;IIIZ)V"),
			index = 4)
	private int dungeonkit$craftingLabel(int colour) {
		return ScreenSkin.container(this) ? ContainerSkin.label(colour, ContainerSkin.labelColour()) : colour;
	}
}
