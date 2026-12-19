package dev.dungeonkit.mc.mixin;

import dev.dungeonkit.mc.MinecraftBridge;
import net.minecraft.client.multiplayer.ClientPacketListener;
import net.minecraft.network.protocol.game.ClientboundSetActionBarTextPacket;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * The action bar can also come in a packet of its own, which Fabric's message events don't cover. At the tail, because
 * the method starts over on the client thread. Changes nothing.
 */
@Mixin(ClientPacketListener.class)
public abstract class ClientPacketListenerMixin {
	@Inject(method = "setActionBarText", at = @At("TAIL"))
	private void dungeonkit$onActionBar(ClientboundSetActionBarTextPacket packet, CallbackInfo ci) {
		MinecraftBridge.onActionBar(packet.text());
	}
}
