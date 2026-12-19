package dev.dungeonkit.ui;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import dev.dungeonkit.core.config.Category;
import java.awt.image.BufferedImage;
import java.io.IOException;
import java.io.InputStream;
import java.util.HashSet;
import java.util.Set;
import javax.imageio.ImageIO;
import org.junit.jupiter.api.Test;

/** The exported pictures belong to the sigils and to the colours of today: {@code python3 tools/sigils.py}. */
class SigilTest {
	private static BufferedImage read(Sigil s, Sigil.Tone tone) throws IOException {
		String path = "/assets/dungeonkit/" + s.texture(tone);
		try (InputStream in = SigilTest.class.getResourceAsStream(path)) {
			assertNotNull(in, path);
			return ImageIO.read(in);
		}
	}

	/** The four tones tools/sigils.py makes of a flame's two colours. */
	/** Two tones: the body in the tone's colour and the dark outline, nothing lit or shaded; and the clear pixels. */
	private static Set<Integer> tones(int body) {
		return Set.of(0, 0xFF000000 | Theme.rgb(Theme.SHADE), body);
	}

	@Test
	void everySigilHasItsPictureInEveryToneItClaims() throws IOException {
		for (Sigil s : Sigil.values()) {
			for (Sigil.Tone tone : Sigil.Tone.values()) {
				if (!s.has(tone)) continue;
				BufferedImage img = read(s, tone);
				assertEquals(Theme.SIGIL, img.getWidth(), s.name());
				assertEquals(Theme.SIGIL, img.getHeight(), s.name());
				Set<Integer> used = new HashSet<>();
				for (int x = 0; x < Theme.SIGIL; x++) {
					for (int y = 0; y < Theme.SIGIL; y++) used.add(img.getRGB(x, y));
				}
				assertTrue(tones(tone.colour()).containsAll(used),
						s + " " + tone + " has colours the theme no longer has: run tools/sigils.py");
				assertEquals(3, used.size(), s + " " + tone + " is its body and outline, both used");
			}
		}
	}

	/** Orbit's set: every sigil there too, in Orbit's text colours over its own shade, never Cryptlight's bone. */
	@Test
	void orbitHasEverySigilInItsOwnColours() throws IOException {
		java.util.Map<Integer, Integer> orbit = java.util.Map.of(Theme.TEXT_PRIMARY, Theme.ORBIT_PRIMARY, Theme.TEXT_SECONDARY,
				Theme.ORBIT_SECONDARY, Theme.TEXT_MUTED, Theme.ORBIT_MUTED);
		var icons = dev.dungeonkit.core.theme.ThemeSpec.Icons.ORBIT;
		for (Sigil s : Sigil.values()) {
			for (Sigil.Tone tone : Sigil.Tone.values()) {
				if (!s.has(tone)) continue;
				String path = "/assets/dungeonkit/" + s.texture(tone, icons);
				assertTrue(path.contains("/orbit/"), path);
				BufferedImage img;
				try (InputStream in = SigilTest.class.getResourceAsStream(path)) {
					assertNotNull(in, path);
					img = ImageIO.read(in);
				}
				int body = orbit.getOrDefault(tone.colour(), tone.colour());
				Set<Integer> used = new HashSet<>();
				for (int x = 0; x < Theme.SIGIL; x++) {
					for (int y = 0; y < Theme.SIGIL; y++) used.add(img.getRGB(x, y));
				}
				assertEquals(Set.of(0, 0xFF000000 | Theme.rgb(Theme.ORBIT_SHADE), body), used,
						s + " " + tone + " in Orbit: run tools/sigils.py");
			}
		}
		assertNotEquals(Sigil.RUN_INFO.texture(Sigil.Tone.BASE), Sigil.RUN_INFO.texture(Sigil.Tone.BASE, icons));
		assertEquals(Sigil.KEY.texture(Sigil.Tone.BASE), Sigil.KEY.texture(Sigil.Tone.BASE,
				dev.dungeonkit.core.theme.ThemeSpec.Icons.SIGILS));
	}

	@Test
	void theToneFollowsTheColourInBothPalettes() {
		assertEquals(Sigil.Tone.BASE, Sigil.Tone.of(Theme.ACCENT));
		assertEquals(Sigil.Tone.GOLD, Sigil.Tone.of(Theme.TIER_S_PLUS));
		assertEquals(Sigil.Tone.PRIMARY, Sigil.Tone.of(Theme.TIER_S));
		assertEquals(Sigil.Tone.DANGER, Sigil.Tone.of(Theme.DANGER));
		assertEquals(Sigil.Tone.WARNING, Sigil.Tone.of(Theme.WARNING));
		assertEquals(Sigil.Tone.SUCCESS, Sigil.Tone.of(Theme.success(false)));
		assertEquals(Sigil.Tone.INFO, Sigil.Tone.of(Theme.success(true)));
		assertEquals(Sigil.Tone.MUTED, Sigil.Tone.of(Theme.TEXT_MUTED), "what is off");
		assertEquals(Sigil.Tone.BASE, Sigil.Tone.of(0xFF123456), "any other colour: the base tone");
	}

	@Test
	void aToneASigilLacksFallsBackToTheBase() {
		assertTrue(Sigil.KEY.has(Sigil.Tone.DANGER));
		assertEquals("textures/gui/sigil/key_danger.png", Sigil.KEY.texture(Sigil.Tone.DANGER));
		assertEquals(Sigil.PARTY.texture(Sigil.Tone.BASE), Sigil.PARTY.texture(Sigil.Tone.DANGER));
	}

	@Test
	void everySigilCanBeOff() {
		for (Sigil s : Sigil.values()) assertTrue(s.has(Sigil.Tone.MUTED), s.name());
	}

	@Test
	void everyCategoryHasItsOwnSigil() {
		Set<Sigil> seen = new HashSet<>();
		for (Category c : Category.values()) assertTrue(seen.add(Sigil.of(c)), c.name());
		assertEquals(Sigil.RUN_INFO, Sigil.of(Category.RUN_INFO));
		assertEquals(Sigil.ALERTS, Sigil.of(Category.ALERTS));
	}

	@Test
	void noTwoSigilsLookAlike() throws IOException {
		Set<String> shapes = new HashSet<>();
		for (Sigil s : Sigil.values()) {
			StringBuilder shape = new StringBuilder();
			BufferedImage img = read(s, Sigil.Tone.BASE);
			for (int i = 0; i < Theme.SIGIL * Theme.SIGIL; i++) shape.append(img.getRGB(i % Theme.SIGIL, i / Theme.SIGIL));
			assertTrue(shapes.add(shape.toString()), s.name());
		}
	}
}
