package dev.dungeonkit.core.mobs;

/**
 * How a marked mob is drawn in the world (docs/DESIGN.md "World highlights"). Whatever the style, a kind keeps its shape
 * (outline, outline with a band, filled), so the Mobs panel's key always matches and no kind rests on colour alone.
 */
public enum HighlightStyle {
	/** A 2 px box round the hitbox (the plain style). */
	BOX,
	/** A 1 px box and four corner brackets round it on screen, breathing slowly where motion is on. */
	LOCK_ON,
	/** A 1 px box only: the quietest. */
	OUTLINE;

	/** Whether the brackets are drawn. */
	public boolean brackets() {
		return this == LOCK_ON;
	}

	/** The box's outline in pixels. */
	public float outlineWidth() {
		return this == BOX ? 2f : 1f;
	}
}
