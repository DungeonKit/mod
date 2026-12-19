package dev.dungeonkit.core.terminal;

/**
 * Where vanilla puts a chest GUI on screen: 176 wide, 114 + 18 per row tall, centred (the container screen's
 * {@code leftPos}/{@code topPos}, which are not public). Slot positions are relative to that corner.
 */
public final class ChestLayout {
	private ChestLayout() {}

	public static final int WIDTH = 176;
	static final int BASE_HEIGHT = 114;
	public static final int ROW = 18;
	/** Item area of a slot, in GUI pixels. */
	public static final int SLOT_SIZE = 16;

	public static int height(int rows) {
		return BASE_HEIGHT + rows * ROW;
	}

	public static int left(int screenWidth) {
		return (screenWidth - WIDTH) / 2;
	}

	public static int top(int screenHeight, int rows) {
		return (screenHeight - height(rows)) / 2;
	}
}
