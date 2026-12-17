package net.yurgsy.yup.item;

import net.yurgsy.yup.item.custom.PlushItem;
import net.yurgsy.yup.plush.ModelFlag;
import net.minecraft.ChatFormatting;
import net.minecraft.world.item.ItemStack;

import java.util.Collection;
import java.util.Comparator;
import java.util.Set;

public enum PlushRarity {

	NONE("", ChatFormatting.RESET, 0, 5),
	COMMON("Common", ChatFormatting.WHITE, 2, 500),
	UNCOMMON("Uncommon", ChatFormatting.GREEN, 3, 300),
	RARE("Rare", ChatFormatting.AQUA, 4, 150),
	EPIC("Epic", ChatFormatting.DARK_PURPLE, 5, 70),
	LEGENDARY("Legendary", ChatFormatting.RED, 6, 30),
	SHINY("Shiny", ChatFormatting.GOLD, 7, 5),
	GIGANTIC("Gigantic", ChatFormatting.LIGHT_PURPLE, 8, 0);

	private final String displayName;
	private final ChatFormatting formatting;
	private final int sortOrder;
	private final int weight;

	PlushRarity(String displayName, ChatFormatting formatting, int sortOrder, int weight) {
		this.displayName = displayName;
		this.formatting = formatting;
		this.sortOrder = sortOrder;
		this.weight = weight;
	}

	public String getDisplayName() {
		return displayName;
	}

	public ChatFormatting getFormatting() {
		return formatting;
	}

	public int getSortOrder() {
		return sortOrder;
	}

	/**
	 * The loot weight: the server's snapshot on a client connected to a server, else the local
	 * {@code rarity_weights.json} (its bundled default when no server has loaded one), else the
	 * built-in {@link #getDefaultWeight()}.
	 */
	public int getWeight() {
		return RarityWeightConfig.getWeight(this);
	}

	/**
	 * Gets the hardcoded default weight (for reference/fallback)
	 */
	public int getDefaultWeight() {
		return weight;
	}

	public static PlushRarity getHighestRarity(Collection<ModelFlag> flags) {
		return flags.stream()
				.map(ModelFlag::getRarity)
				.max(Comparator.comparingInt(PlushRarity::getSortOrder))
				.orElse(NONE);
	}

	/**
	 * A plush stack's rarity tier, resolved exactly as loot does (see
	 * {@link RarityScoreCalculator#resolvedRarity}): the {@code plush_rarity.json} override, else the
	 * highest flag tier after ignored flags are removed, else {@link #COMMON}.
	 */
	public static PlushRarity getRarity(ItemStack stack) {
		String plush = PlushItem.getPlushIdFromStack(stack);
		Set<ModelFlag> flags = PlushItem.getFlagsFromStack(stack);
		return RarityScoreCalculator.resolvedRarity(plush, flags);
	}

}