package dev.dungeonkit.mc;

import dev.dungeonkit.core.terminal.ChestLayout;
import dev.dungeonkit.core.terminal.TerminalSlot;
import dev.dungeonkit.core.terminal.TerminalSlots;
import dev.dungeonkit.core.text.Text;
import dev.dungeonkit.feature.terminal.TerminalHelperFeature;
import dev.dungeonkit.ui.SlotHighlight;
import dev.dungeonkit.ui.draw.UiDraw;
import java.util.List;
import net.fabricmc.fabric.api.client.screen.v1.ScreenEvents;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.inventory.ContainerScreen;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.inventory.ChestMenu;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;

/**
 * Draws the terminal helper's marks over the slots of an open terminal: after the items (glass panes cover the whole
 * slot, so a mark underneath would not show), before the carried item and tooltips. Only reads the menu and draws; it
 * handles no input.
 */
public final class TerminalOverlay {
	private final TerminalHelperFeature feature;

	public TerminalOverlay(TerminalHelperFeature feature) {
		this.feature = feature;
	}

	public void register() {
		// Runs again after a resize; Fabric gives the screen fresh events each time, so nothing is drawn twice.
		ScreenEvents.AFTER_INIT.register((client, screen, width, height) -> {
			if (!(screen instanceof ContainerScreen chest) || screen instanceof TerminalBoardScreen) return;
			ChestMenu menu = chest.getMenu();
			feature.open(menu, screen.getTitle().getString(), new MenuSlots(menu))
					.ifPresent(t -> ScreenEvents.afterForeground(screen)
							.register((s, g, mouseX, mouseY, delta) -> draw(s, g, menu, t.marks())));
		});
	}

	private static void draw(Screen screen, GuiGraphicsExtractor g, ChestMenu menu, List<SlotHighlight> marks) {
		int left = ChestLayout.left(screen.width), top = ChestLayout.top(screen.height, menu.getRowCount());
		for (int i = 0; i < marks.size(); i++) {
			SlotHighlight h = marks.get(i);
			Slot s = menu.slots.get(h.slot());
			UiDraw.slotHighlight(g, screen.getFont(), h, left + s.x, top + s.y);
		}
	}

	/** A chest menu's own slots as the terminal code reads them; also {@link TerminalBoardScreen}'s. */
	record MenuSlots(ChestMenu menu) implements TerminalSlots, ChestSlots {
		@Override
		public TerminalSlot read(int i) {
			ItemStack stack = stack(i);
			if (stack.isEmpty()) return null;
			return new TerminalSlot(i, BuiltInRegistries.ITEM.getKey(stack.getItem()).toString(),
					Text.cleanLine(stack.getHoverName().getString()), stack.getCount(),
					TerminalSlot.clicked(stack.isEnchanted(), stack.hasFoil(), stack.getItem().getDefaultInstance().hasFoil()));
		}
	}
}
