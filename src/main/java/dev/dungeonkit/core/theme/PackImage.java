package dev.dungeonkit.core.theme;

import java.util.Optional;

/**
 * Checks a picture of a theme pack before the game turns it into a texture (docs/DESIGN.md "The pack on disk"): a PNG by its
 * signature and header, never decoded here. {@code pack.png} is square, at most {@link #MAX_ICON_SIDE} px a side; a sigil is
 * exactly {@link #SIGIL_SIDE} px. Both are at most {@link #MAX_BYTES}. A picture that fails is a problem on its pack, not a crash.
 */
public final class PackImage {
	private PackImage() {}

	public static final int MAX_ICON_SIDE = 256;
	public static final int SIGIL_SIDE = 16;
	public static final int MAX_BYTES = 256 * 1024;

	private static final byte[] SIGNATURE = {(byte) 0x89, 'P', 'N', 'G', '\r', '\n', 0x1A, '\n'};

	/** Width and height from a PNG's header, or empty when {@code bytes} isn't a PNG. */
	public static Optional<int[]> size(byte[] bytes) {
		if (bytes == null || bytes.length < 24) return Optional.empty();
		for (int i = 0; i < SIGNATURE.length; i++) {
			if (bytes[i] != SIGNATURE[i]) return Optional.empty();
		}
		if (bytes[12] != 'I' || bytes[13] != 'H' || bytes[14] != 'D' || bytes[15] != 'R') return Optional.empty();
		int w = int32(bytes, 16), h = int32(bytes, 20);
		if (w <= 0 || h <= 0) return Optional.empty();
		return Optional.of(new int[] {w, h});
	}

	/** What is wrong with {@code bytes} as the pack's icon, or empty when it can be used. */
	public static Optional<String> checkIcon(byte[] bytes) {
		Optional<String> common = common(bytes);
		if (common.isPresent()) return common;
		int[] s = size(bytes).orElseThrow();
		if (s[0] != s[1]) return Optional.of("is " + s[0] + "x" + s[1] + " px, not square; the pack has no icon");
		if (s[0] > MAX_ICON_SIDE) {
			return Optional.of("is " + s[0] + " px a side, more than " + MAX_ICON_SIDE + "; the pack has no icon");
		}
		return Optional.empty();
	}

	/** What is wrong with {@code bytes} as a sigil, or empty when it can be used. */
	public static Optional<String> checkSigil(byte[] bytes) {
		Optional<String> common = common(bytes);
		if (common.isPresent()) return common;
		int[] s = size(bytes).orElseThrow();
		if (s[0] != SIGIL_SIDE || s[1] != SIGIL_SIDE) {
			return Optional.of("is " + s[0] + "x" + s[1] + " px, not " + SIGIL_SIDE + "x" + SIGIL_SIDE + "; the built-in sigil is drawn");
		}
		return Optional.empty();
	}

	private static Optional<String> common(byte[] bytes) {
		if (bytes == null) return Optional.of("can't be read");
		if (bytes.length > MAX_BYTES) return Optional.of("is bigger than " + MAX_BYTES / 1024 + " KB; it isn't used");
		if (size(bytes).isEmpty()) return Optional.of("isn't a PNG picture; it isn't used");
		return Optional.empty();
	}

	private static int int32(byte[] b, int at) {
		return (b[at] & 0xFF) << 24 | (b[at + 1] & 0xFF) << 16 | (b[at + 2] & 0xFF) << 8 | b[at + 3] & 0xFF;
	}
}
