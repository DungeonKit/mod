package dev.dungeonkit.mc.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import dev.dungeonkit.mc.screens.ScreenSkin;
import dev.dungeonkit.mc.screens.TitleSkin;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.LogoRenderer;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.network.chat.Component;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyArg;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * The themed title screen (docs/DESIGN.md "Themed screens"): our backdrop in place of the panorama, the wordmark under the
 * logo, the version line in muted text. Draw-only: widgets, clicks and the logo are the game's. Anything that throws turns the
 * title screen back to vanilla for the session ({@code ScreenSkin.fail}).
 */
@Mixin(TitleScreen.class)
public abstract class TitleScreenMixin extends Screen {
	protected TitleScreenMixin(Component title) {
		super(title);
	}

	@WrapOperation(method = "extractRenderState", at = @At(value = "INVOKE",
			target = "Lnet/minecraft/client/gui/screens/TitleScreen;extractPanorama(Lnet/minecraft/client/gui/GuiGraphicsExtractor;F)V"))
	private void dungeonkit$backdrop(TitleScreen screen, GuiGraphicsExtractor g, float partial, Operation<Void> original) {
		if (ScreenSkin.backdrop(screen)) {
			try {
				TitleSkin.backdrop(g, width, height);
				return;
			} catch (Throwable e) {
				ScreenSkin.fail(screen.getClass(), e);
			}
		}
		original.call(screen, g, partial);
	}

	@Inject(method = "extractRenderState", at = @At(value = "INVOKE", shift = At.Shift.AFTER,
			target = "Lnet/minecraft/client/gui/components/LogoRenderer;extractRenderState(Lnet/minecraft/client/gui/GuiGraphicsExtractor;IF)V"))
	private void dungeonkit$wordmark(GuiGraphicsExtractor g, int mouseX, int mouseY, float partial, CallbackInfo ci) {
		Screen self = this;
		if (!ScreenSkin.wordmark(self)) return;
		try {
			TitleSkin.wordmark(g, font, width, height, dungeonkit$alpha());
		} catch (Throwable e) {
			ScreenSkin.fail(self.getClass(), e);
		}
	}

	@ModifyArg(method = "extractRenderState", index = 4, at = @At(value = "INVOKE",
			target = "Lnet/minecraft/client/gui/GuiGraphicsExtractor;text(Lnet/minecraft/client/gui/Font;Ljava/lang/String;III)V"))
	private int dungeonkit$version(int colour) {
		return ScreenSkin.themes(this) ? TitleSkin.footer(colour) : colour;
	}

	/** The widgets' fade-in, read from the first one (the title screen fades them together); 1 when there are none. */
	private float dungeonkit$alpha() {
		for (var child : children()) {
			if (child instanceof net.minecraft.client.gui.components.AbstractWidget w) return ((AbstractWidgetAccessor) w).dungeonkit$alpha();
		}
		return 1f;
	}
}
