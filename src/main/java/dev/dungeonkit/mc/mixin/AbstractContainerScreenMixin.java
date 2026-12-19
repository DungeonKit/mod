package dev.dungeonkit.mc.mixin;

import dev.dungeonkit.mc.screens.ContainerSkin;
import dev.dungeonkit.mc.screens.ScreenSkin;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.world.inventory.Slot;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyArg;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * What every themed container shares (docs/DESIGN.md "Themed screens", "Containers"): the title and "Inventory" in the theme's
 * text where the game draws its default grey, and Hypixel's filler panes left out: no item, no hover wash, no tooltip. Draw-only:
 * a filler slot still clicks as before. Only screens {@code ScreenSkin} themes (exact classes) are touched.
 */
@Mixin(AbstractContainerScreen.class)
public abstract class AbstractContainerScreenMixin extends Screen {
	@Shadow
	protected Slot hoveredSlot;

	protected AbstractContainerScreenMixin(Component title) {
		super(title);
	}

	@ModifyArg(method = "extractLabels", at = @At(value = "INVOKE", ordinal = 0,
			target = "Lnet/minecraft/client/gui/GuiGraphicsExtractor;text(Lnet/minecraft/client/gui/Font;Lnet/minecraft/network/chat/Component;IIIZ)V"),
			index = 4)
	private int dungeonkit$title(int colour) {
		return ScreenSkin.container(this) ? ContainerSkin.label(colour, ContainerSkin.titleColour()) : colour;
	}

	@ModifyArg(method = "extractLabels", at = @At(value = "INVOKE", ordinal = 1,
			target = "Lnet/minecraft/client/gui/GuiGraphicsExtractor;text(Lnet/minecraft/client/gui/Font;Lnet/minecraft/network/chat/Component;IIIZ)V"),
			index = 4)
	private int dungeonkit$inventoryLabel(int colour) {
		return ScreenSkin.container(this) ? ContainerSkin.label(colour, ContainerSkin.labelColour()) : colour;
	}

	@Inject(method = "extractSlot", at = @At("HEAD"), cancellable = true)
	private void dungeonkit$filler(GuiGraphicsExtractor g, Slot slot, int mouseX, int mouseY, CallbackInfo ci) {
		if (ScreenSkin.hidesFiller(this) && ContainerSkin.isFiller(slot)) ci.cancel();
	}

	@Inject(method = {"extractSlotHighlightBack", "extractSlotHighlightFront"}, at = @At("HEAD"), cancellable = true)
	private void dungeonkit$fillerHover(GuiGraphicsExtractor g, CallbackInfo ci) {
		if (dungeonkit$onFiller()) ci.cancel();
	}

	@Inject(method = "extractTooltip", at = @At("HEAD"), cancellable = true)
	private void dungeonkit$fillerTooltip(GuiGraphicsExtractor g, int mouseX, int mouseY, CallbackInfo ci) {
		if (dungeonkit$onFiller()) ci.cancel();
	}

	/** The mouse is on a filler pane that isn't drawn: nothing of the game's hover either. */
	private boolean dungeonkit$onFiller() {
		return hoveredSlot != null && ScreenSkin.hidesFiller(this) && ContainerSkin.isFiller(hoveredSlot);
	}
}
