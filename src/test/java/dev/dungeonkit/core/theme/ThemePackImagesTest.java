package dev.dungeonkit.core.theme;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import java.util.Map;
import java.util.Set;
import org.junit.jupiter.api.Test;

/** {@code pack.png} and a pack's sigils: the registry knows which can be used, and each that can't is a problem on its pack. */
class ThemePackImagesTest {
	private static final String EMBER = "{\"name\": \"Ember\", \"icons\": \"pack\"}";

	private static ThemeRegistry read(String file, String json, Map<String, byte[]> images) {
		return ThemePacks.read(List.of(new ThemePacks.Source(file, json, null, images)));
	}

	@Test
	void aGoodIconAndSigilsAreKept() {
		ThemeRegistry r = read("Ember", EMBER, Map.of("pack.png", Png.of(64, 64), "textures/sigils/key.png", Png.of(16, 16)));
		assertTrue(r.hasIcon("ember"));
		assertEquals(Set.of("pack.png", "textures/sigils/key.png"), r.images("ember"));
		assertEquals(List.of(), r.problems("ember"));
	}

	@Test
	void aBadPictureIsAProblemAndTheRestOfThePackStays() {
		ThemeRegistry r = read("Ember", EMBER, Map.of("pack.png", Png.of(300, 200), "textures/sigils/key.png", Png.of(8, 8),
				"textures/sigils/door.png", Png.of(16, 16)));
		assertFalse(r.hasIcon("ember"));
		assertEquals(Set.of("textures/sigils/door.png"), r.images("ember"));
		assertEquals(List.of(new ThemeProblem("ember", "pack.png", "is 300x200 px, not square; the pack has no icon"),
				new ThemeProblem("ember", "textures/sigils/key.png", "is 8x8 px, not 16x16; the built-in sigil is drawn")),
				r.problems("ember"));
		assertTrue(r.find("ember").isPresent(), "a picture never leaves a pack out");
	}

	@Test
	void aPictureThatCouldntBeReadIsAProblem() {
		java.util.HashMap<String, byte[]> images = new java.util.HashMap<>();
		images.put("pack.png", null);
		ThemeRegistry r = read("Ember", EMBER, images);
		assertEquals(List.of(new ThemeProblem("ember", "pack.png", "can't be read")), r.problems("ember"));
	}

	@Test
	void builtInsAndLeftOutPacksHaveNoPictures() {
		ThemeRegistry r = read("Broken", "{", Map.of("pack.png", Png.of(16, 16)));
		assertTrue(r.images().isEmpty());
		assertFalse(r.hasIcon("cryptlight"));
		assertFalse(ThemeRegistry.BUILT_IN.hasIcon("cryptlight"));
	}

	@Test
	void theSecondPackWithAnIdDoesntLendItsPicturesToTheFirst() {
		ThemeRegistry r = ThemePacks.read(List.of(new ThemePacks.Source("Ember", EMBER),
				new ThemePacks.Source("Ember.zip", EMBER, null, Map.of("pack.png", Png.of(16, 16)))));
		assertFalse(r.hasIcon("ember"));
	}

	@Test
	void checkingDefaultsKeepsThePictures() {
		ThemeRegistry r = read("Ember", EMBER, Map.of("pack.png", Png.of(16, 16)))
				.withCheckedDefaults(t -> new ThemeRegistry.CheckedDefaults(t.defaults(), List.of()));
		assertTrue(r.hasIcon("ember"));
	}
}
