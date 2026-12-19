package dev.dungeonkit.core.capture;

import java.util.List;
import java.util.Map;

/** A finished capture, ready to write: the folder's name, and each file's name and lines. Holds no player names. */
public record Capture(String folder, Map<String, List<String>> files) {}
