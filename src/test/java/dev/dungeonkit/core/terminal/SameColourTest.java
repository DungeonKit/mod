package dev.dungeonkit.core.terminal;

import static dev.dungeonkit.core.terminal.TerminalColour.*;
import static org.junit.jupiter.api.Assertions.*;

import dev.dungeonkit.core.terminal.SameColour.Clicks;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.Test;

/** Boards are made up (synthetic): the colour cycle itself is unverified. */
class SameColourTest {
	/** Panes in slots 10, 11, 12, ... */
	static List<TerminalSlot> board(TerminalColour... colours) {
		List<TerminalSlot> out = new ArrayList<>();
		for (int i = 0; i < colours.length; i++) out.add(pane(10 + i, colours[i]));
		return out;
	}

	static TerminalSlot pane(int index, TerminalColour c) {
		return new TerminalSlot(index, "minecraft:" + c.id() + "_stained_glass_pane", "", 1, false);
	}

	@Test
	void clicksGoTheShorterWayRound() {
		assertEquals(0, SameColour.clicks(RED, RED));
		assertEquals(2, SameColour.clicks(RED, YELLOW));
		assertEquals(-2, SameColour.clicks(YELLOW, RED));
		assertEquals(1, SameColour.clicks(BLUE, RED), "forward past the end of the cycle");
		assertEquals(-1, SameColour.clicks(RED, BLUE), "back past the start of the cycle");
		assertEquals(-2, SameColour.clicks(RED, GREEN));
	}

	@Test
	void clicksLandOnTheTargetFromEveryColour() {
		int n = SameColour.CYCLE.size();
		for (int from = 0; from < n; from++) {
			for (int to = 0; to < n; to++) {
				int c = SameColour.clicks(SameColour.CYCLE.get(from), SameColour.CYCLE.get(to));
				assertEquals(to, Math.floorMod(from + c, n));
				assertTrue(Math.abs(c) <= n / 2, from + " to " + to + " took " + c);
			}
		}
	}

	@Test
	void picksTheColourNeedingTheFewestClicks() {
		assertEquals(Optional.of(GREEN), SameColour.cheapest(board(GREEN, RED, GREEN, GREEN), null));
		assertEquals(Optional.of(ORANGE), SameColour.cheapest(board(RED, RED, YELLOW, YELLOW, ORANGE), null),
				"one step for all beats matching the biggest group");
	}

	@Test
	void tiesGoToThePreferredColourThenTheFirstInTheCycle() {
		assertEquals(Optional.of(RED), SameColour.cheapest(board(ORANGE, RED), null));
		assertEquals(Optional.of(ORANGE), SameColour.cheapest(board(ORANGE, RED), ORANGE));
		assertEquals(Optional.of(RED), SameColour.cheapest(board(ORANGE, RED, RED), ORANGE), "only breaks ties");
	}

	@Test
	void onlyPanesInACycleColourCount() {
		List<TerminalSlot> slots = new ArrayList<>(board(RED, ORANGE));
		slots.add(pane(0, BLACK));
		slots.add(pane(20, LIME));
		slots.add(new TerminalSlot(21, "minecraft:blue_wool", "Blue Wool", 1, false));
		slots.add(new TerminalSlot(22, "", "", 0, false));
		slots.add(new TerminalSlot(23, "minecraft:stained_glass_pane", "", 1, false));
		assertEquals(List.of(new Clicks(11, -1)), SameColour.toward(RED, slots));
		assertEquals(Optional.empty(), SameColour.cheapest(List.of(pane(0, BLACK)), RED), "no puzzle pane, no target");
	}

	@Test
	void panesOnTheTargetNeedNothing() {
		assertEquals(List.of(new Clicks(11, 1), new Clicks(13, -2)),
				SameColour.toward(RED, board(RED, BLUE, RED, YELLOW)));
		assertEquals(List.of(), SameColour.toward(BLUE, board(BLUE, BLUE)));
	}
}
