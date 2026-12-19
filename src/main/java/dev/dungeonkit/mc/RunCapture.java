package dev.dungeonkit.mc;

import dev.dungeonkit.DungeonKit;
import dev.dungeonkit.core.capture.CaptureFolder;
import dev.dungeonkit.core.capture.CaptureRecorder;
import dev.dungeonkit.core.dungeon.DungeonState;
import dev.dungeonkit.ui.Toasts;
import dev.dungeonkit.ui.command.CaptureNotice;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Supplier;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientPacketListener;
import net.minecraft.client.multiplayer.PlayerInfo;
import net.minecraft.util.Util;

/** Gives {@link CaptureRecorder} the player names, the folder {@code config/dungeonkit/captures}, the toasts and the chat. */
public final class RunCapture {
	private RunCapture() {}

	public static CaptureRecorder create(Supplier<DungeonState> state, Toasts toasts) {
		return new CaptureRecorder(state, RunCapture::players, CaptureMenuReader::onScreen, Util::getMillis, LocalDateTime::now, folder()::write,
				saved -> CaptureNotice.show(saved, toasts, ChatOut::show, Util.getMillis()));
	}

	static CaptureFolder folder() {
		return new CaptureFolder(FabricLoader.getInstance().getConfigDir().resolve("dungeonkit").resolve("captures"),
				(message, cause) -> DungeonKit.LOG.warn(message, cause));
	}

	/** You first, then everyone else in this world, whether or not the tab list shows them. */
	static List<String> players() {
		Minecraft client = Minecraft.getInstance();
		List<String> names = new ArrayList<>();
		names.add(client.getUser().getName());
		ClientPacketListener connection = client.getConnection();
		if (connection == null) return names;
		for (PlayerInfo info : connection.getOnlinePlayers()) {
			var profile = info.getProfile();
			if (CaptureRecorder.isPlayer(profile.name(), profile.id().version())) names.add(profile.name());
		}
		return names;
	}
}
