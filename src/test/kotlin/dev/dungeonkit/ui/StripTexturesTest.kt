package dev.dungeonkit.ui

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNotNull
import org.junit.jupiter.api.Test
import java.awt.image.BufferedImage
import javax.imageio.ImageIO

/**
 * The dot strip of a dotted rule (`tools/strips.py`), blitted instead of a fill per dot. Orbit's star layers: [StarfieldTest].
 */
class StripTexturesTest {
	private fun image(path: String): BufferedImage {
		val stream = javaClass.getResourceAsStream("/assets/dungeonkit/$path")
		assertNotNull(stream, path)
		return stream!!.use { ImageIO.read(it) } // not null: asserted just above
	}

	@Test
	fun theDotStripIsAWhitePixelOnAClearOneOff() {
		val img = image("textures/gui/dots.png")
		assertEquals(512, img.width)
		assertEquals(1, img.height)
		for (x in 0 until img.width) {
			val argb = img.getRGB(x, 0)
			if (x % 2 == 0) assertEquals(-1, argb, "x $x on, white") else assertEquals(0, argb ushr 24, "x $x off, clear")
		}
	}
}
