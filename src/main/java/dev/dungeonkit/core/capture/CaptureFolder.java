package dev.dungeonkit.core.capture;

import dev.dungeonkit.core.io.JsonFile;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.FileAlreadyExistsException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/** Writes each {@link Capture} to a new folder under one root, and single files to a shared one. Problems are reported, never thrown. */
public final class CaptureFolder {
	private final Path root;
	private final JsonFile.Reporter reporter;

	public CaptureFolder(Path root, JsonFile.Reporter reporter) {
		this.root = root;
		this.reporter = reporter;
	}

	/** The folder written, or empty when something failed (files written before that stay). */
	public Optional<Path> write(Capture capture) {
		try {
			Files.createDirectories(root);
			Path folder = newFolder(capture.folder());
			for (Map.Entry<String, List<String>> file : capture.files().entrySet()) {
				Files.write(folder.resolve(file.getKey()), text(file.getValue()));
			}
			return Optional.of(folder);
		} catch (IOException e) {
			reporter.report("Could not save the capture to " + root, e);
			return Optional.empty();
		}
	}

	/** Adds {@code <stem>_<n>.txt} to a folder that may exist already. The file written, or empty when something failed. */
	public Optional<Path> add(String folder, String stem, List<String> lines) {
		try {
			Path in = Files.createDirectories(root.resolve(folder));
			for (int n = 1; ; n++) {
				try {
					return Optional.of(Files.write(in.resolve(stem + "_" + n + ".txt"), text(lines), StandardOpenOption.CREATE_NEW,
							StandardOpenOption.WRITE));
				} catch (FileAlreadyExistsException e) {
					// try the next number
				}
			}
		} catch (IOException e) {
			reporter.report("Could not save the capture to " + root.resolve(folder), e);
			return Optional.empty();
		}
	}

	private static byte[] text(List<String> lines) {
		// Not writeString: it refuses half an emoji, which a sidebar line cut at a fixed length can hold.
		return (String.join("\n", lines) + "\n").getBytes(StandardCharsets.UTF_8);
	}

	/** Two captures can start in the same minute: the second gets "-2". */
	private Path newFolder(String name) throws IOException {
		for (int n = 1; ; n++) {
			try {
				return Files.createDirectory(root.resolve(n == 1 ? name : name + "-" + n));
			} catch (FileAlreadyExistsException e) {
				// try the next number
			}
		}
	}
}
