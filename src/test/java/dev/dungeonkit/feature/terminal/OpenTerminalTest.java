package dev.dungeonkit.feature.terminal;

import static org.junit.jupiter.api.Assertions.*;

import dev.dungeonkit.core.config.Config;
import dev.dungeonkit.core.config.FeatureSettings;
import dev.dungeonkit.core.terminal.TerminalSlot;
import dev.dungeonkit.core.terminal.TerminalSlots;
import dev.dungeonkit.ui.SlotHighlight;
import java.util.List;
import org.junit.jupiter.api.Test;

/** One open terminal from frame to frame: when its slots are read again, and what a resize or reopening does. */
class OpenTerminalTest {
	private static final String ORDER = "Click in order!", SAME = "Change all to same color!";

	private final Config config = new Config();
	private final TerminalHelperFeature feature = new TerminalHelperFeature(config);

	private FeatureSettings settings() {
		return config.feature(TerminalHelperFeature.SPEC.id()).orElseThrow();
	}

	/** A container whose slots hold stack objects, like the game's. */
	private static final class Menu implements TerminalSlots {
		private record Stack(String colour, int count) {}

		final Stack[] stacks;
		final int[] counts;
		boolean carrying;
		int reads;

		Menu(int size) {
			stacks = new Stack[size];
			counts = new int[size];
		}

		/** A server update: a new stack object, even when it looks the same. */
		Menu set(int i, String colour, int count) {
			stacks[i] = colour == null ? null : new Stack(colour, count);
			counts[i] = count;
			return this;
		}

		@Override
		public int size() {
			return stacks.length;
		}

		@Override
		public Object stack(int i) {
			return stacks[i];
		}

		@Override
		public int count(int i) {
			return counts[i];
		}

		@Override
		public boolean carrying() {
			return carrying;
		}

		@Override
		public TerminalSlot read(int i) {
			reads++;
			if (stacks[i] == null) return null;
			return new TerminalSlot(i, "minecraft:" + stacks[i].colour() + "_stained_glass_pane", "", counts[i], false);
		}
	}

	private static Menu order() {
		return new Menu(4).set(0, "red", 2).set(1, "red", 1).set(3, "red", 3);
	}

	private static Menu same(String... colours) {
		Menu m = new Menu(colours.length);
		for (int i = 0; i < colours.length; i++) m.set(i, colours[i], 1);
		return m;
	}

	private OpenTerminal open(Object menu, String title, TerminalSlots slots) {
		return feature.open(menu, title, slots).orElseThrow();
	}

	private static List<Integer> slots(OpenTerminal t) {
		return t.marks().stream().map(SlotHighlight::slot).toList();
	}

	private static List<String> labels(OpenTerminal t) {
		return t.marks().stream().map(h -> h.slot() + ":" + h.label()).toList();
	}

	@Test
	void onlyATerminalIsOpened() {
		Menu m = order();
		assertTrue(feature.open(m, ORDER, m).isPresent());
		assertTrue(feature.open(m, "§8Click in §lorder!", m).isPresent(), "formatting codes don't matter");
		assertTrue(feature.open(m, "Click in\u200b order!", m).isPresent(), "nor do invisible characters");
		assertTrue(feature.open(m, "Large Chest", m).isEmpty());
		assertTrue(feature.open(m, "Click the button on time!", m).isPresent(), "its button is marked at the moment");
		assertTrue(feature.open(m, null, m).isEmpty());
	}

	@Test
	void marksTheSlotsAsTheyAreAndSkipsEmptyOnes() {
		Menu m = order();
		assertEquals(List.of(1, 0, 3), slots(open(m, ORDER, m)));
	}

	@Test
	void unchangedFramesReadNothing() {
		Menu m = order();
		OpenTerminal t = open(m, ORDER, m);
		List<SlotHighlight> first = t.marks();
		int reads = m.reads;
		for (int i = 0; i < 100; i++) assertSame(first, t.marks());
		assertEquals(reads, m.reads);
	}

	@Test
	void aNewStackInASlotIsReadAgain() {
		Menu m = order();
		OpenTerminal t = open(m, ORDER, m);
		t.marks();
		m.set(1, "lime", 1);
		assertEquals(List.of(0, 3), slots(t));
	}

	@Test
	void aCountChangedInTheSameStackIsReadAgain() {
		Menu m = order();
		OpenTerminal t = open(m, ORDER, m);
		t.marks();
		m.counts[1] = 9;
		assertEquals(List.of(0, 3, 1), slots(t));
	}

	@Test
	void itemsThatArriveAfterTheContainerOpenedAreMarked() {
		Menu m = new Menu(4);
		OpenTerminal t = open(m, ORDER, m);
		assertEquals(List.of(), slots(t));
		m.set(2, "red", 1);
		assertEquals(List.of(2), slots(t));
	}

	@Test
	void offMarksNothingAndOnAgainShowsTheSlotsAsTheyAreThen() {
		Menu m = order();
		OpenTerminal t = open(m, ORDER, m);
		t.marks();
		settings().setEnabled(false);
		m.set(1, "lime", 1);
		assertEquals(List.of(), slots(t));
		settings().setEnabled(true);
		assertEquals(List.of(0, 3), slots(t));
	}

	@Test
	void aResizeKeepsTheSameColourTarget() {
		Menu m = same("red", "red", "orange");
		assertEquals(List.of("2:-1"), labels(open(m, SAME, m)));
		m.set(0, "orange", 1).set(1, "orange", 1);
		assertEquals(List.of("0:-1", "1:-1", "2:-1"), labels(open(m, SAME, m)), "the same menu: not another terminal");
	}

	@Test
	void anotherMenuPicksItsOwnSameColourTarget() {
		Menu first = same("red", "red", "orange"), second = same("orange", "orange", "orange");
		open(first, SAME, first).marks();
		assertEquals(List.of(), labels(open(second, SAME, second)));
	}

	@Test
	void aPaneOnTheCursorDoesNotMoveTheSameColourTarget() {
		Menu m = same("yellow", "orange", "red", "black");
		OpenTerminal t = open(m, SAME, m);
		assertEquals(List.of("0:-1", "2:1"), labels(t));
		m.set(2, "yellow", 1);
		assertEquals(List.of("0:-1", "2:-1"), labels(t));
		m.carrying = true;
		m.set(1, null, 0);
		m.set(3, "yellow", 1);
		assertEquals(List.of("0:-1", "2:-1"), labels(t), "the filler's slot isn't part of the puzzle");
		m.carrying = false;
		m.set(1, "orange", 1);
		m.set(3, "black", 1);
		assertEquals(List.of("0:-1", "2:-1"), labels(t));
	}

	@Test
	void puttingTheItemDownReadsAgainEvenIfNoSlotChanged() {
		Menu m = same("red", "red", "orange");
		OpenTerminal t = open(m, SAME, m);
		t.marks();
		m.carrying = true;
		t.marks();
		int reads = m.reads;
		m.carrying = false;
		t.marks();
		assertTrue(m.reads > reads);
	}
}
