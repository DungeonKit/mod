package dev.dungeonkit.core;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.List;

/** Loads a fixture from {@code src/test/resources/samples}, dropping {@code #} comment lines. */
public final class Samples {
	private Samples() {}

	public static List<String> lines(String name) {
		try (InputStream in = Samples.class.getResourceAsStream("/samples/" + name)) {
			if (in == null) throw new IllegalArgumentException("missing sample " + name);
			return parse(new String(in.readAllBytes(), StandardCharsets.UTF_8));
		} catch (IOException e) {
			throw new RuntimeException(e);
		}
	}

	/** The lines of a fixture's text, without its comments. */
	public static List<String> parse(String text) {
		return text.lines().filter(l -> !l.startsWith("# ")).toList();
	}
}
