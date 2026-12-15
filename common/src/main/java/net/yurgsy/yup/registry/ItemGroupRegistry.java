package net.yurgsy.yup.registry;

import net.yurgsy.yup.Yup;
import net.yurgsy.yup.config.YupConfig;
import net.yurgsy.yup.constants.ModSettings;
import net.yurgsy.yup.item.IncompleteFeatureItem;
import net.yurgsy.yup.item.YupItemData;
import net.yurgsy.yup.item.RarityScoreCalculator;
import net.yurgsy.yup.item.custom.CustomDecorationItem;
import net.yurgsy.yup.item.custom.DecorativeItem;
import net.yurgsy.yup.item.custom.PlushItem;
import net.yurgsy.yup.plush.ModelFlag;
import net.yurgsy.yup.plush.PlushData;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.ItemStack;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Supplier;

public final class ItemGroupRegistry {
	private ItemGroupRegistry() {}

	public static void init() {}

	/**
	 * Orders dolls most-common-first (rarest last); ties broken alphabetically by species.
	 * Shared by the Regular and Gigantics tabs so both keep identical rarity sorting.
	 */
	private static final Comparator<ItemStack> BY_RARITY = (a, b) -> {
		String plushA = PlushItem.getPlushIdFromStack(a);
		String plushB = PlushItem.getPlushIdFromStack(b);
		Set<ModelFlag> flagsA = PlushItem.getFlagsFromStack(a);
		Set<ModelFlag> flagsB = PlushItem.getFlagsFromStack(b);

		double chanceA = RarityScoreCalculator.computeChance(plushA, flagsA);
		double chanceB = RarityScoreCalculator.computeChance(plushB, flagsB);

		// Higher chance = more common = comes first; same rarity sorts alphabetically by species.
		int cmp = Double.compare(chanceB, chanceA);
		if (cmp != 0) return cmp;
		return plushA.compareTo(plushB);
	};

	/**
	 * Collects every doll variant across all registered pokemon, keeps only those whose GIGANTIC
	 * state matches {@code gigantic}, and sorts the result by rarity. This is the mod's single
	 * definition of "every valid doll variant": the creative tabs and the JEI plugin both use it.
	 */
	public static List<ItemStack> sortedPlushes(boolean gigantic) {
		List<ItemStack> plushes = new ArrayList<>();
		for (Map.Entry<String, PlushData> plush : PlushRegistry.ALL_PLUSHES.entrySet()) {
			for (ItemStack stack : PlushItem.getAllMutations(plush.getKey(), plush.getValue())) {
				if (PlushItem.getFlagsFromStack(stack).contains(ModelFlag.GIGANTIC) == gigantic) {
					plushes.add(stack);
				}
			}
		}
		plushes.sort(BY_RARITY);
		return plushes;
	}

	/** Every valid doll variant: the regular dolls (rarity-sorted) followed by the gigantic ones. */
	public static List<ItemStack> allPlushes() {
		List<ItemStack> plushes = new ArrayList<>(sortedPlushes(false));
		plushes.addAll(sortedPlushes(true));
		return plushes;
	}

	// Tabs are displayed in alphabetical order of their registry id (not registration order), so the
	// ids carry a numeric prefix (1/2/3) to force the desired bar order: Regular, Gigantics, Misc.

	// Tab 1 — regular (non-gigantic) dolls, sorted by rarity.
	public static final Supplier<CreativeModeTab> REGULAR_TAB = Yup.COMMON_PLATFORM.registerCreativeModeTab("pokeblocks_1_regular", () -> Yup.COMMON_PLATFORM.newCreativeTabBuilder()
			.title(Component.translatable("itemgroup." + Yup.MOD_ID + ".regular"))
			.icon(() -> PlushItem.createPlush("calyrex", ModelFlag.ANIMATED))
			.displayItems((enabledFeatures, entries) -> sortedPlushes(false).forEach(entries::accept))
			.build());

	// Tab 2 — gigantic doll variants, sorted by rarity.
	public static final Supplier<CreativeModeTab> GIGANTICS_TAB = Yup.COMMON_PLATFORM.registerCreativeModeTab("pokeblocks_2_gigantics", () -> Yup.COMMON_PLATFORM.newCreativeTabBuilder()
			.title(Component.translatable("itemgroup." + Yup.MOD_ID + ".gigantics"))
			.icon(() -> PlushItem.createPlush("calyrex", ModelFlag.GIGANTIC, ModelFlag.ANIMATED))
			.displayItems((enabledFeatures, entries) -> sortedPlushes(true).forEach(entries::accept))
			.build());

	// Tab 3 — everything else: decorative blocks and the compendium.
	public static final Supplier<CreativeModeTab> MISC_TAB = Yup.COMMON_PLATFORM.registerCreativeModeTab("pokeblocks_3_misc", () -> Yup.COMMON_PLATFORM.newCreativeTabBuilder()
			.title(Component.translatable("itemgroup." + Yup.MOD_ID + ".misc"))
			.icon(() -> PlushItem.createPlush("doncheadle"))
			.displayItems((enabledFeatures, entries) -> {
				// Custom decorations (generic data-driven block) — one stack per discovered id.
				// The seeded default id is a fallback placeholder, not a real decoration, so it's skipped.
				for (String decoration : CustomDecorationRegistry.ALL_CUSTOM_DECORATIONS) {
					if (decoration.equals(ModSettings.DEFAULT_DECORATION)) continue;
					entries.accept(CustomDecorationItem.createDecoration(decoration));
				}
				// Decorative blocks — every flag variant (shiny, gigantic, …), default NBT only
				for (DecorativeRegistry.DecorativeEntry entry : DecorativeRegistry.ALL_ENTRIES) {
					String blockEntityId = YupItemData.blockEntityId(entry.definition().id());
					for (ItemStack variant : DecorativeItem.getAllVariants(entry.item().get(), blockEntityId, entry.definition())) {
						entries.accept(variant);
					}
				}
				// Compendium book (incomplete: hidden unless show_incomplete_items is on)
				acceptIfShown(entries, new ItemStack(ItemRegistry.COMPENDIUM_ITEM.get()));
			})
			.build());

	/**
	 * Adds a stack to the creative tab, but skips items flagged {@link IncompleteFeatureItem} unless
	 * {@code [creative] show_incomplete_items} is enabled. Non-incomplete items are always added.
	 * Route new unfinished items through this.
	 */
	private static void acceptIfShown(CreativeModeTab.Output entries, ItemStack stack) {
		if (!(stack.getItem() instanceof IncompleteFeatureItem) || YupConfig.isShowIncompleteItems()) {
			entries.accept(stack);
		}
	}
}
