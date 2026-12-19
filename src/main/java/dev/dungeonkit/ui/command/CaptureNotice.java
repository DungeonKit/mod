package dev.dungeonkit.ui.command;

import dev.dungeonkit.core.capture.CaptureRecorder.Saved;
import dev.dungeonkit.ui.Sigil;
import dev.dungeonkit.ui.Theme;
import dev.dungeonkit.ui.Toasts;
import java.nio.file.Path;
import java.util.Optional;
import java.util.function.Consumer;

/** Says where a capture went: in chat with a link that opens the folder, and as a toast when it ended by itself. */
public final class CaptureNotice {
	/** What a player sees of the path; the rest depends on the launcher. */
	private static final String SHOWN_ROOT = "config/dungeonkit/captures/";

	private CaptureNotice() {}

	static Reply reply(Saved saved) {
		if (saved.folder().isEmpty()) {
			return Reply.error(ChatLine.of("Capture could not be saved, the game log says why"));
		}
		Path folder = saved.folder().get();
		return savedTo("Capture saved to ", folder.getFileName().toString(), folder);
	}

	/** @param file what {@code /dk capture here} wrote, or empty */
	static Reply room(Optional<Path> file) {
		if (file.isEmpty()) return Reply.error(ChatLine.of("Room could not be saved, the game log says why"));
		Path folder = file.get().getParent();
		return savedTo("Room saved to ", folder.getFileName() + "/" + file.get().getFileName(), folder);
	}

	private static Reply savedTo(String message, String shown, Path folder) {
		ChatLine line = ChatLine.of(message);
		int link = line.size();
		return Reply.confirm(line.text(SHOWN_ROOT + shown, Theme.ACCENT)
				.text(" · open folder", Theme.TEXT_MUTED).opens(link, folder));
	}

	/** For a capture that ended by itself. The toast names only the folder: the whole path would cover the screen's top. */
	public static void show(Saved saved, Toasts toasts, Consumer<Reply> chat, long nowMs) {
		if (saved.folder().isEmpty()) {
			toasts.push(Sigil.ALERTS, "Capture not saved", "See the game log", Theme.WARNING, nowMs);
			return;
		}
		toasts.push(Sigil.MARK, "Capture saved", saved.folder().get().getFileName().toString(), Theme.ACCENT, nowMs);
		chat.accept(reply(saved));
	}
}
