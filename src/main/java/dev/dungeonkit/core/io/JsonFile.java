package dev.dungeonkit.core.io;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParseException;
import com.google.gson.JsonParser;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.AtomicMoveNotSupportedException;
import java.nio.file.FileSystemLoopException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.Locale;
import java.util.Optional;

/**
 * One JSON object on disk, the way every DungeonKit file is kept (config, split bests):
 * <ul>
 * <li>a missing or blank file reads as empty, quietly;</li>
 * <li>a leading byte-order mark (Windows Notepad) is ignored;</li>
 * <li>a broken file reads as empty, is copied to {@code <name>.bak} and reported, so nothing is silently thrown away;</li>
 * <li>if that copy fails, writes are refused for the rest of the session, so the next save can't overwrite the only
 * copy of the player's settings with defaults;</li>
 * <li>a symbolic link (a config shared between instances) is written through, never replaced;</li>
 * <li>writes go to {@code <name>.tmp} first, then an atomic move, so a crash mid-write never leaves half a file.</li>
 * </ul>
 * Problems are reported, never thrown.
 */
public final class JsonFile {
	/** Where problems go (the mc layer logs them). */
	public interface Reporter {
		void report(String message, Exception cause);
	}

	private static final Gson GSON = new GsonBuilder().setPrettyPrinting().disableHtmlEscaping().create();
	private static final char BOM = '\uFEFF';

	/** Links followed before they count as a loop (Linux allows 40). */
	private static final int MAX_LINKS = 40;

	private final Path file;
	private final String what;
	private final Reporter reporter;
	private boolean writeBlocked;

	/** {@code what} names the contents in reports, e.g. "Config" or "Split bests". */
	public JsonFile(Path file, String what, Reporter reporter) {
		this.file = file;
		this.what = what;
		this.reporter = reporter;
	}

	public Path file() {
		return file;
	}

	public Path backupFile() {
		return file.resolveSibling(file.getFileName() + ".bak");
	}

	/** False after a broken file could not be backed up: {@link #write} then refuses to overwrite it. */
	public boolean writable() {
		return !writeBlocked;
	}

	/** The file's top-level object; empty when the file is missing, blank or broken (see the class comment). */
	public Optional<JsonObject> read() {
		if (!Files.exists(file)) return Optional.empty();
		try {
			String text = Files.readString(file, StandardCharsets.UTF_8);
			if (!text.isEmpty() && text.charAt(0) == BOM) text = text.substring(1);
			if (text.isBlank()) return Optional.empty();
			JsonElement root = JsonParser.parseString(text);
			if (!root.isJsonObject()) throw new JsonParseException("Top level is not an object");
			return Optional.of(root.getAsJsonObject());
		} catch (IOException | JsonParseException | IllegalStateException e) {
			try {
				Files.copy(file, backupFile(), StandardCopyOption.REPLACE_EXISTING);
				reporter.report(what + " file unreadable, using defaults; old file kept as " + backupFile().getFileName(), e);
			} catch (IOException copyFailed) {
				e.addSuppressed(copyFailed);
				writeBlocked = true;
				reporter.report(what + " file unreadable and could not be backed up, using defaults; changes this "
						+ "session won't be saved so " + file.getFileName() + " isn't overwritten", e);
			}
			return Optional.empty();
		}
	}

	/** Writes {@code root} as pretty JSON. Returns true on success. */
	public boolean write(JsonElement root) {
		if (writeBlocked) return false;
		Path tmp = null;
		try {
			Path target = target();
			tmp = target.resolveSibling(target.getFileName() + ".tmp");
			Path dir = target.toAbsolutePath().getParent();
			if (dir != null) Files.createDirectories(dir);
			Files.writeString(tmp, GSON.toJson(root) + "\n", StandardCharsets.UTF_8);
			try {
				Files.move(tmp, target, StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING);
			} catch (AtomicMoveNotSupportedException e) {
				Files.move(tmp, target, StandardCopyOption.REPLACE_EXISTING);
			}
			return true;
		} catch (IOException e) {
			reporter.report("Could not save " + what.toLowerCase(Locale.ROOT) + " to " + file, e);
			try {
				if (tmp != null) Files.deleteIfExists(tmp);
			} catch (IOException ignored) {
				// best effort
			}
			return false;
		}
	}

	/** The file to write: {@link #file}, or what it finally links to (which may not exist yet). */
	private Path target() throws IOException {
		Path p = file;
		for (int links = 0; Files.isSymbolicLink(p); links++) {
			if (links == MAX_LINKS) throw new FileSystemLoopException(file.toString());
			p = p.resolveSibling(Files.readSymbolicLink(p));
		}
		return p;
	}
}
