package dev.dungeonkit.mc;

import static org.junit.jupiter.api.Assertions.*;

import java.util.List;
import java.util.Set;
import org.junit.jupiter.api.Test;
import org.objectweb.asm.Opcodes;
import org.objectweb.asm.tree.ClassNode;
import org.objectweb.asm.tree.MethodInsnNode;
import org.objectweb.asm.tree.MethodNode;

class MixinReportTest {
	private static final String HANDLER = "handler$zza000$dungeonkit$dungeonkit$onActionBar";

	/** A class after Mixin: our handler is in it, and setActionBarText calls {@code called}. */
	private static ClassNode target(String called) {
		ClassNode c = new ClassNode();
		c.name = "Target";
		MethodNode game = new MethodNode(Opcodes.ACC_PUBLIC, "setActionBarText", "()V", null, null);
		game.instructions.add(new MethodInsnNode(Opcodes.INVOKEVIRTUAL, "Target", called, "()V", false));
		c.methods.add(game);
		c.methods.add(new MethodNode(Opcodes.ACC_PRIVATE, HANDLER, "()V", null, null));
		return c;
	}

	@Test
	void anInjectionWorksOnlyWhenTheGameCallsIt() {
		assertTrue(MixinReport.works("ClientPacketListenerMixin", target(HANDLER)));
		assertFalse(MixinReport.works("ClientPacketListenerMixin", target("somethingElse")), "merged, but never called");
	}

	@Test
	void anAccessorWorksOnceItIsApplied() {
		assertTrue(MixinReport.works("BossHealthOverlayAccessor", new ClassNode()));
		assertFalse(MixinReport.works("SomeOtherMixin", new ClassNode()));
	}

	@Test
	void whatIsMissingIsNamedByWhatItReads() {
		assertEquals(List.of("action bar packet", "boss bars", "font changes", "terminal board", "themed title screen", "themed title screen's fade", "themed buttons", "themed title screen's copyright line", "themed pause menu", "themed containers", "themed containers' labels and filler panes", "themed player inventory", "themed tooltips", "themed crafting table, furnaces and brewing stand", "themed anvil and smithing table", "themed anvil's name box and error", "themed enchanting table", "themed villager trading", "themed smithing table's error", "themed grindstone", "themed stonecutter", "themed menu screens' backdrop", "themed lists", "themed text fields", "themed sliders", "themed scrollbars", "themed screen titles", "themed buttons' press"),
				MixinReport.missing(Set.of()));
		assertEquals(List.of("boss bars", "font changes", "terminal board", "themed title screen", "themed title screen's fade", "themed buttons", "themed title screen's copyright line", "themed pause menu", "themed containers", "themed containers' labels and filler panes", "themed player inventory", "themed tooltips", "themed crafting table, furnaces and brewing stand", "themed anvil and smithing table", "themed anvil's name box and error", "themed enchanting table", "themed villager trading", "themed smithing table's error", "themed grindstone", "themed stonecutter", "themed menu screens' backdrop", "themed lists", "themed text fields", "themed sliders", "themed scrollbars", "themed screen titles", "themed buttons' press"),
				MixinReport.missing(Set.of("ClientPacketListenerMixin")));
		assertEquals(List.of(), MixinReport.missing(MixinReport.mixins()));
	}

	@Test
	void aLazyHookCountsOnlyOnceItsClassIsLoaded() {
		Set<String> eager = Set.of("ClientPacketListenerMixin", "BossHealthOverlayAccessor", "FontManagerMixin", "GuiSetScreenMixin", "TitleScreenMixin", "AbstractWidgetAccessor", "AbstractButtonMixin", "PlainTextButtonMixin", "PauseScreenMixin", "ContainerBackgroundMixin", "AbstractContainerScreenMixin", "ScreenBackgroundMixin", "MouseHandlerAccessor");
		assertEquals(List.of(), MixinReport.missing(eager, eager), "tooltips never drawn: not missing");
		assertEquals(List.of("themed tooltips"), MixinReport.missing(eager, Set.of("TooltipRenderUtilMixin")), "applied but not working");
		assertEquals(List.of("boss bars"), MixinReport.missing(Set.of("ClientPacketListenerMixin", "FontManagerMixin", "GuiSetScreenMixin", "TitleScreenMixin", "AbstractWidgetAccessor", "AbstractButtonMixin", "PlainTextButtonMixin", "PauseScreenMixin", "ContainerBackgroundMixin", "AbstractContainerScreenMixin", "ScreenBackgroundMixin", "MouseHandlerAccessor"), Set.of()), "an eager hook is missing even unapplied");
	}
}
