package dev.dungeonkit.core.terminal.practice;

import dev.dungeonkit.core.terminal.SameColour;
import dev.dungeonkit.core.terminal.TerminalColour;
import dev.dungeonkit.core.terminal.TerminalKind;
import dev.dungeonkit.core.terminal.TerminalSlot;
import dev.dungeonkit.core.terminal.TerminalTitle;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.random.RandomGenerator;

/**
 * One practice terminal: a local container with random contents in the layout
 * Hypixel uses, changed by a click the way the server would change it. Nothing here ever reaches a server; the board on
 * top of it is the same {@link dev.dungeonkit.core.terminal.board.Board} as in a real terminal.
 *
 * <p>Layouts (chest rows, grid and its left column) as Hypixel draws them (NoammAddons sim/ and impl/*Terminal.kt
 * gridSize, CC0): order 5×2 from column 2 in 4 rows, panes 5×3 from column 2 in 5 rows, same colour 3×3 from column 3
 * in 5 rows, starts-with 7×3 and colours 7×4 from column 1 in 5 and 6 rows; everything else the black filler.
 * In starts-with the whole grid holds items, the wrong ones starting with other letters.
 *
 * <p>What a click does, as on Hypixel: order turns the next number lime and ignores anything else;
 * panes turn red to lime and lime back to red; same colour steps the pane forward through {@link SameColour#CYCLE} on a
 * left click and back on a right one; starts-with and colours give a right item without the glint its glint and ignore
 * the rest. The time runs from the first click on a tile to the click that solves it.
 */
public final class Practice {
	/** The kinds that can be practised, in the order {@code /dk practice} offers them (not on-time). */
	public static final List<TerminalKind> KINDS = List.of(TerminalKind.IN_ORDER, TerminalKind.PANES,
			TerminalKind.SAME_COLOUR, TerminalKind.STARTS_WITH, TerminalKind.SELECT_COLOUR);

	static final String FILLER = "minecraft:black_stained_glass_pane";
	static final String RED = "minecraft:red_stained_glass_pane";
	static final String LIME = "minecraft:lime_stained_glass_pane";

	/** The letters the starts-with terminal asks for. */
	static final List<String> LETTERS = List.of("A", "B", "C", "D", "G", "M", "N", "R", "S", "T", "W");

	/** Plain vanilla items by first letter of their English name; none of them shines by itself. */
	static final List<String[]> ITEMS = List.of(
			new String[] {"apple", "Apple"}, new String[] {"arrow", "Arrow"}, new String[] {"anvil", "Anvil"},
			new String[] {"acacia_planks", "Acacia Planks"}, new String[] {"amethyst_shard", "Amethyst Shard"},
			new String[] {"armor_stand", "Armor Stand"},
			new String[] {"bone", "Bone"}, new String[] {"bread", "Bread"}, new String[] {"book", "Book"},
			new String[] {"bucket", "Bucket"}, new String[] {"bow", "Bow"}, new String[] {"brick", "Brick"},
			new String[] {"cake", "Cake"}, new String[] {"carrot", "Carrot"}, new String[] {"coal", "Coal"},
			new String[] {"compass", "Compass"}, new String[] {"clock", "Clock"}, new String[] {"cookie", "Cookie"},
			new String[] {"diamond", "Diamond"}, new String[] {"dirt", "Dirt"}, new String[] {"dandelion", "Dandelion"},
			new String[] {"dried_kelp", "Dried Kelp"}, new String[] {"dead_bush", "Dead Bush"},
			new String[] {"gold_ingot", "Gold Ingot"}, new String[] {"glass", "Glass"}, new String[] {"gravel", "Gravel"},
			new String[] {"gunpowder", "Gunpowder"}, new String[] {"glowstone_dust", "Glowstone Dust"},
			new String[] {"melon_slice", "Melon Slice"}, new String[] {"minecart", "Minecart"}, new String[] {"mud", "Mud"},
			new String[] {"moss_block", "Moss Block"}, new String[] {"magma_cream", "Magma Cream"},
			new String[] {"netherrack", "Netherrack"}, new String[] {"name_tag", "Name Tag"},
			new String[] {"nether_brick", "Nether Brick"}, new String[] {"nautilus_shell", "Nautilus Shell"},
			new String[] {"note_block", "Note Block"},
			new String[] {"rotten_flesh", "Rotten Flesh"}, new String[] {"redstone", "Redstone Dust"},
			new String[] {"rabbit_hide", "Rabbit Hide"}, new String[] {"rail", "Rail"}, new String[] {"raw_iron", "Raw Iron"},
			new String[] {"stick", "Stick"}, new String[] {"sugar", "Sugar"}, new String[] {"sand", "Sand"},
			new String[] {"string", "String"}, new String[] {"shears", "Shears"}, new String[] {"slime_ball", "Slimeball"},
			new String[] {"torch", "Torch"}, new String[] {"tnt", "TNT"}, new String[] {"tripwire_hook", "Tripwire Hook"},
			new String[] {"terracotta", "Terracotta"}, new String[] {"tuff", "Tuff"},
			new String[] {"wheat", "Wheat"}, new String[] {"water_bucket", "Water Bucket"},
			new String[] {"wooden_sword", "Wooden Sword"}, new String[] {"wheat_seeds", "Wheat Seeds"});

	/** Item kinds of the colours terminal, each {@code <colour>_<kind>}. */
	static final List<String> COLOURED = List.of("wool", "stained_glass", "dye", "concrete");

	private final TerminalKind kind;
	private final String rawTitle;
	private final TerminalTitle title;
	private final TerminalSlot[] slots;
	private final List<Integer> grid;
	private long started = -1;
	private long finished = -1;
	private int clicks;
	private int misses;

	private Practice(TerminalKind kind, String rawTitle, TerminalSlot[] slots, List<Integer> grid) {
		this.kind = kind;
		this.rawTitle = rawTitle;
		this.title = TerminalTitle.parse(rawTitle).orElseThrow();
		this.slots = slots;
		this.grid = grid;
	}

	/** A new random terminal of {@code kind}, never solved from the start. */
	public static Practice deal(TerminalKind kind, RandomGenerator random) {
		return switch (kind) {
			case IN_ORDER -> order(random);
			case PANES -> panes(random);
			case SAME_COLOUR -> same(random);
			case STARTS_WITH -> starts(random);
			case SELECT_COLOUR -> select(random);
			case ON_TIME -> throw new IllegalArgumentException("Click on time can't be practised yet");
		};
	}

	/** The word {@code /dk practice} takes for a kind: order, panes, same, starts, select. */
	public static String word(TerminalKind kind) {
		return switch (kind) {
			case IN_ORDER -> "order";
			case PANES -> "panes";
			case SAME_COLOUR -> "same";
			case STARTS_WITH -> "starts";
			case SELECT_COLOUR -> "select";
			case ON_TIME -> "time";
		};
	}

	/** The kind for a {@link #word}, any case; empty for any other word or one that can't be practised. */
	public static Optional<TerminalKind> kind(String word) {
		String w = word == null ? "" : word.strip().toLowerCase(Locale.ROOT);
		return KINDS.stream().filter(k -> word(k).equals(w)).findFirst();
	}

	public TerminalKind kind() {
		return kind;
	}

	/** The container title, as the server would send it. */
	public String rawTitle() {
		return rawTitle;
	}

	public TerminalTitle title() {
		return title;
	}

	/** Every container slot, filler included, in slot order. */
	public List<TerminalSlot> slots() {
		return List.of(slots);
	}

	/**
	 * The player's click on container slot {@code slot} with {@code button} (0 left, 1 right), as the server takes it.
	 * After the terminal is solved nothing changes any more.
	 *
	 * @return whether the slot changed
	 */
	public boolean click(int slot, int button, long now) {
		if (solved() || !grid.contains(slot) || (button != 0 && button != 1)) return false;
		if (started < 0) started = now;
		clicks++;
		TerminalSlot s = slots[slot];
		TerminalSlot after = switch (kind) {
			case IN_ORDER -> s.itemId().equals(RED) && s.count() == nextNumber() ? pane(slot, LIME, s.count()) : null;
			case PANES -> pane(slot, s.itemId().equals(RED) ? LIME : RED, 1);
			case SAME_COLOUR -> {
				List<TerminalColour> cycle = SameColour.CYCLE;
				TerminalColour c = colourOf(s);
				TerminalColour to = cycle.get(Math.floorMod(cycle.indexOf(c) + (button == 0 ? 1 : -1), cycle.size()));
				yield pane(slot, paneId(to), 1);
			}
			case STARTS_WITH, SELECT_COLOUR -> !s.glint() && answer(s) ? glinted(s) : null;
			case ON_TIME -> null;
		};
		boolean wrong = after == null || kind == TerminalKind.PANES && s.itemId().equals(LIME);
		if (wrong) misses++;
		if (after == null) return false;
		slots[slot] = after;
		if (solved()) finished = now;
		return true;
	}

	/** Every tile is done: no red pane, one colour, no right item without the glint. */
	public boolean solved() {
		return switch (kind) {
			case IN_ORDER, PANES -> grid.stream().noneMatch(i -> slots[i].itemId().equals(RED));
			case SAME_COLOUR -> grid.stream().map(i -> slots[i].itemId()).distinct().count() == 1;
			case STARTS_WITH, SELECT_COLOUR -> grid.stream().noneMatch(i -> !slots[i].glint() && answer(slots[i]));
			case ON_TIME -> false;
		};
	}

	/** Whether the first click on a tile has been made (the clock runs from it). */
	public boolean started() {
		return started >= 0;
	}

	/** Milliseconds from the first click to {@code now}, or to the solving click once solved; 0 before the first. */
	public long elapsed(long now) {
		if (started < 0) return 0;
		return (finished >= 0 ? finished : now) - started;
	}

	/** Clicks on tiles so far. */
	public int clicks() {
		return clicks;
	}

	/** Clicks that the server would have ignored, or that undid a done pane. */
	public int misses() {
		return misses;
	}

	private int nextNumber() {
		int next = Integer.MAX_VALUE;
		for (int i : grid) {
			if (slots[i].itemId().equals(RED)) next = Math.min(next, slots[i].count());
		}
		return next;
	}

	private boolean answer(TerminalSlot s) {
		if (kind == TerminalKind.STARTS_WITH) return s.name().toUpperCase(Locale.ROOT).startsWith(title.letter());
		return TerminalColour.ofItem(s.itemId(), s.name()).equals(title.colour());
	}

	private static TerminalSlot glinted(TerminalSlot s) {
		return new TerminalSlot(s.index(), s.itemId(), s.name(), s.count(), true);
	}

	private static TerminalColour colourOf(TerminalSlot s) {
		return TerminalColour.ofItem(s.itemId(), s.name()).orElseThrow();
	}

	private static String paneId(TerminalColour c) {
		return "minecraft:" + c.id() + "_stained_glass_pane";
	}

	private static TerminalSlot pane(int index, String id, int count) {
		return new TerminalSlot(index, id, "", count, false);
	}

	private static TerminalSlot[] filler(int rows) {
		TerminalSlot[] out = new TerminalSlot[rows * 9];
		for (int i = 0; i < out.length; i++) out[i] = pane(i, FILLER, 1);
		return out;
	}

	/** Slots of a {@code w}×{@code h} grid from row 1 and column {@code left}. */
	static List<Integer> grid(int w, int h, int left) {
		List<Integer> out = new ArrayList<>();
		for (int r = 1; r <= h; r++) {
			for (int c = left; c < left + w; c++) out.add(r * 9 + c);
		}
		return List.copyOf(out);
	}

	private static Practice order(RandomGenerator random) {
		TerminalSlot[] slots = filler(4);
		List<Integer> grid = grid(5, 2, 2);
		List<Integer> numbers = new ArrayList<>();
		for (int n = 1; n <= grid.size(); n++) numbers.add(n);
		shuffle(numbers, random);
		for (int i = 0; i < grid.size(); i++) slots[grid.get(i)] = pane(grid.get(i), RED, numbers.get(i));
		return new Practice(TerminalKind.IN_ORDER, "Click in order!", slots, grid);
	}

	private static Practice panes(RandomGenerator random) {
		TerminalSlot[] slots = filler(5);
		List<Integer> grid = grid(5, 3, 2);
		int red = grid.get(random.nextInt(grid.size()));
		for (int i : grid) slots[i] = pane(i, i != red && random.nextDouble() < 0.3 ? LIME : RED, 1);
		return new Practice(TerminalKind.PANES, "Correct all the panes!", slots, grid);
	}

	private static Practice same(RandomGenerator random) {
		TerminalSlot[] slots = filler(5);
		List<Integer> grid = grid(3, 3, 3);
		List<TerminalColour> cycle = SameColour.CYCLE;
		do {
			for (int i : grid) slots[i] = pane(i, paneId(cycle.get(random.nextInt(cycle.size()))), 1);
		} while (grid.stream().map(i -> slots[i].itemId()).distinct().count() == 1);
		return new Practice(TerminalKind.SAME_COLOUR, "Change all to same color!", slots, grid);
	}

	private static Practice starts(RandomGenerator random) {
		String letter = LETTERS.get(random.nextInt(LETTERS.size()));
		List<String[]> right = ITEMS.stream().filter(it -> it[1].startsWith(letter)).toList();
		List<String[]> other = ITEMS.stream().filter(it -> !it[1].startsWith(letter)).toList();
		TerminalSlot[] slots = filler(5);
		List<Integer> grid = grid(7, 3, 1);
		int sure = grid.get(random.nextInt(grid.size()));
		for (int i : grid) {
			List<String[]> pool = i == sure || random.nextDouble() < 0.3 ? right : other;
			String[] it = pool.get(random.nextInt(pool.size()));
			slots[i] = new TerminalSlot(i, "minecraft:" + it[0], it[1], 1, false);
		}
		return new Practice(TerminalKind.STARTS_WITH, "What starts with: '" + letter + "'?", slots, grid);
	}

	private static Practice select(RandomGenerator random) {
		TerminalColour[] colours = TerminalColour.values();
		TerminalColour target = colours[random.nextInt(colours.length)];
		TerminalSlot[] slots = filler(6);
		List<Integer> grid = grid(7, 4, 1);
		int sure = grid.get(random.nextInt(grid.size()));
		for (int i : grid) {
			TerminalColour c = target;
			if (i != sure && random.nextDouble() >= 0.25) {
				do {
					c = colours[random.nextInt(colours.length)];
				} while (c == target);
			}
			String id = "minecraft:" + c.id() + "_" + COLOURED.get(random.nextInt(COLOURED.size()));
			slots[i] = new TerminalSlot(i, id, "", 1, false);
		}
		String words = target == TerminalColour.LIGHT_GRAY ? "SILVER"
				: target.id().replace('_', ' ').toUpperCase(Locale.ROOT);
		return new Practice(TerminalKind.SELECT_COLOUR, "Select all the " + words + " items!", slots, grid);
	}

	private static <T> void shuffle(List<T> list, RandomGenerator random) {
		for (int i = list.size() - 1; i > 0; i--) {
			int j = random.nextInt(i + 1);
			T t = list.get(i);
			list.set(i, list.get(j));
			list.set(j, t);
		}
	}
}
