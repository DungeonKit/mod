package dev.dungeonkit.mc;

import dev.dungeonkit.DungeonKit;
import dev.dungeonkit.core.capture.CaptureRecorder;
import dev.dungeonkit.core.capture.RoomScene;
import dev.dungeonkit.core.capture.RoomScene.Being;
import dev.dungeonkit.core.capture.RoomScene.Frame;
import dev.dungeonkit.core.capture.RoomScene.Held;
import dev.dungeonkit.core.capture.RoomScene.Marker;
import dev.dungeonkit.core.capture.RoomScene.Sheet;
import dev.dungeonkit.core.capture.RoomSnapshot;
import dev.dungeonkit.core.dungeon.DungeonState;
import dev.dungeonkit.core.model.Floor;
import dev.dungeonkit.core.model.PartyMember;
import java.nio.file.Path;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.entity.decoration.ItemFrame;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.MapItem;
import net.minecraft.world.level.saveddata.maps.MapDecoration;
import net.minecraft.world.level.saveddata.maps.MapId;
import net.minecraft.world.level.saveddata.maps.MapItemSavedData;

/** {@code /dk capture here}: reads what the client has loaded around the player, once, and has it written. Reads only. */
public final class RoomCapture {
	private RoomCapture() {}

	/** The file written, or empty when something failed; the log says what. */
	public static Optional<Path> here(DungeonState state) {
		Minecraft client = Minecraft.getInstance();
		if (client.player == null || client.level == null) return Optional.empty();
		try {
			LocalDate today = LocalDate.now();
			List<String> file = RoomSnapshot.write(scene(client.player, client.level), people(client.level, state),
					state.floor().map(Floor::code).orElse("no floor"), today);
			return RunCapture.folder().add(RoomSnapshot.folder(today), "room", file);
		} catch (RuntimeException ex) {
			DungeonKit.LOG.error("Could not read the room for a capture", ex);
			return Optional.empty();
		}
	}

	/** Also the people standing here whom the player list doesn't have, and party members who are elsewhere. */
	private static List<String> people(ClientLevel level, DungeonState state) {
		List<String> names = new ArrayList<>(RunCapture.players());
		for (Player p : level.players()) {
			var profile = p.getGameProfile();
			if (CaptureRecorder.isPlayer(profile.name(), p.getUUID().version())) names.add(profile.name());
		}
		for (PartyMember m : state.party()) names.add(m.name());
		return names;
	}

	private static RoomScene scene(LocalPlayer player, ClientLevel level) {
		List<Held> held = new ArrayList<>();
		List<Sheet> maps = new ArrayList<>();
		for (int slot = 0; slot < Inventory.getSelectionSize(); slot++) {
			MapId id = player.getInventory().getItem(slot).get(DataComponents.MAP_ID);
			if (id == null) continue;
			held.add(new Held(slot, id.id()));
			maps.add(sheet(id, level));
		}
		List<Being> beings = new ArrayList<>();
		List<Frame> frames = new ArrayList<>();
		for (Entity e : level.getEntities(player, player.getBoundingBox().inflate(RoomScene.RADIUS))) {
			if (e instanceof ItemFrame frame) {
				ItemStack stack = frame.getItem();
				MapId id = stack.get(DataComponents.MAP_ID);
				if (id != null) maps.add(sheet(id, level));
				BlockPos at = frame.getPos();
				frames.add(new Frame(BuiltInRegistries.ITEM.getKey(stack.getItem()).toString(), at.getX(), at.getY(), at.getZ(),
						frame.getDirection().getName(), frame.getRotation(), id == null ? null : id.id()));
			} else if (e.hasCustomName() || e instanceof LivingEntity && !(e instanceof ArmorStand)) {
				// Mobs without a tag count too: the tag often belongs to an armor stand above them.
				beings.add(new Being(BuiltInRegistries.ENTITY_TYPE.getKey(e.getType()).toString(), e.getX(), e.getY(), e.getZ(), name(e)));
			}
		}
		BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();
		return new RoomScene(player.getX(), player.getY(), player.getZ(), Mth.wrapDegrees(player.getYRot()), beings, frames, held, maps,
				(x, y, z) -> BuiltInRegistries.BLOCK.getKey(level.getBlockState(pos.set(x, y, z)).getBlock()).toString());
	}

	private static String name(Entity e) {
		Component custom = e.getCustomName();
		if (custom != null) return custom.getString();
		return e instanceof Player p ? p.getGameProfile().name() : null;
	}

	private static Sheet sheet(MapId id, ClientLevel level) {
		MapItemSavedData data = MapItem.getSavedData(id, level);
		if (data == null) return new Sheet(id.id(), null, List.of());
		List<Marker> markers = new ArrayList<>();
		for (MapDecoration d : data.getDecorations()) {
			markers.add(new Marker(d.type().getRegisteredName(), d.x(), d.y(), d.rot(), d.name().map(Component::getString).orElse(null)));
		}
		return new Sheet(id.id(), data.colors, markers);
	}
}
