package dev.dungeonkit.core.event;

/**
 * A HUD frame is being drawn. One mutable instance is reused by the producer so the render path allocates nothing;
 * subscribers must not keep a reference to it. Carries no Minecraft types: drawing goes through {@code ui}.
 */
public final class HudRenderEvent {
	private float partialTick;
	private long frame;

	/** Fraction of the way between the last tick and the next one, 0..1, for frame-time interpolation. */
	public float partialTick() {
		return partialTick;
	}

	/** Frames drawn since the mod started. */
	public long frame() {
		return frame;
	}

	/** Producer only: sets the frame data and returns this instance for posting. */
	public HudRenderEvent next(float partialTick) {
		this.partialTick = partialTick;
		frame++;
		return this;
	}
}
