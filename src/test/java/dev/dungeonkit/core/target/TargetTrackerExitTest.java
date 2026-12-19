package dev.dungeonkit.core.target;

import static org.junit.jupiter.api.Assertions.assertNull;

import org.junit.jupiter.api.Test;

class TargetTrackerExitTest {
	@Test
	void turningOnReduceMotionShortensTheFade() {
		TargetTracker t = new TargetTracker(250);
		t.see(new Target(1, TargetKind.FEL, "Fel", 5, 10), 0);
		t.exitMs(0);
		assertNull(t.shown(TargetTracker.LINGER_MS));
	}
}
