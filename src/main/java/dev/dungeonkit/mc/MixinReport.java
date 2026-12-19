package dev.dungeonkit.mc;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import org.objectweb.asm.tree.AbstractInsnNode;
import org.objectweb.asm.tree.ClassNode;
import org.objectweb.asm.tree.MethodInsnNode;
import org.objectweb.asm.tree.MethodNode;
import org.spongepowered.asm.mixin.extensibility.IMixinConfigPlugin;
import org.spongepowered.asm.mixin.extensibility.IMixinInfo;

/**
 * Knows which of our mixins really took hold. They are optional, so after a game update, or beside another mod, one can
 * be skipped without a word and what it reads just stops coming. Named as the plugin in {@code dungeonkit.mixins.json};
 * lives outside the mixin package, whose classes can't be used as normal ones.
 */
public final class MixinReport implements IMixinConfigPlugin {
	/**
	 * @param reads   what the player loses without it
	 * @param handler the injected method the game has to call, or "" when being applied is enough
	 * @param lazy    goes into a class the game loads only when it needs it (one screen, the first tooltip): until then
	 *                not being applied is not a failure, but once applied it has to work
	 */
	private record Hook(String reads, String handler, boolean lazy) {
		Hook(String reads, String handler) {
			this(reads, handler, false);
		}
	}

	/** By mixin class name, in the order they are reported. */
	private static final Map<String, Hook> HOOKS = new LinkedHashMap<>();

	static {
		HOOKS.put("ClientPacketListenerMixin", new Hook("action bar packet", "dungeonkit$onActionBar"));
		HOOKS.put("BossHealthOverlayAccessor", new Hook("boss bars", ""));
		HOOKS.put("FontManagerMixin", new Hook("font changes", "dungeonkit$onFontChange"));
		HOOKS.put("GuiSetScreenMixin", new Hook("terminal board", "dungeonkit$board"));
		// Its backdrop is a WrapOperation, which the game calls through a method handle, not by name: the wordmark's plain
		// inject stands for the whole mixin.
		HOOKS.put("TitleScreenMixin", new Hook("themed title screen", "dungeonkit$wordmark"));
		HOOKS.put("AbstractWidgetAccessor", new Hook("themed title screen's fade", ""));
		HOOKS.put("AbstractButtonMixin", new Hook("themed buttons", "dungeonkit$face"));
		HOOKS.put("PlainTextButtonMixin", new Hook("themed title screen's copyright line", "dungeonkit$footer"));
		HOOKS.put("PauseScreenMixin", new Hook("themed pause menu", "dungeonkit$window"));
		HOOKS.put("ContainerBackgroundMixin", new Hook("themed containers", "dungeonkit$frame"));
		HOOKS.put("AbstractContainerScreenMixin", new Hook("themed containers' labels and filler panes", "dungeonkit$filler"));
		HOOKS.put("InventoryScreenMixin", new Hook("themed player inventory", "dungeonkit$craftingLabel", true));
		HOOKS.put("TooltipRenderUtilMixin", new Hook("themed tooltips", "dungeonkit$tooltip", true));
		HOOKS.put("MachineScreenMixin", new Hook("themed crafting table, furnaces and brewing stand", "dungeonkit$machine", true));
		HOOKS.put("ItemCombinerScreenMixin", new Hook("themed anvil and smithing table", "dungeonkit$combiner", true));
		HOOKS.put("AnvilScreenMixin", new Hook("themed anvil's name box and error", "dungeonkit$nameBox", true));
		HOOKS.put("EnchantmentScreenMixin", new Hook("themed enchanting table", "dungeonkit$enchanting", true));
		HOOKS.put("MerchantScreenMixin", new Hook("themed villager trading", "dungeonkit$merchant", true));
		HOOKS.put("SmithingScreenMixin", new Hook("themed smithing table's error", "dungeonkit$smithingError", true));
		HOOKS.put("GrindstoneScreenMixin", new Hook("themed grindstone", "dungeonkit$grindstone", true));
		HOOKS.put("StonecutterScreenMixin", new Hook("themed stonecutter", "dungeonkit$stonecutter", true));
		HOOKS.put("ScreenBackgroundMixin", new Hook("themed menu screens' backdrop", "dungeonkit$menuBackdrop"));
		HOOKS.put("AbstractSelectionListMixin", new Hook("themed lists", "dungeonkit$listWell", true));
		HOOKS.put("EditBoxMixin", new Hook("themed text fields", "dungeonkit$field", true));
		HOOKS.put("SliderMixin", new Hook("themed sliders", "dungeonkit$sliderHandle", true));
		HOOKS.put("ScrollbarMixin", new Hook("themed scrollbars", "dungeonkit$scrollbar", true));
		HOOKS.put("StringWidgetMixin", new Hook("themed screen titles", "dungeonkit$screenTitle", true));
		HOOKS.put("MouseHandlerAccessor", new Hook("themed buttons' press", ""));
	}

	/** Classes may be loaded on any thread. */
	private static final Set<String> WORKING = ConcurrentHashMap.newKeySet();
	/** Applied to at least one class, working or not. */
	private static final Set<String> APPLIED = ConcurrentHashMap.newKeySet();

	/** What can't be read. Only means something in a world, when the game has loaded the classes the mixins go into. */
	public static List<String> missing() {
		return missing(WORKING, APPLIED);
	}

	/** As if every class had been loaded. */
	static List<String> missing(Set<String> working) {
		return missing(working, HOOKS.keySet());
	}

	static List<String> missing(Set<String> working, Set<String> applied) {
		List<String> out = new ArrayList<>();
		HOOKS.forEach((mixin, hook) -> {
			if (working.contains(mixin)) return;
			if (!hook.lazy() || applied.contains(mixin)) out.add(hook.reads());
		});
		return out;
	}

	static Set<String> mixins() {
		return HOOKS.keySet();
	}

	@Override
	public void postApply(String targetClassName, ClassNode target, String mixinClassName, IMixinInfo info) {
		String mixin = mixinClassName.substring(mixinClassName.lastIndexOf('.') + 1);
		APPLIED.add(mixin);
		if (works(mixin, target)) WORKING.add(mixin);
	}

	/** An injection that found no place leaves its method in the class, but nothing calls it. */
	static boolean works(String mixin, ClassNode target) {
		Hook hook = HOOKS.get(mixin);
		if (hook == null) return false;
		if (hook.handler().isEmpty()) return true;
		for (MethodNode method : target.methods) {
			for (AbstractInsnNode insn : method.instructions) {
				// Mixin puts a prefix of its own before the name.
				if (insn instanceof MethodInsnNode call && call.name.endsWith(hook.handler())) return true;
			}
		}
		return false;
	}
}
