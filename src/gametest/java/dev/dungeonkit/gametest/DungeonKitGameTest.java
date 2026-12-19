package dev.dungeonkit.gametest;

import static dev.dungeonkit.gametest.GameSteps.SETTLE_TICKS;
import static dev.dungeonkit.gametest.GameSteps.check;

import dev.dungeonkit.DungeonKit;
import dev.dungeonkit.mc.MixinReport;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.sounds.SoundSource;

/**
 * Starts the real game with the mod and goes through its parts, each in a world of its own: {@link ScreensGameTest} and
 * {@link StagedRunGameTest}. It fails if the game doesn't come up, a part finds something wrong, a mixin didn't take hold or a
 * subscriber threw. Run it with {@code tools/gametest.sh}, which can pick one part; it isn't part of {@code build}.
 */
public final class DungeonKitGameTest implements FabricClientGameTest {
	private static final int WIDTH = 1920, HEIGHT = 1080;
	/** "run", "screens", "all" (those two) or "fresh" (alone: it needs an untouched config). */
	private static final String PART = System.getProperty("dungeonkit.gametest", "all");

	/** The game can end with exit code 0 although the test failed, so the script looks for this file in the run folder. */
	private static final Path PASSED = Path.of("passed");

	@Override
	public void runTest(ClientGameTestContext context) {
		DungeonKit.LOG.info("Game test started: {}", PART);
		try {
			run(context);
			Files.createFile(PASSED);
			DungeonKit.LOG.info("Game test passed");
		} catch (IOException e) {
			throw new UncheckedIOException(e);
		} catch (RuntimeException | Error e) {
			DungeonKit.LOG.error("Game test failed", e);
			throw e;
		}
	}

	private static void run(ClientGameTestContext context) {
		context.waitForScreen(TitleScreen.class);
		context.runOnClient(mc -> mc.options.getSoundSourceOptionInstance(SoundSource.MASTER).set(0.0));
		context.getInput().resizeWindow(WIDTH, HEIGHT);
		context.waitTicks(SETTLE_TICKS);
		if (PART.equals("fresh")) {
			part(context, "Fresh config", StagedRunGameTest::fresh);
			return;
		}
		// The run last: its split table stays up for 15 s and would be in the pictures of the screens.
		if (!PART.equals("run")) part(context, "Screens", ScreensGameTest::run);
		if (!PART.equals("screens")) part(context, "Staged run", StagedRunGameTest::run);
	}

	private static void part(ClientGameTestContext context, String name, FabricClientGameTest part) {
		long start = System.nanoTime();
		part.runTest(context);
		check(MixinReport.missing().isEmpty(), "Mixins that didn't take hold: " + MixinReport.missing());
		int failures = context.computeOnClient(mc -> DungeonKit.BUS.failureCount());
		check(failures == 0, failures + " event errors, see the log");
		DungeonKit.LOG.info("{}: {} s", name, (System.nanoTime() - start) / 1_000_000_000);
	}
}
