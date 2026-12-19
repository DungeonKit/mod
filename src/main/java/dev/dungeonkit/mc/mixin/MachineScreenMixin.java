package dev.dungeonkit.mc.mixin;

import com.mojang.renderpearl.api.pipeline.RenderPipeline;
import dev.dungeonkit.mc.screens.ContainerSkin;
import dev.dungeonkit.mc.screens.ScreenSkin;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.gui.screens.inventory.AbstractFurnaceScreen;
import net.minecraft.client.gui.screens.inventory.BrewingStandScreen;
import net.minecraft.client.gui.screens.inventory.CraftingScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.AbstractContainerMenu;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

/**
 * The themed machines (docs/DESIGN.md "Themed screens", "Machines"): crafting table, furnace, smoker, blast furnace and brewing
 * stand. The game's texture is not blitted; the frame, cells and the machine's shapes are drawn in its place. The lit flame, the
 * progress arrows and the bubbles are our shapes in the accent over the part the game would have drawn of its sprite (the
 * sprites carry the texture's light grey); the brewing stand's fuel bar stays the game's. Draw-only; anything that throws turns
 * that screen class back to vanilla for the session ({@code ScreenSkin.fail}).
 */
@Mixin({CraftingScreen.class, AbstractFurnaceScreen.class, BrewingStandScreen.class})
public abstract class MachineScreenMixin extends AbstractContainerScreen<AbstractContainerMenu> {
	protected MachineScreenMixin(AbstractContainerMenu menu, Inventory inventory, Component title) {
		super(menu, inventory, title);
	}

	/** The game's texture, only when the screen isn't themed. */
	@Redirect(method = "extractBackground", at = @At(value = "INVOKE",
			target = "Lnet/minecraft/client/gui/GuiGraphicsExtractor;blit(Lcom/mojang/renderpearl/api/pipeline/RenderPipeline;Lnet/minecraft/resources/Identifier;IIFFIIII)V"))
	private void dungeonkit$machine(GuiGraphicsExtractor g, RenderPipeline pipeline, Identifier texture, int x, int y, float u, float v,
			int w, int h, int texW, int texH) {
		Screen self = this;
		if (!ScreenSkin.container(self)) {
			g.blit(pipeline, texture, x, y, u, v, w, h, texW, texH);
			return;
		}
		try {
			ContainerSkin.Machine kind = self instanceof CraftingScreen ? ContainerSkin.Machine.CRAFTING
					: self instanceof BrewingStandScreen ? ContainerSkin.Machine.BREWING : ContainerSkin.Machine.FURNACE;
			ContainerSkin.machine(g, leftPos, topPos, imageWidth, imageHeight, menu.slots, kind);
		} catch (Throwable e) {
			ScreenSkin.fail(self.getClass(), e);
			g.blit(pipeline, texture, x, y, u, v, w, h, texW, texH);
		}
	}

	/** The progress sprites, only when the screen isn't themed or the sprite isn't one we draw. Crafting has none. */
	@Redirect(method = "extractBackground", require = 0, at = @At(value = "INVOKE",
			target = "Lnet/minecraft/client/gui/GuiGraphicsExtractor;blitSprite(Lcom/mojang/renderpearl/api/pipeline/RenderPipeline;Lnet/minecraft/resources/Identifier;IIIIIIII)V"))
	private void dungeonkit$progress(GuiGraphicsExtractor g, RenderPipeline pipeline, Identifier sprite, int spriteW, int spriteH, int u, int v,
			int x, int y, int w, int h) {
		Screen self = this;
		if (ScreenSkin.container(self)) {
			try {
				if (ContainerSkin.progress(g, leftPos, topPos, sprite.getPath(), x, y, w, h)) return;
			} catch (Throwable e) {
				ScreenSkin.fail(self.getClass(), e);
			}
		}
		g.blitSprite(pipeline, sprite, spriteW, spriteH, u, v, x, y, w, h);
	}
}
