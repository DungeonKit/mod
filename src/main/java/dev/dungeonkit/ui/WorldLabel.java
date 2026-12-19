package dev.dungeonkit.ui;

/**
 * A short text label at a point in the world (docs/DESIGN.md "World highlights" labels): it faces the camera, sits on a
 * small slab of stone ({@link Theme#BG_PANEL}, its corners cut) or, in a plain {@link Look},
 * on a flat plate, and its size is clamped so it stays readable far away without getting huge up close. Pure data plus the
 * maths; the {@code mc} layer draws it, depth-tested like {@link WorldHighlight}.
 *
 * <p>{@code (x, y, z)} is the bottom centre of the text in world blocks. Labels farther than {@link #CULL_DISTANCE}
 * from the camera are not drawn.
 *
 * <p>A label on something that moves carries how far it moved over the last tick ({@code dx, dy, dz}) and is drawn
 * {@link WorldHighlight#lag} of that behind, like a box, so it glides along.
 */
public record WorldLabel(String text, double x, double y, double z, int colour, double dx, double dy, double dz) {
	/** World blocks per text pixel at {@link #REFERENCE_DISTANCE}: the size of a vanilla name tag. */
	public static final float BASE_SCALE = 0.025f;
	/** Between {@link #MIN_FACTOR} and {@link #MAX_FACTOR} of this distance the label keeps one size on screen. */
	public static final double REFERENCE_DISTANCE = 8;
	/** Closer than half the reference distance the label stops shrinking in the world, so it grows on screen gently. */
	public static final double MIN_FACTOR = 0.5;
	/** Farther than 2.5× the reference distance (20 blocks) it stops growing in the world and shrinks on screen. */
	public static final double MAX_FACTOR = 2.5;
	/** Past this many blocks from the camera a label is not drawn. */
	public static final double CULL_DISTANCE = 32;
	/** Gap in blocks between the top of a mob and the label over it. */
	public static final double MOB_GAP = 0.25;

	/**
	 * From the top of a player to a label over their name, in blocks. The game's text starts half a block up and goes down from there
	 * (its background 1px higher); on top of that the farthest a plate reaches below its anchor, and a little air.
	 */
	public static final double NAME_GAP = 0.5 + 1 * BASE_SCALE + 2 * BASE_SCALE * MAX_FACTOR + 0.05;
	/** How much higher the game writes a name with a score under it. */
	public static final double SCORE_LINE = 9 * 1.15 * BASE_SCALE;

	/** From the anchor up to the top of the text, in text pixels. */
	public static final int TEXT_RISE = 8;

	/** The farthest a label reaches above its anchor, in blocks: the text and 2px of stone, at the largest scale. */
	public static final double MAX_HEIGHT = (TEXT_RISE + 2) * BASE_SCALE * MAX_FACTOR;

	public WorldLabel {
		if (text == null || text.isEmpty()) throw new IllegalArgumentException("empty label");
	}

	/** A label that doesn't move. */
	public WorldLabel(String text, double x, double y, double z, int colour) {
		this(text, x, y, z, colour, 0, 0, 0);
	}

	/** A label just above a mob {@code height} tall whose feet are at x, y, z. */
	public static WorldLabel overMob(String text, double x, double y, double z, double height, int colour) {
		return new WorldLabel(text, x, y + height + MOB_GAP, z, colour);
	}

	/** A label above the name the game writes over a player {@code height} tall whose feet are at x, y, z. */
	public static WorldLabel overName(String text, double x, double y, double z, double height, boolean scoreLine, int colour) {
		return new WorldLabel(text, x, y + height + NAME_GAP + (scoreLine ? SCORE_LINE : 0), z, colour);
	}

	/** This label on something that went from px, py, pz to x, y, z over the last tick. */
	public WorldLabel from(double px, double py, double pz, double x, double y, double z) {
		return new WorldLabel(text, this.x, this.y, this.z, colour, x - px, y - py, z - pz);
	}

	/** Squared distance from a camera at cx, cy, cz (no square root: the cull test needs none). */
	public double distanceSq(double cx, double cy, double cz) {
		double dx = x - cx, dy = y - cy, dz = z - cz;
		return dx * dx + dy * dy + dz * dz;
	}

	/** Whether a label this far (squared) from the camera is drawn. */
	public static boolean visible(double distanceSq) {
		return distanceSq <= CULL_DISTANCE * CULL_DISTANCE;
	}

	/**
	 * World blocks per text pixel at {@code distance} blocks from the camera: {@link #BASE_SCALE} at the reference
	 * distance, growing with distance so the label keeps its size on screen, clamped to [{@link #MIN_FACTOR},
	 * {@link #MAX_FACTOR}] × base so it never balloons up close or grows forever far away.
	 */
	public static float scale(double distance) {
		double factor = Math.clamp(distance / REFERENCE_DISTANCE, MIN_FACTOR, MAX_FACTOR);
		return (float) (BASE_SCALE * factor);
	}
}
