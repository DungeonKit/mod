package dev.dungeonkit.mc.mixin;

import net.minecraft.client.gui.components.AbstractWidget;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

/** A widget's fade-in alpha, which the game keeps protected: the wordmark fades in with the title screen's buttons. */
@Mixin(AbstractWidget.class)
public interface AbstractWidgetAccessor {
	@Accessor("alpha")
	float dungeonkit$alpha();
}
