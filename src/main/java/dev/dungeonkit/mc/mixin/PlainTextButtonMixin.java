package dev.dungeonkit.mc.mixin;

import dev.dungeonkit.mc.screens.ScreenSkin;
import dev.dungeonkit.mc.screens.TitleSkin;
import net.minecraft.client.gui.components.PlainTextButton;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyArg;

/** The title screen's copyright line (a text button) in the theme's muted text on a themed screen, as the version line. */
@Mixin(PlainTextButton.class)
public abstract class PlainTextButtonMixin {
	@ModifyArg(method = "extractContents", index = 4, at = @At(value = "INVOKE",
			target = "Lnet/minecraft/client/gui/GuiGraphicsExtractor;text(Lnet/minecraft/client/gui/Font;Lnet/minecraft/network/chat/Component;III)V"))
	private int dungeonkit$footer(int colour) {
		return ScreenSkin.themesNow() ? TitleSkin.footer(colour) : colour;
	}
}
