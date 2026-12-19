package dev.dungeonkit.ui;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import dev.dungeonkit.ui.hud.ButtonBar;
import dev.dungeonkit.ui.hud.EditorChrome;
import java.util.List;
import java.util.function.ToIntFunction;
import org.junit.jupiter.api.Test;

/** When panels measure text: not before they are laid out, and again when the font changes. */
class PanelMeasureTest {
	private int perLetter = 6;
	private int measured;
	private final ToIntFunction<String> font = s -> {
		measured++;
		return s.length() * perLetter;
	};

	private void font(int perLetter) {
		this.perLetter = perLetter;
		FontVersion.changed();
	}

	private static void fill(Panel p) {
		p.header("Party", "5/5", Theme.TEXT_SECONDARY).clearRows();
		p.hero("12", "left").reserve("12/14");
		p.row("jeb_", "Mage 42").note("x2", Theme.DANGER).reserve("Berserk 50").column("col", Theme.TEXT_SECONDARY);
		p.reserve("Somebody", "x99", "Berserk 50");
		p.reserveDotted("Somebody else", "x99", "Berserk 50");
	}

	@Test
	void fillingAPanelMeasuresNothing() {
		fill(new Panel(font));
		assertEquals(0, measured, "there may be no font yet");
	}

	@Test
	void aNewFontIsMeasuredWithoutNewContent() {
		for (int letters : new int[] {9, 4}) { // wider, then narrower: it may shrink again
			Panel p = new Panel(font);
			font(6);
			fill(p);
			p.layout();
			font(letters);
			Panel fresh = new Panel(font);
			fill(fresh);
			assertEquals(fresh.layout().width(), p.layout().width(), letters + " px, room kept for longer texts included");
			assertEquals(fresh.rowAt(0).valueWidth(), p.rowAt(0).valueWidth());
			assertEquals(fresh.statusWidth(), p.statusWidth());
		}
	}

	@Test
	void theSameFontIsMeasuredOnce() {
		Panel p = new Panel(font);
		fill(p);
		p.layout();
		int once = measured;
		for (int i = 0; i < 50; i++) p.layout();
		assertEquals(once, measured);
		fill(p);
		p.layout();
		assertEquals(once, measured, "also not when it is filled with the same texts again");
	}

	@Test
	void roomKeptGoesWithTheOldContent() {
		Panel p = new Panel(font);
		fill(p);
		int wide = p.layout().width();
		p.resetWidth();
		p.header("Party", null, 0).clearRows();
		p.row("a", "b");
		assertFalse(p.layout().width() >= wide);
	}

	/** Here the kept room alone decides the width. */
	@Test
	void roomKeptIsMeasuredForEveryFontAndAfterEveryReset() {
		Panel p = new Panel(font);
		p.row("a", "b");
		p.reserve("A long name", null, "value");
		int edges = p.layout().width() - (11 + 5) * 6;
		font(9);
		assertEquals(edges + (11 + 5) * 9, p.layout().width());
		p.resetWidth();
		p.reserve("A name", null, "value");
		assertEquals(edges + (6 + 5) * 9, p.layout().width());
	}

	@Test
	void buttonsFollowTheFontToo() {
		ButtonBar bar = new ButtonBar(List.of("Done"));
		bar.layout(font, 100, 50);
		int before = bar.slab().w();
		font(9);
		bar.layout(font, 100, 50);
		assertEquals(before + 4 * 3, bar.slab().w());
	}

	@Test
	void soDoesTheEditorsHeader() {
		EditorChrome chrome = new EditorChrome(UiPrefs.fixed(true, false), font);
		chrome.layout(1920, 1080);
		int before = chrome.header().w();
		font(9);
		chrome.layout(1920, 1080);
		assertTrue(chrome.header().w() > before);
	}
}
