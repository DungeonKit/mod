package dev.dungeonkit.feature.roomsecrets;

import dev.dungeonkit.core.config.Category;
import dev.dungeonkit.core.config.Config;
import dev.dungeonkit.core.config.FeatureSettings;
import dev.dungeonkit.core.config.FeatureSpec;
import dev.dungeonkit.core.dungeon.DungeonState;
import dev.dungeonkit.core.dungeon.RunBoundary;
import dev.dungeonkit.core.hud.HudPosition;
import dev.dungeonkit.core.hud.HudStack;
import dev.dungeonkit.core.parse.RoomSecrets;
import dev.dungeonkit.ui.Panel;
import dev.dungeonkit.ui.Sigil;
import dev.dungeonkit.ui.Theme;
import dev.dungeonkit.ui.hud.HudElement;
import dev.dungeonkit.ui.hud.HudScene;
import java.util.Set;
import java.util.function.LongSupplier;
import java.util.function.Supplier;
import java.util.function.ToIntFunction;

/**
 * "Room secrets": a panel with one big number, "3/5 secrets", for the room the player is in; gold once all are found. The
 * run's secrets are in Run overview and Score.
 *
 * <p>The game only shows the count in rooms that have secrets, so the panel goes away {@link #GONE_MS} after the last one,
 * and at once for "0/0". It has no "—" form: an unknown count and a room without secrets look the same from here.
 */
public final class RoomSecretsFeature implements HudElement {
	public static final FeatureSpec SPEC = FeatureSpec.of("room_secrets", "Room secrets",
			"Shows the secrets found in the room you are in, and when you have them all.", Category.RUN_INFO, true);

	/**
	 * In the default top-left column ({@link HudStack}). Registered last, because it comes and goes from room to room and
	 * the panels after it would move each time.
	 */
	public static final HudPosition DEFAULT_POSITION = HudStack.COLUMN;
	private static final Set<HudScene> SCENES = Set.of(HudScene.CLEARING);

	/** How long the last count stays up; the action bar also shows other texts in between. */
	static final long GONE_MS = 2_000;

	static final String TITLE = "Room";
	static final String UNIT = "secrets";
	/** Sample for the HUD editor and config screen. */
	static final RoomSecrets PREVIEW = new RoomSecrets(3, 5);

	private final FeatureSettings settings;
	private final Supplier<DungeonState> state;
	private final LongSupplier now;
	private final Panel livePanel;
	private final Panel previewPanel;
	private DungeonState fed;
	/** The room's count; {@code null} when none is known or the room has no secrets. */
	private RoomSecrets count;
	private long seenAt;
	/** What the live panel says now. */
	private RoomSecrets shown;

	/** @param now clock in milliseconds */
	public RoomSecretsFeature(Config config, Supplier<DungeonState> state, LongSupplier now,
			ToIntFunction<String> textWidth) {
		this.settings = config.register(SPEC);
		this.state = state;
		this.now = now;
		this.livePanel = new Panel(textWidth).sigil(Sigil.SECRETS);
		this.previewPanel = new Panel(textWidth).sigil(Sigil.SECRETS);
		fill(previewPanel, PREVIEW);
	}

	@Override
	public String id() {
		return SPEC.id();
	}

	@Override
	public String name() {
		return SPEC.name();
	}

	@Override
	public HudPosition defaultPosition() {
		return DEFAULT_POSITION;
	}

	@Override
	public boolean enabled() {
		return settings.enabled();
	}

	/** Every action bar text, without formatting codes; several times a second, also outside dungeons. */
	public void onActionBar(String plain) {
		if (!settings.enabled() || !inDungeon()) return;
		RoomSecrets seen = RoomSecrets.parse(plain).orElse(null);
		if (seen == null) return;
		seenAt = now.getAsLong();
		if (!seen.equals(count)) count = seen.total() == 0 ? null : seen;
	}

	/** Every state the tracker publishes. */
	public void onState(DungeonState s) {
		if (s == null || !s.inDungeon()) {
			fed = null;
			forget();
			return;
		}
		if (fed != null && RunBoundary.newRun(fed, s)) forget();
		fed = s;
	}

	/** Another server or instance: the count belongs to a room that is gone, whatever the tracker still says. */
	public void onWorldChange() {
		forget();
	}

	private void forget() {
		count = null;
		shown = null;
		livePanel.resetWidth();
	}

	private boolean inDungeon() {
		DungeonState s = state.get();
		return s != null && s.inDungeon();
	}

	/** Only rooms have secrets; the boss has none. */
	@Override
	public Set<HudScene> scenes() {
		return SCENES;
	}

	@Override
	public Panel preview() {
		return previewPanel.layout();
	}

	@Override
	public Panel live() {
		if (count == null || now.getAsLong() - seenAt >= GONE_MS) return null;
		if (count != shown) {
			shown = count;
			fill(livePanel, count);
		}
		return livePanel.layout();
	}

	/**
	 * Header "Room" and the count as the big number; as wide as the complete room needs, so finding the last secret moves
	 * nothing. A finished room is earned: gold. "5/5" says so without the colour, so it has no colourblind glyph.
	 */
	private static void fill(Panel p, RoomSecrets s) {
		String complete = s.total() + "/" + s.total();
		boolean done = s.found() == s.total();
		p.clearRows();
		p.header(TITLE, null, 0).gold(done);
		Panel.Row count = p.hero(done ? complete : s.found() + "/" + s.total(), UNIT).reserve(complete);
		if (done) count.valueColour(Theme.GOLD);
	}
}
