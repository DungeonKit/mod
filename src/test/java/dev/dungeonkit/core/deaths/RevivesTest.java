package dev.dungeonkit.core.deaths;

import static dev.dungeonkit.core.deaths.RunStates.*;
import static org.junit.jupiter.api.Assertions.assertEquals;

import dev.dungeonkit.core.dungeon.DungeonState;
import dev.dungeonkit.core.dungeon.RunPhase;
import dev.dungeonkit.core.model.PartyMember;
import java.util.List;
import org.junit.jupiter.api.Test;

class RevivesTest {
	final Revives revives = new Revives(() -> "Steve");

	List<String> see(PartyMember... party) {
		return revives.update(state(7, RunPhase.CLEARING, 100, party));
	}

	@Test
	void deadThenAliveIsBackOnce() {
		assertEquals(List.of(), see(alive("Alex"), alive("jeb_")));
		assertEquals(List.of(), see(alive("Alex"), dead("jeb_")));
		assertEquals(List.of("jeb_"), see(alive("Alex"), alive("jeb_")));
		assertEquals(List.of(), see(alive("Alex"), alive("jeb_")));
	}

	@Test
	void severalAtOnceComeInTabOrder() {
		see(dead("jeb_"), dead("Alex"));
		assertEquals(List.of("jeb_", "Alex"), see(alive("jeb_"), alive("Alex")));
	}

	/** Leaving the party or a tab read that misses someone is no revive, and doesn't hide the real one. */
	@Test
	void missingFromTheTabIsNotBack() {
		see(alive("Alex"), dead("jeb_"));
		assertEquals(List.of(), see(alive("Alex")));
		assertEquals(List.of(), see(alive("Alex"), dead("jeb_")));
		assertEquals(List.of(), see(alive("Alex"), unreadable("jeb_")));
		assertEquals(List.of("jeb_"), see(alive("Alex"), alive("jeb_")));
	}

	@Test
	void youKnowThatYouAreBack() {
		see(dead("Steve"), dead("jeb_"));
		assertEquals(List.of("jeb_"), see(alive("Steve"), alive("jeb_")));
	}

	@Test
	void onlyDuringARunAndNotAcrossABreak() {
		see(dead("jeb_"));
		assertEquals(List.of(), revives.update(state(7, RunPhase.END, 300, alive("jeb_"))), "the run is over");
		see(dead("jeb_"));
		revives.update(DungeonState.OUTSIDE);
		assertEquals(List.of(), see(alive("jeb_")), "who knows how long ago that was");
		see(dead("jeb_"));
		revives.reset();
		assertEquals(List.of(), see(alive("jeb_")));
	}

	@Test
	void worksInTheBossRoom() {
		revives.update(state(7, RunPhase.BOSS, 300, dead("jeb_")));
		assertEquals(List.of("jeb_"), revives.update(state(7, RunPhase.BOSS, 310, alive("jeb_"))));
	}
}
