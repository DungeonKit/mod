package dev.dungeonkit.ui;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import dev.dungeonkit.ui.config.SearchField;
import org.junit.jupiter.api.Test;

/** The config screen's search box: insert at the cursor, word moves and deletes, paste, limits. */
class SearchFieldTest {
	private static SearchField typed(String s) {
		SearchField f = new SearchField(32);
		s.codePoints().forEach(f::type);
		return f;
	}

	@Test
	void typingInsertsAtTheCursor() {
		SearchField f = typed("rn");
		assertTrue(f.left(false));
		assertTrue(f.type('u'));
		assertEquals("run", f.text());
		assertEquals(2, f.cursor());
	}

	@Test
	void homeEndAndCharacterMovesStopAtTheEnds() {
		SearchField f = typed("ab");
		assertFalse(f.right(false), "already at the end");
		assertFalse(f.end());
		assertTrue(f.home());
		assertEquals(0, f.cursor());
		assertFalse(f.left(false));
		assertFalse(f.home());
		assertTrue(f.right(false));
		assertEquals(1, f.cursor());
	}

	@Test
	void wordMovesSkipSpacesThenAWord() {
		SearchField f = typed("run  time best");
		assertTrue(f.left(true));
		assertEquals(10, f.cursor(), "start of best");
		assertTrue(f.left(true));
		assertEquals(5, f.cursor(), "start of time, over two spaces");
		f.home();
		assertTrue(f.right(true));
		assertEquals(3, f.cursor(), "end of run");
		assertTrue(f.right(true));
		assertEquals(9, f.cursor(), "end of time");
	}

	@Test
	void backspaceAndDeleteWorkOnBothSidesOfTheCursor() {
		SearchField f = typed("run time");
		f.left(true);
		assertTrue(f.backspace(false));
		assertEquals("runtime", f.text());
		assertEquals(3, f.cursor());
		assertTrue(f.delete(false));
		assertEquals("runime", f.text());
		assertTrue(f.delete(true));
		assertEquals("run", f.text());
		assertFalse(f.delete(false), "nothing after the cursor");
		f.home();
		assertFalse(f.backspace(true), "nothing before the cursor");
	}

	@Test
	void deletingTheFirstWordNeverLeavesALeadingSpace() {
		SearchField f = typed("run time");
		f.left(true);
		f.left(false); // just after "run"
		assertTrue(f.backspace(true));
		assertEquals("time", f.text());
		assertEquals(0, f.cursor());
	}

	@Test
	void surrogatePairsMoveAndDeleteAsOneCharacter() {
		SearchField f = typed("a😀b");
		f.left(false);
		assertTrue(f.left(false));
		assertEquals(1, f.cursor(), "jumped the whole pair");
		assertTrue(f.delete(false));
		assertEquals("ab", f.text());
		f.end();
		f.type(0x1F600);
		assertTrue(f.backspace(false));
		assertEquals("ab", f.text());
	}

	@Test
	void typingRejectsControlsLeadingSpaceAndOverflow() {
		SearchField f = new SearchField(3);
		assertFalse(f.type('\n'));
		assertFalse(f.type(' '));
		assertFalse(f.type(-1));
		assertTrue(f.type('a'));
		f.home();
		assertFalse(f.type(' '), "a space at the very start is still a leading space");
		f.end();
		assertTrue(f.type('b'));
		assertTrue(f.type('c'));
		assertFalse(f.type('d'));
		assertFalse(new SearchField(1).type(0x1F600), "a pair needs two units");
	}

	@Test
	void pasteCleansLineBreaksAndCutsToFit() {
		SearchField f = new SearchField(12);
		assertTrue(f.paste("  run\n\ttime  "));
		assertEquals("run time", f.text());
		assertEquals(8, f.cursor());
		assertTrue(f.paste("abcdefgh"));
		assertEquals("run timeabcd", f.text(), "cut to the 12 that fit");
		assertFalse(f.paste("x"), "full");
		assertFalse(f.paste(""));
		assertFalse(f.paste(null));
		assertFalse(f.paste(" \n "), "only whitespace");
	}

	@Test
	void pasteNeverSplitsASurrogatePair() {
		SearchField f = new SearchField(4);
		f.type('a');
		f.type('b');
		f.type('c');
		assertFalse(f.paste("😀"), "one unit of room: the pair doesn't fit");
		assertEquals("abc", f.text());
	}

	@Test
	void pasteInTheMiddleKeepsTheGap() {
		SearchField f = typed("runtime");
		f.home();
		f.right(false);
		f.right(false);
		f.right(false);
		assertTrue(f.paste("best "));
		assertEquals("runbest time", f.text());
	}

	@Test
	void versionMovesOnlyOnChange() {
		SearchField f = new SearchField(8);
		int v = f.version();
		f.left(false);
		f.backspace(false);
		f.clear();
		assertEquals(v, f.version());
		f.type('a');
		assertTrue(f.version() > v);
		v = f.version();
		f.home();
		assertTrue(f.version() > v);
		assertTrue(f.clear());
		assertTrue(f.isEmpty());
		assertEquals(0, f.cursor());
	}
}
