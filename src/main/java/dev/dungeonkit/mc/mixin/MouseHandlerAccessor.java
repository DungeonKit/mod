package dev.dungeonkit.mc.mixin;

import net.minecraft.client.MouseHandler;
import net.minecraft.client.input.MouseButtonInfo;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

/**
 * The mouse button held down right now, kept by the game whether a screen is open or not (its {@code isLeftPressed} is only
 * kept with no screen open): Orbit's press inset on a held button.
 */
@Mixin(MouseHandler.class)
public interface MouseHandlerAccessor {
	/** Null when no button is held. */
	@Accessor("activeButton")
	MouseButtonInfo dungeonkit$activeButton();
}
