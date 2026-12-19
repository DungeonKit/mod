package dev.dungeonkit.mc;

import dev.dungeonkit.DungeonKit;
import dev.dungeonkit.core.config.Config;
import dev.dungeonkit.core.config.ThemeDefaults;
import dev.dungeonkit.core.theme.PackImage;
import dev.dungeonkit.core.theme.ThemePacks;
import dev.dungeonkit.core.theme.ThemeProblem;
import dev.dungeonkit.core.theme.ThemeRegistry;
import dev.dungeonkit.ui.draw.UiDraw;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.TreeMap;
import java.util.stream.Stream;
import java.util.zip.ZipEntry;
import java.util.zip.ZipFile;
import net.fabricmc.loader.api.FabricLoader;

/**
 * Reads {@code config/dungeonkit/themes/} (docs/DESIGN.md "Theme packs", "The pack on disk"): each folder's and each zip's
 * {@code theme.json} as text and its {@code pack.png} and sigils as bytes, for {@link ThemePacks} to make the registry from; the
 * pictures that pass go to {@link PackTextures}, which makes textures of them when they are first drawn. Only the pack's own files are opened, never a zip
 * entry that climbs out of it, and nothing is ever run or fetched. Every problem goes to the log; nothing here stops the game.
 */
public final class ThemePackFolder {
	/** Far more than any theme needs; a bigger file isn't a theme. */
	static final long MAX_THEME_BYTES = 256 * 1024;

	private ThemePackFolder() {}

	public static Path folder() {
		return FabricLoader.getInstance().getConfigDir().resolve("dungeonkit").resolve("themes");
	}

	/**
	 * Reads the folder, checks each pack's {@code defaults} against the settings registered in {@code config}, installs what it
	 * found and logs each problem. Returns the new registry. Called once every feature has registered its settings.
	 */
	public static ThemeRegistry load(Config config) {
		List<ThemePacks.Source> sources = sources(folder());
		ThemeRegistry registry = ThemePacks.read(sources).withCheckedDefaults(t -> ThemeDefaults.check(config, t));
		PackTextures.offer(registry, pictures(sources));
		UiDraw.packSigils(PackTextures.SIGILS);
		ThemeRegistry.install(registry);
		for (ThemeProblem p : registry.allProblems()) DungeonKit.LOG.warn("Theme pack {}", p);
		if (!registry.packs().isEmpty()) {
			DungeonKit.LOG.info("Theme packs: {}", registry.packs().stream().map(t -> t.id()).toList());
		}
		return registry;
	}

	/** Each source's pictures by the id it would have; the first source of an id wins, as in {@link ThemePacks#read}. */
	private static Map<String, Map<String, byte[]>> pictures(List<ThemePacks.Source> sources) {
		Map<String, Map<String, byte[]>> out = new LinkedHashMap<>();
		for (ThemePacks.Source s : sources) {
			dev.dungeonkit.core.theme.ThemeFile.idFor(s.fileName()).ifPresent(id -> out.putIfAbsent(id, s.images()));
		}
		return out;
	}

	/** {@code /dk theme export}: {@code json} as {@code <folder>/theme.json}, never over a folder or zip that is there. */
	public static Optional<String> write(String name, String json) {
		return write(folder(), name, json);
	}

	static Optional<String> write(Path dir, String name, String json) {
		Path pack = dir.resolve(name);
		if (!pack.getParent().equals(dir)) return Optional.of("\"" + name + "\" isn't a folder name");
		if (Files.exists(pack) || Files.exists(dir.resolve(name + ".zip"))) {
			return Optional.of("themes/" + name + " is there already");
		}
		try {
			Files.createDirectories(pack);
			Files.writeString(pack.resolve(ThemePacks.THEME_JSON), json, StandardCharsets.UTF_8, StandardOpenOption.CREATE_NEW);
			return Optional.empty();
		} catch (IOException | RuntimeException e) {
			DungeonKit.LOG.warn("Can't write the theme pack {}", pack, e);
			return Optional.of(e.getClass().getSimpleName());
		}
	}

	/** Folders first, then zips, each in name order; anything else in the folder is passed over. */
	static List<ThemePacks.Source> sources(Path dir) {
		try {
			Files.createDirectories(dir);
		} catch (IOException e) {
			DungeonKit.LOG.warn("Can't make the themes folder {}", dir, e);
			return List.of();
		}
		List<Path> folders = new ArrayList<>(), zips = new ArrayList<>();
		try (Stream<Path> list = Files.list(dir)) {
			list.forEach(p -> {
				String name = p.getFileName().toString();
				if (name.startsWith(".")) return;
				if (Files.isDirectory(p)) folders.add(p);
				else if (name.toLowerCase(Locale.ROOT).endsWith(".zip") && Files.isRegularFile(p)) zips.add(p);
			});
		} catch (IOException e) {
			DungeonKit.LOG.warn("Can't list the themes folder {}", dir, e);
			return List.of();
		}
		Collections.sort(folders);
		Collections.sort(zips);
		List<ThemePacks.Source> out = new ArrayList<>();
		for (Path f : folders) out.add(fromFolder(f));
		for (Path z : zips) out.add(fromZip(z));
		return out;
	}

	private static ThemePacks.Source fromFolder(Path folder) {
		String name = folder.getFileName().toString();
		Path json = folder.resolve(ThemePacks.THEME_JSON);
		try {
			if (!Files.isRegularFile(json)) return new ThemePacks.Source(name, null);
			if (Files.size(json) > MAX_THEME_BYTES) return ThemePacks.Source.unreadable(name, "theme.json is too big");
			return new ThemePacks.Source(name, Files.readString(json, StandardCharsets.UTF_8), null, folderImages(folder));
		} catch (IOException | RuntimeException e) {
			return ThemePacks.Source.unreadable(name, e.getClass().getSimpleName() + ": " + e.getMessage());
		}
	}

	/** {@code pack.png} and {@code textures/sigils/*.png} of a folder; a picture that can't be read is there as {@code null}. */
	private static Map<String, byte[]> folderImages(Path folder) {
		Map<String, byte[]> out = new LinkedHashMap<>();
		List<Path> files = new ArrayList<>();
		files.add(folder.resolve(ThemePacks.PACK_PNG));
		Path sigils = folder.resolve(ThemePacks.SIGILS);
		if (Files.isDirectory(sigils)) {
			try (Stream<Path> list = Files.list(sigils)) {
				list.sorted().forEach(files::add);
			} catch (IOException e) {
				DungeonKit.LOG.warn("Can't list {}", sigils, e);
			}
		}
		for (Path f : files) {
			String at = folder.relativize(f).toString().replace(java.io.File.separatorChar, '/');
			if (!ThemePacks.wanted(at) || !Files.isRegularFile(f)) continue;
			try (InputStream in = Files.newInputStream(f)) {
				out.put(at, in.readNBytes(PackImage.MAX_BYTES + 1));
			} catch (IOException | RuntimeException e) {
				out.put(at, null);
			}
		}
		return out;
	}

	private static ThemePacks.Source fromZip(Path zip) {
		String name = zip.getFileName().toString();
		try (ZipFile file = new ZipFile(zip.toFile(), StandardCharsets.UTF_8)) {
			List<String> names = file.stream().map(ZipEntry::getName).toList();
			String root = ThemePacks.zipRoot(names);
			String json = null;
			Map<String, byte[]> images = new TreeMap<>();
			for (ZipEntry e : Collections.list(file.entries())) {
				Optional<String> at = ThemePacks.zipEntry(e.getName(), root);
				if (e.isDirectory() || at.isEmpty()) continue;
				try (InputStream in = file.getInputStream(e)) {
					if (at.get().equals(ThemePacks.THEME_JSON)) {
						byte[] bytes = in.readNBytes((int) MAX_THEME_BYTES + 1);
						if (bytes.length > MAX_THEME_BYTES) return ThemePacks.Source.unreadable(name, "theme.json is too big");
						json = new String(bytes, StandardCharsets.UTF_8);
					} else {
						images.put(at.get(), in.readNBytes(PackImage.MAX_BYTES + 1));
					}
				}
			}
			return new ThemePacks.Source(name, json, null, json == null ? Map.of() : images);
		} catch (IOException | RuntimeException e) {
			return ThemePacks.Source.unreadable(name, e.getClass().getSimpleName() + ": " + e.getMessage());
		}
	}
}
