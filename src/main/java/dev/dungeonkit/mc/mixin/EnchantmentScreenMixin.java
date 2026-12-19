package dev.dungeonkit.mc.mixin;

import com.mojang.renderpearl.api.pipeline.RenderPipeline;
import dev.dungeonkit.mc.screens.ContainerSkin;
import dev.dungeonkit.mc.screens.ScreenSkin;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.gui.screens.inventory.EnchantmentScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.AbstractContainerMenu;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyArg;
import org.spongepowered.asm.mixin.injection.Redirect;

/**
 * The themed enchanting table (docs/DESIGN.md "Themed screens", "Machines"): the texture's blit replaced by the frame and the
 * two cells; the three rows' sprites (tan, dark brown, pink under the mouse) replaced by plates in the theme; the runes and a
 * cost that would sink into a dark plate recoloured. The book, the level numbers, the hovered row's pale yellow, an affordable
 * cost's green, the tooltip and every click are the game's. Draw-only.
 */
@Mixin(EnchantmentScreen.class)
public abstract class EnchantmentScreenMixin extends AbstractContainerScreen<AbstractContainerMenu> {
	protected EnchantmentScreenMixin(AbstractContainerMenu menu, Inventory inventory, Component title) {
		super(menu, inventory, title);
	}

	@Redirect(method = "extractBackground", at = @At(value = "INVOKE",
			target = "Lnet/minecraft/client/gui/GuiGraphicsExtractor;blit(Lcom/mojang/renderpearl/api/pipeline/RenderPipeline;Lnet/minecraft/resources/Identifier;IIFFIIII)V"))
	private void dungeonkit$enchanting(GuiGraphicsExtractor g, RenderPipeline pipeline, Identifier texture, int x, int y, float u, float v,
			int w, int h, int texW, int texH) {
		Screen self = this;
		if (!ScreenSkin.container(self)) {
			g.blit(pipeline, texture, x, y, u, v, w, h, texW, texH);
			return;
		}
		try {
			ContainerSkin.machine(g, leftPos, topPos, imageWidth, imageHeight, menu.slots, ContainerSkin.Machine.ENCHANTING);
		} catch (Throwable e) {
			ScreenSkin.fail(self.getClass(), e);
			g.blit(pipeline, texture, x, y, u, v, w, h, texW, texH);
		}
	}

	/** The rows; the level numbers pass through to the game. */
	@Redirect(method = "extractBackground", at = @At(value = "INVOKE",
			target = "Lnet/minecraft/client/gui/GuiGraphicsExtractor;blitSprite(Lcom/mojang/renderpearl/api/pipeline/RenderPipeline;Lnet/minecraft/resources/Identifier;IIII)V"))
	private void dungeonkit$row(GuiGraphicsExtractor g, RenderPipeline pipeline, Identifier sprite, int x, int y, int w, int h) {
		Screen self = this;
		if (ScreenSkin.container(self)) {
			try {
				if (ContainerSkin.enchantRow(g, sprite.getPath(), x, y, w, h)) return;
			} catch (Throwable e) {
				ScreenSkin.fail(self.getClass(), e);
			}
		}
		g.blitSprite(pipeline, sprite, x, y, w, h);
	}

	@ModifyArg(method = "extractBackground", at = @At(value = "INVOKE",
			target = "Lnet/minecraft/client/gui/GuiGraphicsExtractor;textWithWordWrap(Lnet/minecraft/client/gui/Font;Lnet/minecraft/network/chat/FormattedText;IIIIZ)I"),
			index = 5)
	private int dungeonkit$runes(int colour) {
		return ScreenSkin.container(this) ? ContainerSkin.enchantText(colour) : colour;
	}

	@ModifyArg(method = "extractBackground", at = @At(value = "INVOKE",
			target = "Lnet/minecraft/client/gui/GuiGraphicsExtractor;text(Lnet/minecraft/client/gui/Font;Ljava/lang/String;III)V"),
			index = 4)
	private int dungeonkit$cost(int colour) {
		return ScreenSkin.container(this) ? ContainerSkin.enchantText(colour) : colour;
	}
}
