package dev.dungeonkit.gametest;

import static dev.dungeonkit.gametest.GameSteps.await;
import static dev.dungeonkit.gametest.GameSteps.check;

import com.mojang.authlib.properties.PropertyMap;
import dev.dungeonkit.DungeonKit;
import dev.dungeonkit.core.event.EventBus;
import dev.dungeonkit.core.event.PollSelect;
import dev.dungeonkit.core.event.TabListEvent;
import io.netty.buffer.Unpooled;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Collections;
import java.util.EnumSet;
import java.util.List;
import java.util.UUID;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestServerContext;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.components.PlayerTabOverlay;
import net.minecraft.client.multiplayer.PlayerInfo;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.ComponentSerialization;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.protocol.game.ClientboundPlayerInfoUpdatePacket;
import net.minecraft.network.protocol.game.ClientboundPlayerInfoUpdatePacket.Action;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.GameType;

/**
 * A tab list as Hypixel makes one: made-up players whose display names are the lines. It is full, with one line too many, and
 * the lines are in order only for a reader that goes by everything the game sorts them by: the server's order, spectators last,
 * team, name. They are sent backwards.
 */
final class StagedTabList implements AutoCloseable {
	private static final int LINES = PollSelect.TAB_MAX_ENTRIES;
	/** The sample's lines in four parts (the last one filled up with blank lines), each with another reason to stand where it does. */
	private static final int PART = 6;
	private static final String BLANK = "§r";
	/** Never on screen, so never to be read. */
	private static final String TOO_MANY = "§r Crypts: §r§699§r";

	private final ClientGameTestContext context;
	private final TestServerContext server;
	private final List<String> sample;
	private final List<String> lines = new ArrayList<>();
	private final EventBus.Subscription reader;
	/** What the mod read last. Client thread only. */
	private List<String> read = List.of();

	private record Entry(UUID id, String name, GameType mode, int order, String line) {}

	StagedTabList(ClientGameTestContext context, TestServerContext server, List<String> sample) {
		this.context = context;
		this.server = server;
		this.sample = sample;
		check(sample.size() > 3 * PART && sample.size() <= 4 * PART, "The sample tab list has " + sample.size() + " lines");
		for (int part = 2; part < 4; part++) {
			server.runCommand("team add part" + part);
			for (int i = part * PART; i < (part + 1) * PART; i++) server.runCommand("team join part" + part + " " + name(i));
		}
		// Like Hypixel's, the list doesn't show the real players.
		server.runOnServer(s -> send(s, EnumSet.of(Action.UPDATE_LISTED),
				s.getPlayerList().getPlayers().stream().map(p -> new Entry(p.getUUID(), "", null, 0, null)).toList()));
		reader = context.computeOnClient(mc -> DungeonKit.BUS.subscribe(TabListEvent.class, e -> read = e.lines()));
		reset();
	}

	/** The sample again, not sent yet. */
	void reset() {
		lines.clear();
		lines.addAll(sample);
		while (lines.size() < LINES) lines.add(BLANK);
		lines.add(TOO_MANY);
	}

	/** Changes the one line with {@code part}; not sent yet. */
	void set(String part, String line) {
		List<String> found = lines.stream().filter(l -> l.contains(part)).toList();
		check(found.size() == 1, found.size() + " tab lines with " + part);
		lines.set(lines.indexOf(found.getFirst()), line);
	}

	/** Sends the list and waits until the mod has read it as it is on screen. */
	void send() {
		List<Entry> entries = new ArrayList<>();
		for (int i = 0; i < lines.size(); i++) {
			// Those below the sample are spectators without a team, which alone would put them before the teams.
			GameType mode = i < 4 * PART ? GameType.SURVIVAL : GameType.SPECTATOR;
			int order = i < PART ? 2 : i < LINES ? 1 : 0;
			entries.add(new Entry(id(i), name(i), mode, order, lines.get(i)));
		}
		Collections.reverse(entries);
		server.runOnServer(s -> send(s, EnumSet.of(Action.ADD_PLAYER, Action.UPDATE_GAME_MODE, Action.UPDATE_LISTED,
				Action.UPDATE_DISPLAY_NAME, Action.UPDATE_LIST_ORDER), entries));
		List<String> expected = List.copyOf(lines.subList(0, LINES));
		await(context, "Tab list", expected, () -> read);
		check(context.computeOnClient(StagedTabList::onScreen).equals(expected), "The game shows its tab list in another order");
	}

	/** Later parts have earlier names, so that the name alone gives the wrong order. */
	private static String name(int i) {
		return "!" + (char) ('Z' - i / PART) + (char) ('a' + i % PART);
	}

	private static UUID id(int i) {
		return UUID.nameUUIDFromBytes(name(i).getBytes(StandardCharsets.UTF_8));
	}

	/** The game's own answer, which has no public way to it. */
	private static List<String> onScreen(Minecraft mc) {
		PlayerTabOverlay tab = mc.gui.hud.getTabList();
		try {
			var method = PlayerTabOverlay.class.getDeclaredMethod("getPlayerInfos");
			method.setAccessible(true);
			List<String> out = new ArrayList<>();
			for (Object info : (List<?>) method.invoke(tab)) out.add(tab.getNameForDisplay((PlayerInfo) info).getString());
			return out;
		} catch (ReflectiveOperationException e) {
			throw new AssertionError(e);
		}
	}

	/** The packet can only be made from real players, or read from bytes. */
	private static void send(MinecraftServer server, EnumSet<Action> actions, List<Entry> entries) {
		RegistryFriendlyByteBuf buf = new RegistryFriendlyByteBuf(Unpooled.buffer(), server.registryAccess());
		ClientboundPlayerInfoUpdatePacket packet;
		try {
			buf.writeEnumSet(actions, Action.class);
			buf.writeVarInt(entries.size());
			for (Entry e : entries) {
				buf.writeUUID(e.id());
				for (Action action : actions) write(buf, action, e);
			}
			packet = ClientboundPlayerInfoUpdatePacket.STREAM_CODEC.decode(buf);
		} finally {
			buf.release();
		}
		for (ServerPlayer player : server.getPlayerList().getPlayers()) player.connection.send(packet);
	}

	private static void write(RegistryFriendlyByteBuf buf, Action action, Entry e) {
		switch (action) {
			case ADD_PLAYER -> {
				ByteBufCodecs.PLAYER_NAME.encode(buf, e.name());
				ByteBufCodecs.GAME_PROFILE_PROPERTIES.encode(buf, PropertyMap.EMPTY);
			}
			case UPDATE_GAME_MODE -> GameType.STREAM_CODEC.encode(buf, e.mode());
			case UPDATE_LISTED -> buf.writeBoolean(e.line() != null);
			case UPDATE_DISPLAY_NAME -> ComponentSerialization.TRUSTED_STREAM_CODEC.encode(present(buf), Component.literal(e.line()));
			case UPDATE_LIST_ORDER -> buf.writeVarInt(e.order());
			default -> throw new AssertionError(action);
		}
	}

	/** Says that a value that may be missing is there. */
	private static RegistryFriendlyByteBuf present(RegistryFriendlyByteBuf buf) {
		buf.writeBoolean(true);
		return buf;
	}

	@Override
	public void close() {
		context.runOnClient(mc -> reader.close());
	}
}
