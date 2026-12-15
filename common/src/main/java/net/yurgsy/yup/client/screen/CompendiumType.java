package net.yurgsy.yup.client.screen;

import net.yurgsy.yup.client.renderer.item.PlushItemRenderer;
import net.yurgsy.yup.compendium.ClientCompendiumSync;
import net.yurgsy.yup.compendium.CompendiumKind;
import net.yurgsy.yup.compendium.CompendiumProgress;
import net.yurgsy.yup.compendium.CompendiumVariantKey;
import net.yurgsy.yup.item.custom.PlushItem;
import net.yurgsy.yup.plush.ModelFlag;
import net.yurgsy.yup.registry.PlushRegistry;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.EnumMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.TreeSet;

/**
 * The collections a compendium book can browse (only plushies for now). Everything type-specific about the shared
 * {@link CompendiumScreen}/{@link CompendiumDetailScreen} pair — which stacks to list, how to
 * identify one, what counts as collected, variants, silhouette toggling, descriptions — lives
 * here, so the screens themselves stay collection-agnostic.
 * <p>
 * Two granularities of identity: {@link #idOf} is the index-level id (doll species),
 * while {@link #progressKeyOf} is the exact progress key (doll species + flags).
 * Progress stores keys; the index derives species-level "collected" from them.
 */
public enum CompendiumType {

	DOLLS(CompendiumKind.DOLL) {
		@Override
		public Component title() {
			return Component.translatable("item.pokeblocks.compendium");
		}

		@Override
		public List<ItemStack> entries() {
			List<ItemStack> entries = new ArrayList<>();
			// Alphabetical species order keeps page contents stable between opens. Each species is
			// represented by its least-flagged VALID variant — species like Combee have no base
			// texture (gender is mandatory), so a bare no-flag stack would render broken.
			for (String species : new TreeSet<>(PlushRegistry.ALL_PLUSHES.keySet())) {
				List<ItemStack> variants = variantsOf(species);
				entries.add(variants.isEmpty()
						? PlushItem.createPlush(species, new EnumMap<>(ModelFlag.class))
						: variants.get(0));
			}
			return entries;
		}

		@Override
		public List<ItemStack> variantsOf(String id) {
			List<ItemStack> variants =
					PlushItem.getAllMutations(id, PlushRegistry.getPlushData(id));
			variants.sort(VARIANT_ORDER);
			return variants;
		}

		@Override
		public String idOf(ItemStack stack) {
			return PlushItem.getPlushIdFromStack(stack).toLowerCase(Locale.ROOT);
		}

		@Override
		public String progressKeyOf(ItemStack stack) {
			return PlushItem.compendiumKey(stack);
		}

		@Override
		boolean matches(ItemStack stack) {
			return stack.getItem() instanceof PlushItem;
		}

		@Override
		public void setSilhouette(boolean silhouette) {
			PlushItemRenderer.SILHOUETTE = silhouette;
		}

		@Override
		public boolean hasHideableBox() {
			return false;
		}

		@Override
		public Component lockedText() {
			return Component.translatable("screen.pokeblocks.compendium.locked.doll");
		}

		@Override
		public Component descriptionFor(String id) {
			// Same source as the item tooltip's flavor text; plushies without one get the generic line.
			String custom = PlushItem.description(id);
			return custom != null
					? Component.literal(custom)
					: Component.translatable("screen.pokeblocks.compendium.description.doll");
		}
	};

	/**
	 * Orders a species' valid doll variants for display and representative-picking: plain forms
	 * first, then shiny, then gigantic, fewer flags before more, canonical key last so the order
	 * is fully deterministic.
	 */
	private static final Comparator<ItemStack> VARIANT_ORDER = Comparator
			.comparing((ItemStack stack) -> PlushItem.getFlagsFromStack(stack).contains(ModelFlag.GIGANTIC))
			.thenComparing(stack -> PlushItem.getFlagsFromStack(stack).contains(ModelFlag.SHINY))
			.thenComparing(stack -> PlushItem.getFlagsFromStack(stack).size())
			.thenComparing(PlushItem::compendiumKey);

	private final CompendiumKind kind;

	CompendiumType(CompendiumKind kind) {
		this.kind = kind;
	}

	/** The collection this book browses, as the progress store and add-ons know it. */
	public CompendiumKind kind() {
		return kind;
	}

	public abstract Component title();

	/** One representative stack per registered entry, in stable display order. */
	public abstract List<ItemStack> entries();

	/** All valid variant stacks of one entry, display-ordered; empty for variant-less collections. */
	public abstract List<ItemStack> variantsOf(String id);

	/** The lower-case index-level id of a stack (doll species, flags ignored). */
	public abstract String idOf(ItemStack stack);

	/** The exact progress key of a stack (doll species + flags). */
	public abstract String progressKeyOf(ItemStack stack);

	/** Whether an inventory stack belongs to this collection. */
	abstract boolean matches(ItemStack stack);

	/** Flips the shared item renderer between textured and solid-silhouette drawing. */
	public abstract void setSilhouette(boolean silhouette);

	/** Whether this collection's models have a display case the detail page can hide. */
	public abstract boolean hasHideableBox();

	/** Right-page body text for an entry the player hasn't discovered. */
	public abstract Component lockedText();

	/** Right-page body text for a discovered entry. */
	public abstract Component descriptionFor(String id);

	/**
	 * Every exact progress key the player has: the server-synced discovery snapshot (when one is
	 * live for this connection) plus keys derived from the inventory right now. The scan keeps the
	 * book useful on servers too old to send the payload and fills the sync round-trip gap.
	 */
	public Set<String> collectedKeys(Player player) {
		Set<String> keys = CompendiumCollection.fromInventory(player, this);
		CompendiumProgress synced = ClientCompendiumSync.current();
		if (synced != null) {
			keys.addAll(synced.ids(kind));
		}
		return keys;
	}

	/** Index-level collected ids derived from {@link #collectedKeys}: any variant counts. */
	public Set<String> collectedIds(Player player) {
		Set<String> ids = new HashSet<>();
		for (String key : collectedKeys(player)) {
			ids.add(CompendiumVariantKey.speciesOf(key));
		}
		return ids;
	}
}
