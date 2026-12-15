package net.yurgsy.yup.plush;

import net.yurgsy.yup.item.PlushRarity;

import java.util.Arrays;
import java.util.HashSet;
import java.util.Set;
import java.util.stream.Collectors;

public enum ModelFlag {

	/**
	 * tagName - the compound tag key to store this flag
	 * textureSuffix - the suffix to append to texture names when this flag is present (needed due to uv mapping differences for some variants {i think?})
	 * modelSuffix - the suffix to append to model (geo.json) names when this flag is present (used for model variants)
	 * sortOrder - the order in which to sort flags when building display names (lower numbers come first)
	 * rarity - the rarity this flag contributes to the doll (if any). This is used for automatic rarity calculation based on flags
	 * exclusionGroup - flags sharing the same non-null group are mutually exclusive (e.g. MALE and FEMALE)
	 */
	GIGANTIC("gigantic", "", "", -1, PlushRarity.GIGANTIC, null),
	SHINY("shiny", "_shiny", "", 0, PlushRarity.SHINY, null),
	FAMILY("family", "_family", "_family", 1, PlushRarity.NONE, null),
	ANIMATED("animated", "_animated", "_animated", 2, PlushRarity.NONE, null),
	POSED("posed", "_posed", "_posed", 3, PlushRarity.NONE, null),
	NETHERITE("netherite", "_netherite", "", 4, PlushRarity.NONE, null),
	ZENITH("zenith", "_zenith", "_zenith", 5, PlushRarity.NONE, null),
	NOICE("noice", "_noice", "_noice", 6, PlushRarity.NONE, null),
	SPIKY("spiky", "_spiky", "_spiky", 7, PlushRarity.NONE, null),
	EARED("eared",  "_eared", "_eared", 8, PlushRarity.NONE, null),
	MALE("male", "_male", "", 9, PlushRarity.NONE, "gender"),
	FEMALE("female",  "_female", "", 10, PlushRarity.NONE, "gender"),
	PHONY("phony", "_phony", "_phony", 11, PlushRarity.NONE, "antique"),
	ANTIQUE("antique", "_antique", "_antique", 12, PlushRarity.NONE, "antique"),;

	private final String tagName;
	private final String textureSuffix;
	private final String modelSuffix;
	private final int sortOrder;
	private final PlushRarity rarity;
	private final String exclusionGroup;

	ModelFlag(String tagName, String textureSuffix, String modelSuffix, int sortOrder, PlushRarity rarity, String exclusionGroup) {
		this.tagName = tagName;
		this.textureSuffix = textureSuffix;
		this.modelSuffix = modelSuffix;
		this.sortOrder = sortOrder;
		this.rarity = rarity;
		this.exclusionGroup = exclusionGroup;
	}

	public int getSortOrder() {
		return sortOrder;
	}

	/**
	 * The NBT tag key used to store this flag on CompoundTag objects.
	 */
	public String getTagName() {
		return tagName;
	}

	/**
	 * Suffix to append to texture names when this flag is present.
	 * GIGANTIC does not affect resource names (only scale), so it returns an empty string.
	 */
	public String getTextureSuffix() {
		return textureSuffix;
	}

	/**
	 * Suffix to append to model (geo.json) names when this flag is present.
	 * Only ANIMATED and POSED affect geo.json names per the specification.
	 */
	public String getModelSuffix() {
		return modelSuffix;
	}

	/** Whether this flag changes which geo/animation file a plushie uses (it appears in those file names). */
	public boolean affectsModel() {
		return !modelSuffix.isEmpty();
	}

	/** Whether this flag changes which texture a plushie uses (it appears in texture file names). */
	public boolean affectsTexture() {
		return !textureSuffix.isEmpty();
	}

	public PlushRarity getRarity() {
		return rarity;
	}

	/**
	 * Returns the exclusion group for this flag, or null if it belongs to no group.
	 * Flags sharing the same non-null exclusion group are mutually exclusive
	 * and cannot appear together in a valid combination.
	 */
	public String getExclusionGroup() {
		return exclusionGroup;
	}

	/**
	 * Checks whether a set of flags contains any mutually exclusive conflicts.
	 * Returns true if two or more flags in the set share the same exclusion group.
	 */
	public static boolean hasExclusionConflict(Set<ModelFlag> flags) {
		Set<String> seenGroups = new HashSet<>();
		for (ModelFlag flag : flags) {
			if (flag.exclusionGroup != null) {
				if (!seenGroups.add(flag.exclusionGroup)) {
					return true;
				}
			}
		}
		return false;
	}

	/**
	 * Looks up a ModelFlag by its tag name (case-insensitive).
	 * Returns null if no match.
	 */
	public static ModelFlag fromTagName(String tagName) {
		return Arrays.stream(ModelFlag.values())
				.filter(flag -> flag.getTagName().equalsIgnoreCase(tagName))
				.findFirst()
				.orElse(null);
	}

	/**
	 * Returns a comma-separated string of all valid tag names, for error messages.
	 */
	public static String allTagNames() {
		return Arrays.stream(values())
				.map(ModelFlag::getTagName)
				.collect(Collectors.joining(", "));
	}

}