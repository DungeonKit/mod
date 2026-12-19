package dev.dungeonkit.ui.command;

import static org.junit.jupiter.api.Assertions.*;

import dev.dungeonkit.core.capture.CaptureRecorder.Saved;
import dev.dungeonkit.core.hud.ToastSpots;
import dev.dungeonkit.ui.Sigil;
import dev.dungeonkit.ui.Theme;
import dev.dungeonkit.ui.Toasts;
import dev.dungeonkit.ui.UiPrefs;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.Test;

/** What the player sees when a capture ends by itself. */
class CaptureNoticeTest {
	static final Path FOLDER = Path.of("/game/config/dungeonkit/captures/2026-12-16-1605-F7-2");
	final Toasts toasts = new Toasts(UiPrefs.fixed(false, false));
	final List<Reply> chat = new ArrayList<>();

	@Test
	void theChatLineOpensTheFolderAndTypesNothing() {
		CaptureNotice.show(new Saved(Optional.of(FOLDER)), toasts, chat::add, 0);
		assertEquals("[DK] Capture saved to config/dungeonkit/captures/2026-12-16-1605-F7-2 · open folder",
				chat.getFirst().plain());
		assertFalse(chat.getFirst().collapses());
		List<ChatLine.Span> links = chat.getFirst().lines().getFirst().spans().stream().filter(s -> s.folder() != null).toList();
		assertEquals(2, links.size(), "the path and the hint");
		for (ChatLine.Span s : links) {
			assertEquals(FOLDER, s.folder());
			assertNull(s.command());
			assertEquals("Click to open the folder", s.hover().getFirst().text());
		}
	}

	/** At GUI scale 4 a 1080p screen is 480 px wide; the full path took 290 of them. */
	@Test
	void theToastStaysNarrow() {
		CaptureNotice.show(new Saved(Optional.of(FOLDER)), toasts, chat::add, 0);
		Toasts.Toast t = toasts.visible().getFirst();
		assertEquals("Capture saved", t.title());
		assertEquals(Sigil.MARK, t.sigil());
		assertEquals("2026-12-16-1605-F7-2", t.body());
		assertEquals(Theme.ACCENT, t.colour());
		toasts.place(new ToastSpots().begin(480, 270), 480, 270, s -> s.length() * 6);
		assertTrue(t.width() <= 480 / 3);
	}

	@Test
	void aFailureIsAWarningWithoutALink() {
		CaptureNotice.show(new Saved(Optional.empty()), toasts, chat::add, 0);
		assertEquals("Capture not saved", toasts.visible().getFirst().title());
		assertEquals(Theme.WARNING, toasts.visible().getFirst().colour());
		assertEquals(Sigil.ALERTS, toasts.visible().getFirst().sigil());
		assertTrue(chat.isEmpty());
		Reply r = CaptureNotice.reply(new Saved(Optional.empty()));
		assertEquals(Reply.Kind.ERROR, r.kind());
		assertEquals("[DK] Capture could not be saved, the game log says why", r.plain());
	}
}
