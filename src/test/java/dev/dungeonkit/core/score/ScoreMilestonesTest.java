package dev.dungeonkit.core.score;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.util.OptionalInt;
import org.junit.jupiter.api.Test;

class ScoreMilestonesTest {
	private static OptionalInt t(int v) {
		return OptionalInt.of(v);
	}

	@Test
	void announcesEachThresholdOncePerRun() {
		ScoreMilestones m = new ScoreMilestones();
		assertEquals(ScoreMilestones.NONE, m.update(t(120)));
		assertEquals(ScoreMilestones.NONE, m.update(t(269)));
		assertEquals(ScoreTables.S, m.update(t(270)));
		assertEquals(ScoreMilestones.NONE, m.update(t(275)));
		assertEquals(ScoreMilestones.NONE, m.update(t(265)), "dropping below and back is not a new S");
		assertEquals(ScoreMilestones.NONE, m.update(t(271)));
		assertEquals(ScoreTables.S_PLUS, m.update(t(300)));
		assertEquals(ScoreMilestones.NONE, m.update(t(305)));
	}

	@Test
	void jumpingPastBothAnnouncesSPlusOnly() {
		ScoreMilestones m = new ScoreMilestones();
		m.update(t(200));
		assertEquals(ScoreTables.S_PLUS, m.update(t(301)));
		assertEquals(ScoreMilestones.NONE, m.update(t(302)));
	}

	@Test
	void unknownTotalsChangeNothing() {
		ScoreMilestones m = new ScoreMilestones();
		assertEquals(ScoreMilestones.NONE, m.update(OptionalInt.empty()));
		m.update(t(100));
		assertEquals(ScoreMilestones.NONE, m.update(OptionalInt.empty()));
		assertEquals(ScoreTables.S, m.update(t(280)));
	}

	@Test
	void alreadyMetOnFirstKnownEstimateIsSilent() {
		// Reconnecting into a run that is already at S+.
		ScoreMilestones m = new ScoreMilestones();
		assertEquals(ScoreMilestones.NONE, m.update(OptionalInt.empty()));
		assertEquals(ScoreMilestones.NONE, m.update(t(302)));
		assertEquals(ScoreMilestones.NONE, m.update(t(305)));
	}

	@Test
	void resetStartsAFreshRun() {
		ScoreMilestones m = new ScoreMilestones();
		m.update(t(0));
		m.update(t(300));
		m.reset();
		m.update(t(10));
		assertEquals(ScoreTables.S, m.update(t(290)));
	}
}
