package dev.dungeonkit.mc;

import dev.dungeonkit.DungeonKit;
import dev.dungeonkit.core.event.ActionBarEvent;
import dev.dungeonkit.core.event.ChatLineEvent;
import dev.dungeonkit.core.event.EventBus;
import dev.dungeonkit.core.event.SubtitleEvent;
import dev.dungeonkit.core.event.WorldChangeEvent;
import java.util.concurrent.Executor;
import java.util.function.BooleanSupplier;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientLevelEvents;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.message.v1.ClientReceiveMessageEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.minecraft.network.chat.Component;

/**
 * What the server sends and where the player is, from Fabric's events to ours.
 *
 * <p>Text is read from the "allow" events, where it is still as the server sent it. Fabric asks every listener there,
 * also after one said no. {@code GAME} and {@code SUBTITLE} come too late: a chat cleaner that hides the line about a key
 * would hide it from the run as well. Our listeners always say yes, so what is shown never depends on us.
 */
final class GameEvents {

	private final EventBus bus;
	private final BooleanSupplier rawLogging;
	private final Executor clientThread;
	private final BooleanSupplier inLevel;
	private boolean wasInLevel;

	/**
	 * @param clientThread runs a task on the client thread, at once when already there
	 * @param inLevel      whether the client has a level now
	 */
	GameEvents(EventBus bus, BooleanSupplier rawLogging, Executor clientThread, BooleanSupplier inLevel) {
		this.bus = bus;
		this.rawLogging = rawLogging;
		this.clientThread = clientThread;
		this.inLevel = inLevel;
	}

	void register() {
		ClientReceiveMessageEvents.ALLOW_GAME.register((message, actionBar) -> {
			onMessage(message, actionBar);
			return true;
		});
		ClientReceiveMessageEvents.ALLOW_SUBTITLE.register(subtitle -> {
			onSubtitle(subtitle);
			return true;
		});
		// Only for a new level; leaving to the title screen is one of the two below.
		ClientLevelEvents.AFTER_CLIENT_LEVEL_CHANGE.register((client, level) -> bus.post(WorldChangeEvent.INSTANCE));
		// When the server closes the connection, this comes on the network thread.
		ClientPlayConnectionEvents.DISCONNECT.register((handler, client) ->
				clientThread.execute(() -> bus.post(WorldChangeEvent.INSTANCE)));
		ClientTickEvents.END_CLIENT_TICK.register(client -> lookForLostLevel());
	}

	/**
	 * The disconnect alone is not enough: the game drops all waiting tasks when it handles one, ours too if it was
	 * queued after this frame's tasks ran, and a connection that breaks while the player changes servers (in the
	 * configuration phase) is another event. Posting twice does no harm.
	 */
	private void lookForLostLevel() {
		boolean now = inLevel.getAsBoolean();
		if (wasInLevel && !now) bus.post(WorldChangeEvent.INSTANCE);
		wasInLevel = now;
	}

	private void onMessage(Component message, boolean actionBar) {
		if (actionBar) { // not logged, it changes several times a second
			bus.post(ActionBarEvent.of(message.getString()));
			return;
		}
		ChatLineEvent line = ChatLineEvent.of(message.getString());
		if (rawLogging.getAsBoolean()) DungeonKit.LOG.info("[chat] {}", line.plain());
		bus.post(line);
	}

	private void onSubtitle(Component subtitle) {
		SubtitleEvent event = SubtitleEvent.of(subtitle.getString());
		if (event.plain().isEmpty()) return;
		if (rawLogging.getAsBoolean()) DungeonKit.LOG.info("[subtitle] {}", event.plain());
		bus.post(event);
	}
}
