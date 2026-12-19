package dev.dungeonkit.core.capture;

import java.util.List;

/**
 * What is around the player at one moment, as the game has it: with real names, and block ids only asked for while
 * {@link RoomSnapshot} writes.
 *
 * @param yaw  where the player looks, in degrees as F3 shows them
 * @param held the maps in the hotbar
 * @param maps what the maps show, those in the hotbar first; the same one may be in here twice
 */
public record RoomScene(double x, double y, double z, float yaw, List<Being> beings, List<Frame> frames,
		List<Held> held, List<Sheet> maps, BlockIds blocks) {
	/** How far from the player entities and item frames are read. */
	public static final int RADIUS = 16;

	/** A mob, player or name tag. {@code name}: null when it has none. */
	public record Being(String typeId, double x, double y, double z, String name) {}

	/** An item frame. {@code mapId}: null when it holds something else. */
	public record Frame(String itemId, int x, int y, int z, String facing, int rotation, Integer mapId) {}

	public record Held(int slot, int mapId) {}

	/** {@code colours}: a byte per pixel, row by row; null when the server hasn't sent the map yet. */
	public record Sheet(int id, byte[] colours, List<Marker> markers) {}

	/** An icon on a map, in the map's own units: -128 to 127 across, a full turn is 16. {@code name} may be null. */
	public record Marker(String typeId, int x, int y, int rotation, String name) {}

	@FunctionalInterface
	public interface BlockIds {
		/** The registry id of the block there. */
		String at(int x, int y, int z);
	}
}
