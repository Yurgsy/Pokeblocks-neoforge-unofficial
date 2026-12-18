package net.yurgsy.yup;

import net.yurgsy.yup.item.RarityScoreCalculator;
import net.yurgsy.yup.item.loot.DecorativeLootCandidates;
import net.yurgsy.yup.item.loot.PlushLootCandidates;
import net.yurgsy.yup.item.loot.YupLootRegistry;
import net.yurgsy.yup.platform.YupPlatform;
import net.yurgsy.yup.interaction.PlushInteractions;
import net.yurgsy.yup.recipe.YupRecipeSerializers;
import net.yurgsy.yup.registry.*;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.ServiceLoader;

public final class Yup {

	public static final String MOD_ID = "yup";
	public static final Logger LOGGER = LoggerFactory.getLogger(MOD_ID);

	public static final YupPlatform COMMON_PLATFORM = ServiceLoader.load(YupPlatform.class).findFirst().orElseThrow();

	/**
	 * Drops every cache derived from the config and the plush registry: the loot candidates rolled by
	 * {@code yup:random_plush} (and so by chests) and the tooltip total-weight cache. Call after a
	 * config reload or after plushes were registered.
	 */
	public static void invalidateLootCaches() {
		PlushLootCandidates.invalidate();
		DecorativeLootCandidates.invalidate();
		RarityScoreCalculator.invalidateTotalWeightCache();
	}

	public static void doRegistrations() {
		PlushRegistry.init();
		CustomDecorationRegistry.init();
		BlockRegistry.init();
		DecorativeRegistry.init();
		EntityRegistry.init();
		BlockEntityRegistry.init();
		ItemRegistry.init();
		ItemGroupRegistry.init();
		SoundRegistry.init();
		YupRecipeSerializers.init();
		YupLootRegistry.init();
		PlushInteractions.init();
	}
}
