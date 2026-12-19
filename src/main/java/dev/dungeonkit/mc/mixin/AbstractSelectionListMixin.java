package dev.dungeonkit.mc.mixin;

import dev.dungeonkit.mc.screens.MenuSkin;
import dev.dungeonkit.mc.screens.ScreenSkin;
import dev.dungeonkit.mc.screens.TitleSkin;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.AbstractContainerWidget;
import net.minecraft.client.gui.components.AbstractSelectionList;
import net.minecraft.client.gui.components.events.GuiEventListener;
import net.minecraft.client.gui.layouts.LayoutElement;
import org.spongepowered.asm.mixin.injection.Coerce;
import net.minecraft.network.chat.Component;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Lists on the screens the title leads to (worlds, servers, options, languages, packs): our well in place of the game's dark
 * list texture, with the backdrop's field of marks again inside it beside the rows; the window's rule in place of its
 * separators; the one wash under the hovered row and the accent's frame round the selected one in place of the game's white
 * box. Only while {@code ScreenSkin.menuWidgetsNow()}. Draw-only. The rows are {@code AbstractSelectionList.Entry}, protected
 * there: the handlers take them as the {@code LayoutElement} they are.
 */
@Mixin(AbstractSelectionList.class)
public abstract class AbstractSelectionListMixin extends AbstractContainerWidget {
	protected AbstractSelectionListMixin(int x, int y, int w, int h, Component message) {
		super(x, y, w, h, message);
	}

	@Inject(method = "extractListBackground", at = @At("HEAD"), cancellable = true)
	private void dungeonkit$listWell(GuiGraphicsExtractor g, CallbackInfo ci) {
		if (!ScreenSkin.menuWidgetsNow()) return;
		try {
			MenuSkin.listWell(g, getX(), getY(), getRight(), getBottom());
			var self = (AbstractSelectionList<?>) (Object) this;
			var rows = self.children();
			int top = 0;
			int bottom = 0;
			if (!rows.isEmpty()) {
				var first = (LayoutElement) rows.get(0);
				var last = (LayoutElement) rows.get(rows.size() - 1);
				top = Math.max(getY(), first.getY());
				bottom = Math.min(getBottom(), last.getY() + last.getHeight());
			}
			TitleSkin.wellField(g, this, getX(), getY(), getRight(), getBottom(), self.getRowLeft(), self.getRowRight(), top, bottom);
			ci.cancel();
		} catch (Throwable e) {
			dungeonkit$fail(e);
		}
	}

	@Inject(method = "extractListSeparators", at = @At("HEAD"), cancellable = true)
	private void dungeonkit$listRules(GuiGraphicsExtractor g, CallbackInfo ci) {
		if (!ScreenSkin.menuWidgetsNow()) return;
		try {
			MenuSkin.listRules(g, getX(), getWidth(), getY(), getBottom());
			ci.cancel();
		} catch (Throwable e) {
			dungeonkit$fail(e);
		}
	}

	@Inject(method = "extractSelection", at = @At("HEAD"), cancellable = true)
	private void dungeonkit$selection(GuiGraphicsExtractor g, @Coerce LayoutElement entry, int colour, CallbackInfo ci) {
		if (!ScreenSkin.menuWidgetsNow()) return;
		try {
			MenuSkin.selected(g, entry.getX(), entry.getY(), entry.getWidth(), entry.getHeight());
			ci.cancel();
		} catch (Throwable e) {
			dungeonkit$fail(e);
		}
	}

	@Inject(method = "extractItem", at = @At("HEAD"))
	private void dungeonkit$rowHover(GuiGraphicsExtractor g, int mouseX, int mouseY, float partial, @Coerce LayoutElement entry, CallbackInfo ci) {
		// The row under the mouse (the list clips rows outside it, so one half-scrolled out washes only what shows); not the
		// selected one, whose accent wash would stack with it into a heavy block.
		if (!ScreenSkin.menuWidgetsNow() || !((GuiEventListener) entry).isMouseOver(mouseX, mouseY) || !isMouseOver(mouseX, mouseY)
				|| ((AbstractSelectionList<?>) (Object) this).getSelected() == entry) return;
		try {
			MenuSkin.rowHover(g, entry.getX(), entry.getY(), entry.getWidth(), entry.getHeight());
		} catch (Throwable e) {
			dungeonkit$fail(e);
		}
	}

	private static void dungeonkit$fail(Throwable e) {
		var screen = Minecraft.getInstance().gui.screen();
		if (screen != null) ScreenSkin.fail(screen.getClass(), e);
	}
}
