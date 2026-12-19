package dev.dungeonkit.core.capture;

import static org.junit.jupiter.api.Assertions.*;

import org.junit.jupiter.api.Test;

class ActionBarShapeTest {
	static void same(String a, String b) {
		assertEquals(ActionBarShape.of(a), ActionBarShape.of(b));
	}

	static void different(String a, String b) {
		assertNotEquals(ActionBarShape.of(a), ActionBarShape.of(b));
	}

	@Test
	void otherDigitsAreTheSameShape() {
		same("3/7 Secrets", "4/9 Secrets");
	}

	@Test
	void aNumberIsOneNumberHoweverLong() {
		same("999/1,500❤", "12,345/1,234,567❤");
		same("Mana 0.5s", "Mana 12s");
	}

	@Test
	void punctuationAfterANumberStays() {
		different("Wave 3.", "Wave 3");
		different("3, 4", "3 4");
	}

	@Test
	void otherWordsOrPartsAreAnotherShape() {
		different("3/7 Secrets", "3/7 Crypts");
		different("100/100❤", "100/100❤     3/7 Secrets");
		different("Secrets", "3 Secrets");
	}
}
