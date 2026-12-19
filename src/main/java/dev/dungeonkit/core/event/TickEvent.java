package dev.dungeonkit.core.event;

/**
 * End of a client tick. One mutable instance is reused by the producer so posting allocates nothing; subscribers
 * must not keep a reference to it.
 */
public final class TickEvent {
	private long tick;

	/** Client ticks since the mod started. */
	public long tick() {
		return tick;
	}

	/** Producer only: advances the counter and returns this instance for posting. */
	public TickEvent advance() {
		tick++;
		return this;
	}
}
