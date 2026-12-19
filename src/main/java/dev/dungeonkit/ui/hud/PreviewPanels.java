package dev.dungeonkit.ui.hud;

import dev.dungeonkit.core.dungeon.RunPhase;
import dev.dungeonkit.ui.Panel;
import java.util.function.IntSupplier;
import java.util.function.Supplier;

/**
 * The previews of a panel whose content depends on the moment of the sample run: one {@link Panel} per moment, built when it is
 * first asked for and filled again only when what it looks like changes (colourblind mode, an option).
 */
public final class PreviewPanels {
	/** Fills an empty panel with the sample run at that moment. */
	@FunctionalInterface
	public interface Filler {
		void fill(Panel p, RunPhase at);
	}

	private final Supplier<Panel> make;
	private final IntSupplier look;
	private final Filler filler;
	private final Panel[] panels = new Panel[RunPhase.values().length];
	private final int[] looks = new int[panels.length];

	/** @param look what the content depends on beside the moment, as one number to compare every frame */
	public PreviewPanels(Supplier<Panel> make, IntSupplier look, Filler filler) {
		this.make = make;
		this.look = look;
		this.filler = filler;
	}

	/** Laid out; the same object every time for the same moment. */
	public Panel at(RunPhase moment) {
		int i = moment.ordinal(), now = look.getAsInt();
		if (panels[i] == null || looks[i] != now) {
			if (panels[i] == null) panels[i] = make.get();
			looks[i] = now;
			panels[i].resetWidth(); // glyphs come and go: fit the new content exactly
			filler.fill(panels[i], moment);
		}
		return panels[i].layout();
	}
}
