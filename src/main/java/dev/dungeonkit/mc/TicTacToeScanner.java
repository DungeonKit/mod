package dev.dungeonkit.mc;

import dev.dungeonkit.DungeonKit;
import dev.dungeonkit.core.puzzle.tictactoe.MapMarks;
import dev.dungeonkit.core.puzzle.tictactoe.Mark;
import dev.dungeonkit.core.puzzle.tictactoe.TicTacToeWall;
import dev.dungeonkit.core.puzzle.tictactoe.TicTacToeWall.Frame;
import dev.dungeonkit.feature.tictactoe.TicTacToeFeature;
import java.util.ArrayList;
import java.util.List;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.entity.decoration.ItemFrame;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.MapItem;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.ButtonBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.AttachFace;
import net.minecraft.world.level.saveddata.maps.MapItemSavedData;

/**
 * Feeds the Tic Tac Toe feature: on the ticks it asks for ({@link TicTacToeFeature#scanDue}, a few times a second
 * while the puzzle is open), lists the wall-mounted item frames holding a map within
 * {@link TicTacToeWall#SEARCH_RADIUS} of the player and what each map shows ({@link MapMarks}), and answers where the
 * stone buttons of the empty squares are. A map whose data the
 * client hasn't received yet counts as unreadable, so the whole wall waits for it. Reads only.
 */
public final class TicTacToeScanner {
	private final TicTacToeFeature feature;
	private final List<Frame> frames = new ArrayList<>();
	private long tick;
	private boolean failureLogged;

	public TicTacToeScanner(TicTacToeFeature feature) {
		this.feature = feature;
	}

	public void register() {
		ClientTickEvents.END_CLIENT_TICK.register(this::onTick);
	}

	private void onTick(Minecraft client) {
		tick++;
		if (client.player == null || client.level == null || !feature.scanDue(tick)) return;
		try {
			frames.clear();
			for (ItemFrame f : client.level.getEntitiesOfClass(ItemFrame.class,
					client.player.getBoundingBox().inflate(TicTacToeWall.SEARCH_RADIUS))) {
				Direction facing = f.getDirection();
				if (facing.getAxis() == Direction.Axis.Y) continue; // floor or ceiling frame
				ItemStack stack = f.getItem();
				if (!(stack.getItem() instanceof MapItem)) continue;
				MapItemSavedData data = MapItem.getSavedData(stack, client.level);
				Mark mark = data == null ? null : MapMarks.read(data.colors).orElse(null);
				BlockPos at = f.getPos();
				frames.add(new Frame(at.getX(), at.getY(), at.getZ(), facing.getStepX(), facing.getStepZ(), mark));
			}
			feature.scan(tick, frames, (x, y, z, dx, dz) -> buttonAt(client.level, x, y, z, dx, dz));
		} catch (RuntimeException ex) {
			if (!failureLogged) {
				failureLogged = true;
				DungeonKit.LOG.error("Tic Tac Toe wall scan failed; further failures are not logged", ex);
			}
		}
	}

	/** Hypixel puts a stone button on every empty square (NoammAddons, TicTacToeSolver.kt). */
	private static boolean buttonAt(Level level, int x, int y, int z, int dx, int dz) {
		BlockState block = level.getBlockState(new BlockPos(x, y, z));
		if (!block.is(Blocks.STONE_BUTTON) || block.getValue(ButtonBlock.FACE) != AttachFace.WALL) return false;
		Direction facing = block.getValue(ButtonBlock.FACING);
		return facing.getStepX() == dx && facing.getStepZ() == dz;
	}
}
