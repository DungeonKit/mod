package dev.dungeonkit.mc.mixin;

import com.mojang.renderpearl.api.pipeline.RenderPipeline;
import dev.dungeonkit.mc.screens.ContainerSkin;
import dev.dungeonkit.mc.screens.ScreenSkin;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.gui.screens.inventory.MerchantScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.AbstractContainerMenu;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyArg;
import org.spongepowered.asm.mixin.injection.Redirect;

/**
 * The themed villager (docs/DESIGN.md "Themed screens", "Villager"): the texture's blit replaced by the frame, the trade part's
 * cells and arrow, the trade list's well and track; the scroller, the trade buttons' arrows, the out of stock signs and the XP
 * bar drawn in the theme where the game asks for their sprites (they carry the texture's light grey or the game's green). The
 * trade buttons are {@code Button}s and take the themed button face; their items, the discount strikethrough, the tooltips
 * and every click are the game's. Draw-only; anything that throws turns the class back to vanilla ({@code ScreenSkin.fail}).
 */
@Mixin(MerchantScreen.class)
public abstract class MerchantScreenMixin extends AbstractContainerScreen<AbstractContainerMenu> {
	protected MerchantScreenMixin(AbstractContainerMenu menu, Inventory inventory, Component title) {
		super(menu, inventory, title);
	}

	@Redirect(method = "extractBackground", at = @At(value = "INVOKE",
			target = "Lnet/minecraft/client/gui/GuiGraphicsExtractor;blit(Lcom/mojang/renderpearl/api/pipeline/RenderPipeline;Lnet/minecraft/resources/Identifier;IIFFIIII)V"))
	private void dungeonkit$merchant(GuiGraphicsExtractor g, RenderPipeline pipeline, Identifier texture, int x, int y, float u, float v,
			int w, int h, int texW, int texH) {
		Screen self = this;
		if (!ScreenSkin.container(self)) {
			g.blit(pipeline, texture, x, y, u, v, w, h, texW, texH);
			return;
		}
		try {
			ContainerSkin.merchant(g, leftPos, topPos, imageWidth, imageHeight, menu.slots);
		} catch (Throwable e) {
			ScreenSkin.fail(self.getClass(), e);
			g.blit(pipeline, texture, x, y, u, v, w, h, texW, texH);
		}
	}

	/** Out of stock, the scroller, the trade arrows and the XP bar's track; the game's for anything else. */
	@Redirect(method = {"extractBackground", "extractScroller", "extractButtonArrows", "extractAndDecorateCostA", "extractProgressBar"},
			at = @At(value = "INVOKE",
					target = "Lnet/minecraft/client/gui/GuiGraphicsExtractor;blitSprite(Lcom/mojang/renderpearl/api/pipeline/RenderPipeline;Lnet/minecraft/resources/Identifier;IIII)V"))
	private void dungeonkit$sprite(GuiGraphicsExtractor g, RenderPipeline pipeline, Identifier sprite, int x, int y, int w, int h) {
		Screen self = this;
		if (ScreenSkin.container(self)) {
			try {
				if (ContainerSkin.merchantSprite(g, leftPos, topPos, sprite.getPath(), x, y, w, h)) return;
			} catch (Throwable e) {
				ScreenSkin.fail(self.getClass(), e);
			}
		}
		g.blitSprite(pipeline, sprite, x, y, w, h);
	}

	/** The XP bar's fills: the villager's XP and what the selected trade adds. */
	@Redirect(method = "extractProgressBar", at = @At(value = "INVOKE",
			target = "Lnet/minecraft/client/gui/GuiGraphicsExtractor;blitSprite(Lcom/mojang/renderpearl/api/pipeline/RenderPipeline;Lnet/minecraft/resources/Identifier;IIIIIIII)V"))
	private void dungeonkit$xp(GuiGraphicsExtractor g, RenderPipeline pipeline, Identifier sprite, int spriteW, int spriteH, int u, int v,
			int x, int y, int w, int h) {
		Screen self = this;
		if (ScreenSkin.container(self)) {
			try {
				if (ContainerSkin.merchantXp(g, leftPos, topPos, sprite.getPath(), x, y, w, h)) return;
			} catch (Throwable e) {
				ScreenSkin.fail(self.getClass(), e);
			}
		}
		g.blitSprite(pipeline, sprite, spriteW, spriteH, u, v, x, y, w, h);
	}

	/** The title (with the villager's level, or without): the theme's title colour in place of the game's grey. */
	@ModifyArg(method = "extractLabels", at = @At(value = "INVOKE", ordinal = 0,
			target = "Lnet/minecraft/client/gui/GuiGraphicsExtractor;text(Lnet/minecraft/client/gui/Font;Lnet/minecraft/network/chat/Component;IIIZ)V"),
			index = 4)
	private int dungeonkit$levelTitle(int colour) {
		return ScreenSkin.container(this) ? ContainerSkin.label(colour, ContainerSkin.titleColour()) : colour;
	}

	@ModifyArg(method = "extractLabels", at = @At(value = "INVOKE", ordinal = 1,
			target = "Lnet/minecraft/client/gui/GuiGraphicsExtractor;text(Lnet/minecraft/client/gui/Font;Lnet/minecraft/network/chat/Component;IIIZ)V"),
			index = 4)
	private int dungeonkit$title(int colour) {
		return ScreenSkin.container(this) ? ContainerSkin.label(colour, ContainerSkin.titleColour()) : colour;
	}

	/** "Inventory". */
	@ModifyArg(method = "extractLabels", at = @At(value = "INVOKE", ordinal = 2,
			target = "Lnet/minecraft/client/gui/GuiGraphicsExtractor;text(Lnet/minecraft/client/gui/Font;Lnet/minecraft/network/chat/Component;IIIZ)V"),
			index = 4)
	private int dungeonkit$inventoryLabel(int colour) {
		return ScreenSkin.container(this) ? ContainerSkin.label(colour, ContainerSkin.labelColour()) : colour;
	}

	/** "Trades", over the list. */
	@ModifyArg(method = "extractLabels", at = @At(value = "INVOKE", ordinal = 3,
			target = "Lnet/minecraft/client/gui/GuiGraphicsExtractor;text(Lnet/minecraft/client/gui/Font;Lnet/minecraft/network/chat/Component;IIIZ)V"),
			index = 4)
	private int dungeonkit$tradesLabel(int colour) {
		return ScreenSkin.container(this) ? ContainerSkin.label(colour, ContainerSkin.labelColour()) : colour;
	}
}
