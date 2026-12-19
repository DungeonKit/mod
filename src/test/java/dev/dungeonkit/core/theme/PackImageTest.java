package dev.dungeonkit.core.theme;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import java.util.Optional;
import org.junit.jupiter.api.Test;

/** A pack's pictures are checked by their PNG header before the game makes textures of them (docs/DESIGN.md "The pack on disk"). */
class PackImageTest {
	@Test
	void theSizeComesFromTheHeader() {
		assertArrayEquals(new int[] {64, 64}, PackImage.size(Png.of(64, 64)).orElseThrow());
		assertArrayEquals(new int[] {32, 16}, PackImage.size(Png.of(32, 16)).orElseThrow());
	}

	@Test
	void aSquareIconUpTo256PxIsUsed() {
		assertEquals(Optional.empty(), PackImage.checkIcon(Png.of(16, 16)));
		assertEquals(Optional.empty(), PackImage.checkIcon(Png.of(256, 256)));
	}

	@Test
	void anIconThatIsntSquareOrIsTooBigIsAProblem() {
		assertEquals("is 32x16 px, not square; the pack has no icon", PackImage.checkIcon(Png.of(32, 16)).orElseThrow());
		assertEquals("is 257 px a side, more than 256; the pack has no icon", PackImage.checkIcon(Png.of(257, 257)).orElseThrow());
	}

	@Test
	void somethingThatIsntAPngIsAProblemNotACrash() {
		assertEquals("isn't a PNG picture; it isn't used", PackImage.checkIcon("x".getBytes(StandardCharsets.UTF_8)).orElseThrow());
		assertEquals("isn't a PNG picture; it isn't used", PackImage.checkSigil(new byte[0]).orElseThrow());
		byte[] cut = Arrays.copyOf(Png.of(16, 16), 20);
		assertTrue(PackImage.checkSigil(cut).isPresent(), "a header cut short");
		assertEquals("can't be read", PackImage.checkIcon(null).orElseThrow());
	}

	@Test
	void aFileOver256KbIsAProblemWhateverItSays() {
		byte[] png = Png.of(16, 16);
		byte[] big = Arrays.copyOf(png, PackImage.MAX_BYTES + 1);
		assertEquals("is bigger than 256 KB; it isn't used", PackImage.checkIcon(big).orElseThrow());
	}

	@Test
	void aSigilIsExactly16Px() {
		assertEquals(Optional.empty(), PackImage.checkSigil(Png.of(16, 16)));
		assertEquals("is 32x32 px, not 16x16; the built-in sigil is drawn", PackImage.checkSigil(Png.of(32, 32)).orElseThrow());
	}
}
