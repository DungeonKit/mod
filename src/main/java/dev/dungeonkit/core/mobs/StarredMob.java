package dev.dungeonkit.core.mobs;

/**
 * A marked mob the player can see: its entity id (stable while loaded), kind, feet position, hitbox size, and where
 * its feet were one tick earlier ({@code prevX/Y/Z}), so a box can glide between ticks instead of stepping.
 */
public record StarredMob(int id, MobKind kind, double x, double y, double z, double width, double height,
		double prevX, double prevY, double prevZ) {
	/** A mob standing still (no motion since the last tick). */
	public StarredMob(int id, MobKind kind, double x, double y, double z, double width, double height) {
		this(id, kind, x, y, z, width, height, x, y, z);
	}

	/** Whether these fields all equal the given ones (no allocation: the scanner checks before building a new one). */
	public boolean same(int id, double x, double y, double z, double width, double height, double prevX, double prevY,
			double prevZ) {
		return this.id == id && this.x == x && this.y == y && this.z == z && this.width == width
				&& this.height == height && this.prevX == prevX && this.prevY == prevY && this.prevZ == prevZ;
	}
}
