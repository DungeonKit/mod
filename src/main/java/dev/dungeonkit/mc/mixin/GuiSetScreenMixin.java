package dev.dungeonkit.mc.mixin;

import dev.dungeonkit.mc.TerminalBoardScreen;
import net.minecraft.client.gui.Gui;
import net.minecraft.client.gui.screens.Screen;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

/**
 * Shows our terminal board in place of the chest screen of a recognised terminal (docs/DESIGN.md "Terminal board"). The
 * game has already made the chest's menu the player's open container; only the screen drawn for it changes.
 */
@Mixin(Gui.class)
public abstract class GuiSetScreenMixin {
	@ModifyVariable(method = "setScreen", at = @At("HEAD"), argsOnly = true)
	private Screen dungeonkit$board(Screen screen) {
		return TerminalBoardScreen.replace(screen);
	}
}
