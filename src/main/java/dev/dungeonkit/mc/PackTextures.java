package dev.dungeonkit.mc;

import com.mojang.blaze3d.platform.NativeImage;
import dev.dungeonkit.DungeonKit;
import dev.dungeonkit.core.theme.ThemePacks;
import dev.dungeonkit.core.theme.ThemeRegistry;
import dev.dungeonkit.ui.Sigil;
import dev.dungeonkit.ui.draw.UiDraw;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.resources.Identifier;

/**
 * The pictures of theme packs as textures (docs/DESIGN.md "The pack on disk"): {@code pack.png} for the picker and the sigils of a pack
 * with {@code "icons": "pack"}. {@link ThemePackFolder} offers the bytes that passed {@code core.theme.PackImage}; each becomes a
 * texture the first time it is drawn (on the render thread, where textures may be made), and a reload frees them all. A picture the
 * game can't decode after all is logged once and drawn as if it weren't there.
 */
public final class PackTextures {
	private PackTextures() {}

	/** What {@link UiDraw} asks for a pack's sigil. */
	static final UiDraw.PackSigils SIGILS = PackTextures::sigil;

	/** By pack id, then path in the pack. */
	private static Map<String, Map<String, byte[]>> offered = Map.of();
	/** By "id/path"; {@code null} values mark a picture that couldn't be made. */
	private static final Map<String, Identifier> made = new HashMap<>();
	private static final List<Identifier> toFree = new ArrayList<>();
	private static int generation;

	/** The pictures of the packs in {@code registry} that it says can be used; what was made from the last ones is freed. */
	public static synchronized void offer(ThemeRegistry registry, Map<String, Map<String, byte[]>> pictures) {
		Map<String, Map<String, byte[]>> keep = new LinkedHashMap<>();
		registry.images().forEach((id, paths) -> {
			Map<String, byte[]> bytes = pictures.getOrDefault(id, Map.of());
			Map<String, byte[]> mine = new HashMap<>();
			for (String p : paths) {
				if (bytes.get(p) != null) mine.put(p, bytes.get(p));
			}
			if (!mine.isEmpty()) keep.put(id, mine);
		});
		offered = keep;
		made.values().stream().filter(java.util.Objects::nonNull).forEach(toFree::add);
		made.clear();
		generation++;
	}

	/** Pack {@code id}'s {@code pack.png}, or {@code null}. Render thread only. */
	public static Identifier icon(String id) {
		return get(id, ThemePacks.PACK_PNG);
	}

	/** Pack {@code id}'s own picture of {@code sigil}, or {@code null} for the built-in. Render thread only. */
	public static Identifier sigil(String id, Sigil sigil) {
		return get(id, ThemePacks.SIGILS + sigil.name().toLowerCase(Locale.ROOT) + ".png");
	}

	private static synchronized Identifier get(String id, String path) {
		if (!toFree.isEmpty()) free();
		Map<String, byte[]> pack = offered.get(id);
		if (pack == null) return null;
		String key = id + "/" + path;
		if (made.containsKey(key)) return made.get(key);
		byte[] bytes = pack.get(path);
		Identifier made = bytes == null ? null : make(id, path, bytes);
		PackTextures.made.put(key, made);
		return made;
	}

	private static Identifier make(String id, String path, byte[] bytes) {
		Identifier name = Identifier.fromNamespaceAndPath(DungeonKit.MOD_ID,
				"theme_pack/" + generation + "/" + id + "/" + path.toLowerCase(Locale.ROOT));
		try {
			NativeImage image = NativeImage.read(bytes);
			Minecraft.getInstance().getTextureManager().register(name, new DynamicTexture(name::toString, image));
			return name;
		} catch (Exception e) {
			DungeonKit.LOG.warn("Theme pack {}: {} can't be shown ({})", id, path, e.getMessage());
			return null;
		}
	}

	private static void free() {
		for (Identifier i : toFree) Minecraft.getInstance().getTextureManager().release(i);
		toFree.clear();
	}
}
