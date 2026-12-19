package dev.dungeonkit.mc.mixin;

import dev.dungeonkit.ui.FontVersion;
import net.minecraft.client.gui.font.FontManager;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * The two places where the game swaps its glyphs: a resource reload, and the font options. Nothing else tells that texts
 * have other widths now. Changes nothing.
 */
@Mixin(FontManager.class)
public abstract class FontManagerMixin {
	@Inject(method = {"apply", "updateOptions"}, at = @At("RETURN"))
	private void dungeonkit$onFontChange(CallbackInfo ci) {
		FontVersion.changed();
	}
}
