package dev.dungeonkit.ui;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.function.ToIntFunction;
import org.junit.jupiter.api.Test;

/** docs/DESIGN.md "Target card": the card's own form, measured. */
class TargetCardTest {
	private static final ToIntFunction<String> W = s -> s.length() * 6;

	private static TargetCard mob(String name, String number) {
		return new TargetCard(W).name(name, Theme.TEXT_PRIMARY).noFace().bar(0.4, Theme.INFO, number, Theme.TEXT_PRIMARY);
	}

	private static TargetCard teammate(String name, String number) {
		return new TargetCard(W).name(name, Theme.TEXT_PRIMARY).face(7, Sigil.PARTY).bar(0.4, Theme.INFO, number,
				Theme.TEXT_PRIMARY);
	}

	/** A mob's card has no picture (the eye was the same on every mob); its column starts at the padding. */
	@Test
	void aMobHasNoPicture() {
		for (Look look : java.util.List.of(Look.CRYPTLIGHT, Look.ORBIT, Look.VIGIL)) {
			TargetCard c = mob("Zombie Commander", "512k").layout(look);
			assertFalse(c.hasPicture(), look.name());
			assertEquals(TargetCard.PAD_X, c.textX(), look.name());
			assertEquals(TargetCard.PAD_X * 2 + 16 * 6, c.width(), look.name());
		}
		TargetCard back = teammate("Steve", "20").layout(Look.CRYPTLIGHT);
		assertTrue(back.hasPicture());
		mob("Bat", "3").layout(Look.CRYPTLIGHT);
		assertFalse(back.noFace().layout(Look.CRYPTLIGHT).hasPicture(), "a mob after a teammate loses the face");
	}

	@Test
	void aSlabLookHasTheFaceLeftAndTheColumnBesideIt() {
		TargetCard c = teammate("Zombie Commander", "512k").layout(Look.CRYPTLIGHT);
		assertTrue(c.hasPicture());
		assertEquals(TargetCard.PAD_X, c.pictureX());
		assertEquals(TargetCard.PAD_X + TargetCard.PICTURE + TargetCard.PICTURE_GAP, c.textX());
		assertEquals(c.textX() + 16 * 6 + TargetCard.PAD_X, c.width(), "the name is the widest");
		assertEquals(24, c.height(), "padding, a line and the bar");
		assertEquals(c.nameY() + TargetCard.TEXT_LINE, c.barY());
		assertEquals(c.height() - TargetCard.PAD_Y, c.barY() + TargetCard.BAR_HEIGHT, "the bar ends at the padding");
		int top = c.pictureY(), bottom = c.height() - c.pictureY() - TargetCard.PICTURE;
		assertTrue(Math.abs(top - bottom) <= 1, "the picture is in the middle: " + top + " " + bottom);
	}

	@Test
	void theBarRunsTheColumnAndTheNumberIsInItsMiddle() {
		TargetCard c = mob("Zombie Commander", "512k").layout(Look.CRYPTLIGHT);
		assertEquals(16 * 6, c.barWidth());
		int left = c.numberX() - c.textX(), right = c.barWidth() - left - 4 * 6;
		assertTrue(Math.abs(left - right) <= 1, left + " " + right);
		assertEquals(c.barY() + 1, c.numberY(), "a pixel above the digits");
	}

	@Test
	void aShortNameStillGetsAWholeBar() {
		TargetCard c = mob("Bat", "3").layout(Look.CRYPTLIGHT);
		assertEquals(TargetCard.MIN_BAR, c.barWidth());
		assertEquals(c.textX() + TargetCard.MIN_BAR + TargetCard.PAD_X, c.width());
	}

	@Test
	void aLongNumberKeepsRoomOnBothSides() {
		TargetCard c = mob("Bat", "1234567890123").layout(Look.CRYPTLIGHT);
		assertEquals(13 * 6 + 2 * TargetCard.NUMBER_ROOM, c.barWidth());
	}

	@Test
	void aLineStandsWhereTheBarWouldBe() {
		TargetCard c = new TargetCard(W).name("Steve", Theme.TEXT_PRIMARY).face(7, Sigil.PARTY)
				.line("Mage 42", Theme.CLASS_MAGE).layout(Look.CRYPTLIGHT);
		assertFalse(c.hasBar());
		assertEquals(0, c.barWidth());
		assertEquals("Mage 42", c.line());
		assertEquals(24, c.height(), "as tall as with a bar, so it doesn't jump");
		assertEquals(c.textX() + 7 * 6 + TargetCard.PAD_X, c.width());
		c.bar(1, Theme.INFO, "20", Theme.TEXT_PRIMARY);
		assertNull(c.line(), "a bar again replaces the line");
	}

	@Test
	void competitiveHasNoPictureAndThePlainPadding() {
		TargetCard c = mob("Zombie Commander", "512k").layout(Look.COMPETITIVE);
		assertFalse(c.hasPicture());
		assertEquals(PlainLayout.PAD_X, c.textX());
		assertEquals(PlainLayout.PAD_X * 2 + 16 * 6, c.width());
		assertEquals(PlainLayout.PAD_Y * 2 + TargetCard.TEXT_LINE + TargetCard.BAR_HEIGHT, c.height());
	}

	@Test
	void vigilIsCryptlightsLayout() {
		TargetCard a = mob("Zombie Commander", "512k").layout(Look.CRYPTLIGHT);
		int w = a.width(), h = a.height(), n = a.numberX();
		TargetCard b = mob("Zombie Commander", "512k").layout(Look.VIGIL);
		assertEquals(w, b.width());
		assertEquals(h, b.height());
		assertEquals(n, b.numberX());
	}

	@Test
	void aPanelWithACardTakesTheCardsSize() {
		TargetCard c = mob("Zombie Commander", "512k");
		Panel p = new Panel(W).card(c);
		p.header("Zombie Commander", null, Theme.TEXT_SECONDARY);
		p.row("Starred", "512k/1.2M");
		p.layout(Look.CRYPTLIGHT);
		assertEquals(c.width(), p.width());
		assertEquals(c.height(), p.height());
		assertEquals(c.height(), p.roomHeight());
	}
}
