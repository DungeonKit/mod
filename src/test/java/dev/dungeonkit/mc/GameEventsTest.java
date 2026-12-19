package dev.dungeonkit.mc;

import static org.junit.jupiter.api.Assertions.*;

import dev.dungeonkit.core.event.ActionBarEvent;
import dev.dungeonkit.core.event.ChatLineEvent;
import dev.dungeonkit.core.event.EventBus;
import dev.dungeonkit.core.event.SubtitleEvent;
import dev.dungeonkit.core.event.WorldChangeEvent;
import java.util.ArrayList;
import java.util.List;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientLevelEvents;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.message.v1.ClientReceiveMessageEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.minecraft.network.chat.Component;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

/** Runs the real Fabric events the way Fabric's own mixins do, beside another mod that hides or rewrites text. */
class GameEventsTest {
	private static final List<Object> seen = new ArrayList<>();
	private static final List<Runnable> clientTasks = new ArrayList<>();
	private static boolean otherModHides;
	private static boolean inLevel;
	private static String otherModAppends = "";

	/** Fabric events have no way to unregister, so everything is registered once for the class. */
	@BeforeAll
	static void register() {
		// The other mod first: being seen must not depend on who registers earlier.
		ClientReceiveMessageEvents.ALLOW_GAME.register((message, actionBar) -> !otherModHides);
		ClientReceiveMessageEvents.MODIFY_GAME.register((message, actionBar) ->
				Component.literal(message.getString() + otherModAppends));
		ClientReceiveMessageEvents.ALLOW_SUBTITLE.register(subtitle -> !otherModHides);
		ClientReceiveMessageEvents.MODIFY_SUBTITLE.register(subtitle ->
				Component.literal(subtitle.getString() + otherModAppends));
		EventBus bus = new EventBus((event, ex) -> fail(ex));
		bus.subscribe(Object.class, seen::add);
		new GameEvents(bus, () -> false, clientTasks::add, () -> inLevel).register();
	}

	@BeforeEach
	void reset() {
		inLevel = false;
		tick();
		seen.clear();
		clientTasks.clear();
		otherModHides = false;
		otherModAppends = "";
	}

	/** What Fabric's ChatListenerMixin does with a system message. Returns whether it is shown. */
	private static boolean message(String text, boolean actionBar) {
		Component message = Component.literal(text);
		if (!ClientReceiveMessageEvents.ALLOW_GAME.invoker().allowReceiveGameMessage(message, actionBar)) {
			ClientReceiveMessageEvents.GAME_CANCELED.invoker().onReceiveGameMessageCanceled(message, actionBar);
			return false;
		}
		message = ClientReceiveMessageEvents.MODIFY_GAME.invoker().modifyReceivedGameMessage(message, actionBar);
		ClientReceiveMessageEvents.GAME.invoker().onReceiveGameMessage(message, actionBar);
		return true;
	}

	/** What Fabric's ClientPacketListenerMixin does with a subtitle packet. */
	private static boolean subtitle(String text) {
		Component subtitle = Component.literal(text);
		if (!ClientReceiveMessageEvents.ALLOW_SUBTITLE.invoker().allowReceiveSubtitle(subtitle)) {
			ClientReceiveMessageEvents.SUBTITLE_CANCELED.invoker().onReceiveSubtitleCanceled(subtitle);
			return false;
		}
		subtitle = ClientReceiveMessageEvents.MODIFY_SUBTITLE.invoker().modifyReceivedSubtitle(subtitle);
		ClientReceiveMessageEvents.SUBTITLE.invoker().onReceiveSubtitle(subtitle);
		return true;
	}

	@Test
	void everyTextArrivesOnceAndIsStillShown() {
		assertTrue(message("§aThe §cBLOOD DOOR§a has been opened!", false));
		assertTrue(message("§73/7 Secrets", true));
		assertTrue(subtitle("§a1/2 Energy Crystals are now active!"));
		assertEquals(List.of(ChatLineEvent.of("§aThe §cBLOOD DOOR§a has been opened!"), ActionBarEvent.of("§73/7 Secrets"),
				SubtitleEvent.of("§a1/2 Energy Crystals are now active!")), seen);
	}

	/** Chat cleaners hide key, door and boss lines. The run goes on all the same. */
	@Test
	void textAnotherModHidesIsStillReadOnceAndStaysHidden() {
		otherModHides = true;
		assertFalse(message("The BLOOD DOOR has been opened!", false));
		assertFalse(message("§73/7 Secrets", true));
		assertFalse(subtitle("2/2 Energy Crystals are now active!"));
		assertEquals(List.of(ChatLineEvent.of("The BLOOD DOOR has been opened!"), ActionBarEvent.of("§73/7 Secrets"),
				SubtitleEvent.of("2/2 Energy Crystals are now active!")), seen);
	}

	/** Like the "(2)" a chat compacter puts behind a repeated line: parsers match whole lines. */
	@Test
	void textAnotherModRewritesIsReadAsTheServerSentIt() {
		otherModAppends = " (2)";
		message("The BLOOD DOOR has been opened!", false);
		subtitle("2/2 Energy Crystals are now active!");
		assertEquals(List.of(ChatLineEvent.of("The BLOOD DOOR has been opened!"),
				SubtitleEvent.of("2/2 Energy Crystals are now active!")), seen);
	}

	@Test
	void anEmptySubtitleIsNoEvent() {
		subtitle("§r ");
		assertEquals(List.of(), seen);
	}

	/** When the server closes the connection, Fabric calls this on the network thread; the bus is for the client thread. */
	@Test
	void aDisconnectWaitsForTheClientThread() {
		ClientPlayConnectionEvents.DISCONNECT.invoker().onPlayDisconnect(null, null);
		assertEquals(List.of(), seen);
		assertEquals(1, clientTasks.size());
		clientTasks.getFirst().run();
		assertEquals(List.of(WorldChangeEvent.INSTANCE), seen);
	}

	private static void tick() {
		ClientTickEvents.END_CLIENT_TICK.invoker().onEndTick(null);
	}

	/**
	 * Regression: {@code Minecraft.disconnect} drops every waiting task, also the one from the test above when the
	 * connection broke after this frame's tasks ran. And when it breaks during the configuration phase of a server
	 * switch, Fabric calls another event. The run went on in the menu then.
	 */
	@Test
	void aLostLevelCountsWithoutTheDisconnect() {
		inLevel = true;
		tick();
		ClientPlayConnectionEvents.DISCONNECT.invoker().onPlayDisconnect(null, null);
		clientTasks.clear();
		tick();
		assertEquals(List.of(), seen, "the level is still there");
		inLevel = false;
		tick();
		assertEquals(List.of(WorldChangeEvent.INSTANCE), seen);
		tick();
		assertEquals(1, seen.size(), "once, not on every tick in the menu");
	}

	@Test
	void aNewLevelCountsAtOnce() {
		ClientLevelEvents.AFTER_CLIENT_LEVEL_CHANGE.invoker().afterLevelChange(null, null);
		assertEquals(List.of(WorldChangeEvent.INSTANCE), seen);
		assertEquals(List.of(), clientTasks);
	}
}
