package dev.dungeonkit.core.event;

import static org.junit.jupiter.api.Assertions.*;

import org.junit.jupiter.api.Test;

class ChatLineEventTest {
	@Test
	void featuresReadTheCleanTextAndCapturesTheRawOne() {
		ChatLineEvent e = ChatLineEvent.of(" §aBlood §cdoor ");
		assertEquals("Blood door", e.plain());
		assertEquals(" §aBlood §cdoor ", e.raw());
	}
}
