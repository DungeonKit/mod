package dev.dungeonkit.core.sample;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import dev.dungeonkit.core.dungeon.DungeonState;
import dev.dungeonkit.core.dungeon.RunPhase;
import dev.dungeonkit.core.model.PartyMember;
import dev.dungeonkit.core.score.ScoreEstimate;
import dev.dungeonkit.core.score.ScoreTables;
import dev.dungeonkit.core.splits.Split;
import dev.dungeonkit.core.splits.SplitTimes;
import java.util.List;
import java.util.OptionalInt;
import org.junit.jupiter.api.Test;

/** The sample run could have been played: nothing in it contradicts the rest. */
class SampleRunTest {
	private static final List<RunPhase> MOMENTS = List.of(RunPhase.CLEARING, RunPhase.BOSS, RunPhase.END);

	@Test
	void theSplitsComeBeforeTheMomentAndInOrder() {
		for (RunPhase at : MOMENTS) {
			long last = 0;
			for (Split s : Split.values()) {
				if (!SampleRun.times(at).known(s)) continue;
				long t = SampleRun.times(at).get(s);
				assertTrue(t > last, at + " " + s);
				last = t;
			}
			assertTrue(last / 1000 <= SampleRun.state(at).elapsedSeconds().orElseThrow(), at.toString());
			assertEquals(at != RunPhase.CLEARING, SampleRun.times(at).known(Split.BOSS));
			assertEquals(at == RunPhase.END, SampleRun.times(at).known(Split.END));
		}
	}

	@Test
	void theRunEndsWithTheLastSplitAndTheEstimatedScore() {
		DungeonState end = SampleRun.state(RunPhase.END);
		assertEquals(SampleRun.times(RunPhase.END).get(Split.END) / 1000, end.elapsedSeconds().orElseThrow());
		assertEquals(OptionalInt.of(SampleRun.SCORE), ScoreEstimate.of(end).total());
		assertEquals(end.scoreRank().orElseThrow(), ScoreTables.tier(SampleRun.SCORE));
		assertTrue(end.won());
	}

	/** The best segments fit the best times, and the run is heading for an end near the one it has. */
	@Test
	void theBestSegmentsFitTheBestTimes() {
		long sum = 0, last = 0;
		for (Split s : Split.values()) {
			if (!SampleRun.SEGMENTS.known(s)) continue;
			long segment = SampleRun.SEGMENTS.get(s), best = SampleRun.BESTS.get(s);
			assertTrue(segment <= best - last, s.toString());
			sum += segment;
			last = best;
		}
		assertEquals(SampleRun.POSSIBLE, sum);
		assertEquals(396, SampleRun.projected(RunPhase.CLEARING) / 1000);
		assertEquals(405, SampleRun.projected(RunPhase.BOSS) / 1000);
		assertEquals(SplitTimes.UNKNOWN, SampleRun.projected(RunPhase.END));
	}

	@Test
	void nothingGoesBack() {
		DungeonState before = null;
		for (RunPhase at : MOMENTS) {
			DungeonState s = SampleRun.state(at);
			assertEquals(at, s.phase());
			assertEquals(45, Math.round(s.secretsFound().orElseThrow() * 100 / s.secretsPercent().orElseThrow()), "the floor's secrets");
			int deaths = 0;
			for (PartyMember m : s.party()) {
				deaths += SampleRun.deaths(at, m.name());
				assertTrue(!m.dead() || SampleRun.deaths(at, m.name()) > 0, m.name());
			}
			assertEquals(deaths, s.deaths().orElseThrow());
			if (before != null) {
				assertTrue(before.elapsedSeconds().orElseThrow() < s.elapsedSeconds().orElseThrow());
				assertTrue(before.deaths().orElseThrow() <= s.deaths().orElseThrow());
				assertTrue(before.secretsFound().orElseThrow() <= s.secretsFound().orElseThrow());
			}
			before = s;
		}
	}

	@Test
	void thereIsNoSampleOutsideTheRun() {
		assertThrows(IllegalArgumentException.class, () -> SampleRun.state(RunPhase.LOBBY));
	}
}
