package dev.dungeonkit.core.theme;

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.TreeMap;
import java.util.TreeSet;
import java.util.regex.Pattern;

/**
 * Makes a {@link ThemeRegistry} from what was found in {@code config/dungeonkit/themes/} (docs/DESIGN.md "Theme packs", "The pack on
 * disk"). The glue reads the files and hands over text; nothing here touches a path. Nothing here throws for a pack's sake: what
 * can't be used is left out with a {@link ThemeProblem}.
 */
public final class ThemePacks {
	private ThemePacks() {}

	public static final String THEME_JSON = "theme.json";
	/** The pack's icon in the picker. */
	public static final String PACK_PNG = "pack.png";
	/** Where a pack's own sigils are, each {@code <name>.png} with the name of a built-in sigil in lower case. */
	public static final String SIGILS = "textures/sigils/";
	private static final Pattern SIGIL = Pattern.compile("textures/sigils/[a-z0-9_]{1,32}\\.png");

	/**
	 * One folder or zip in the themes folder.
	 *
	 * @param fileName  the folder's or zip's name as it stands ("Ember", "Ember.zip"); the id comes from it
	 * @param themeJson the text of its {@code theme.json}, {@code null} when it has none
	 * @param error     why it couldn't be read at all (a broken zip, a file too big), else {@code null}
	 * @param images    its pictures by path in the pack ({@code pack.png}, {@code textures/sigils/key.png}); a value is {@code null}
	 *                  for one that couldn't be read
	 */
	public record Source(String fileName, String themeJson, String error, Map<String, byte[]> images) {
		public Source {
			images = images == null ? Map.of() : Collections.unmodifiableMap(new LinkedHashMap<>(images));
		}

		public Source(String fileName, String themeJson) {
			this(fileName, themeJson, null, Map.of());
		}

		public Source(String fileName, String themeJson, String error) {
			this(fileName, themeJson, error, Map.of());
		}

		/** A folder or zip that couldn't be read, with the reason. */
		public static Source unreadable(String fileName, String error) {
			return new Source(fileName, null, error);
		}
	}

	/**
	 * Every pack in {@code sources}, read and resolved, with the built-ins in front. Give folders before zips (a folder wins a
	 * name both have), each group in name order, so the picker's order doesn't depend on the disk.
	 */
	public static ThemeRegistry read(List<Source> sources) {
		List<ThemeProblem> leftOut = new ArrayList<>();
		Map<String, List<ThemeProblem>> fileProblems = new LinkedHashMap<>();
		Map<String, Map<String, byte[]>> pictures = new LinkedHashMap<>();
		List<ThemeDraft> drafts = new ArrayList<>();
		for (Source s : sources) {
			Optional<String> id = ThemeFile.idFor(s.fileName());
			if (id.isEmpty()) {
				leftOut.add(new ThemeProblem(s.fileName(), "name", "can't be a theme's id (letters, digits, \"-\" and \"_\", at most "
						+ ThemeFile.MAX_ID + "); rename it to use it"));
				continue;
			}
			if (s.error() != null) {
				leftOut.add(new ThemeProblem(id.get(), s.fileName(), "can't be read (" + s.error() + "); the pack is left out"));
				continue;
			}
			if (s.themeJson() == null) {
				leftOut.add(new ThemeProblem(id.get(), THEME_JSON, "is missing; the pack is left out"));
				continue;
			}
			ThemeFile.Parsed parsed = ThemeFile.parse(id.get(), s.themeJson());
			if (parsed.broken()) {
				leftOut.addAll(parsed.problems());
				continue;
			}
			// A second pack with the same id is left out by the resolver; its file's problems mustn't land on the first.
			if (!fileProblems.containsKey(id.get())) {
				fileProblems.put(id.get(), parsed.problems());
				pictures.put(id.get(), s.images());
			}
			drafts.add(parsed.draft());
		}
		ThemeResolver.Result result = ThemeResolver.resolve(drafts);
		leftOut.addAll(result.leftOut());
		List<ThemeSpec> specs = new ArrayList<>();
		Map<String, List<ThemeProblem>> problems = new LinkedHashMap<>();
		Map<String, Set<String>> images = new LinkedHashMap<>();
		result.themes().forEach((id, resolved) -> {
			specs.add(resolved.spec());
			List<ThemeProblem> all = new ArrayList<>(fileProblems.getOrDefault(id, List.of()));
			all.addAll(resolved.problems());
			images.put(id, checkImages(id, pictures.getOrDefault(id, Map.of()), all));
			problems.put(id, all);
		});
		return new ThemeRegistry(specs, problems, leftOut, images);
	}

	/** The paths of the pictures that can be used; each one that can't is a problem in {@code problems}. */
	private static Set<String> checkImages(String id, Map<String, byte[]> pictures, List<ThemeProblem> problems) {
		Set<String> good = new TreeSet<>();
		new TreeMap<>(pictures).forEach((path, bytes) -> {
			Optional<String> wrong;
			if (path.equals(PACK_PNG)) wrong = PackImage.checkIcon(bytes);
			else if (SIGIL.matcher(path).matches()) wrong = PackImage.checkSigil(bytes);
			else return;
			if (wrong.isPresent()) problems.add(new ThemeProblem(id, path, wrong.get()));
			else good.add(path);
		});
		return good;
	}

	/**
	 * Where an entry of a zip goes in the pack, or empty to skip it: only {@code theme.json}, {@code pack.png} and
	 * {@code textures/sigils/*.png} are read, under {@code root} ({@link #zipRoot}), and a name that climbs out ({@code ..}),
	 * starts at the top of a disk or uses backslashes is never followed.
	 */
	public static Optional<String> zipEntry(String entryName, String root) {
		if (entryName == null || !safe(entryName) || !entryName.startsWith(root)) return Optional.empty();
		String rest = entryName.substring(root.length());
		return wanted(rest) ? Optional.of(rest) : Optional.empty();
	}

	/** A path inside a pack that is read: {@code theme.json}, {@code pack.png} or a sigil. */
	public static boolean wanted(String path) {
		return path.equals(THEME_JSON) || path.equals(PACK_PNG) || SIGIL.matcher(path).matches();
	}

	/**
	 * The folder in a zip that holds the pack: "" when {@code theme.json} is at the top, {@code "Name/"} when the zip has it in
	 * one folder (as zipping a folder does), "" when neither (the pack then has no {@code theme.json}).
	 */
	public static String zipRoot(List<String> entryNames) {
		String inFolder = null;
		for (String n : entryNames) {
			if (!safe(n)) continue;
			if (n.equals(THEME_JSON)) return "";
			int slash = n.indexOf('/');
			if (slash > 0 && n.substring(slash + 1).equals(THEME_JSON)) {
				if (inFolder != null) return "";
				inFolder = n.substring(0, slash + 1);
			}
		}
		return inFolder == null ? "" : inFolder;
	}

	private static boolean safe(String name) {
		if (name.isEmpty() || name.startsWith("/") || name.indexOf('\\') >= 0 || name.indexOf(':') >= 0) return false;
		for (String part : name.split("/", -1)) {
			if (part.equals("..") || part.equals(".")) return false;
		}
		return true;
	}
}
