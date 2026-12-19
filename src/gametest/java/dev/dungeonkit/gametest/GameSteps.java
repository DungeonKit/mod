package dev.dungeonkit.gametest;

import java.util.function.Supplier;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.minecraft.client.Minecraft;

/** What every part of the game test does. Called on the test's thread, not the game's. */
final class GameSteps {
	/** Longer than every entrance, so that a picture shows things at rest. */
	static final int SETTLE_TICKS = 10;

	private GameSteps() {}

	/** As if typed into the chat. {@code /dk} never leaves the client. */
	static void command(ClientGameTestContext context, String command) {
		context.runOnClient((Minecraft mc) -> mc.player.connection.sendCommand(command));
		context.waitTicks(2);
	}

	static void guiScale(ClientGameTestContext context, int scale) {
		context.runOnClient(mc -> mc.options.guiScale().set(scale));
		context.waitTick();
		int real = context.computeOnClient(mc -> (int) mc.getWindow().getGuiScale());
		check(real == scale, "GUI scale is " + real + ", not " + scale);
	}

	/** Waits until {@code actual}, asked on the client thread, is {@code expected}; after 10 s it says what it was instead. */
	static <T> void await(ClientGameTestContext context, String what, T expected, Supplier<T> actual) {
		for (int i = 0; i < ClientGameTestContext.DEFAULT_TIMEOUT; i++) {
			if (expected.equals(context.computeOnClient(mc -> actual.get()))) return;
			context.waitTick();
		}
		T last = context.computeOnClient(mc -> actual.get());
		throw new AssertionError(what + " is " + last + ", not " + expected);
	}

	static void check(boolean ok, String message) {
		if (!ok) throw new AssertionError(message);
	}
}
