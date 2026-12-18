package loot;

import net.yurgsy.yup.config.YupConfig;
import net.yurgsy.yup.item.PlushRarityAcquisitionDivisors;
import net.yurgsy.yup.item.PlushRarityIgnoredFlags;
import net.yurgsy.yup.item.PlushRarityOverrides;
import net.yurgsy.yup.item.loot.LootGroupConfig;
import net.yurgsy.yup.item.loot.PlushLootCandidates;
import net.minecraft.SharedConstants;
import net.minecraft.server.Bootstrap;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

/**
 * Shared set-up for the loot API tests: boots the vanilla registries (so {@code ItemStack}s and the
 * loot codecs work) and loads the rarity/loot-group config from a temp server dir whose
 * {@code loot_groups.json} routes {@link #GROUPED_PLUSH} into {@link #TEST_GROUP} and whose
 * {@code config.toml} excludes {@link #EXCLUDED_PLUSH} from loot.
 * <p>
 * The mod's own item registry is NOT available here (there is no loader platform in unit tests, and
 * the vanilla registries are frozen after bootstrap), which is why the loot classes keep their
 * selection and matching logic reachable without a pokedoll {@code ItemStack}.
 */
final class LootTestSupport {

	/** A named loot group defined by the test {@code loot_groups.json}. */
	static final String TEST_GROUP = "test_group";
	/** The doll routed into {@link #TEST_GROUP} (all of its variants). */
	static final String GROUPED_PLUSH = "chikorita";
	/** A real doll the test {@code config.toml} keeps out of loot ({@code [loot] excluded_plushes}). */
	static final String EXCLUDED_PLUSH = "luvdisc";

	private static boolean ready;

	private LootTestSupport() {}

	static synchronized void setUp() throws IOException {
		if (ready) return;

		SharedConstants.tryDetectVersion();
		Bootstrap.bootStrap();

		Path serverDir = Files.createTempDirectory("yup-loot-api-test");
		Path configDir = serverDir.resolve("config").resolve("yup");
		Files.createDirectories(configDir);
		Files.writeString(configDir.resolve("loot_groups.json"), """
				{
				  "groups": {
				    "%s": {
				      "loot_tables": ["minecraft:chests/test_only"],
				      "plushes": ["%s"]
				    }
				  }
				}
				""".formatted(TEST_GROUP, GROUPED_PLUSH));
		// Missing keys are filled in with their defaults by initialize (patchMissingKeys).
		Files.writeString(configDir.resolve("config.toml"), """
				[loot]
				excluded_plushes = [
				  "%s"
				]
				""".formatted(EXCLUDED_PLUSH));

		PlushRarityOverrides.initialize(serverDir);
		PlushRarityIgnoredFlags.initialize(serverDir);
		PlushRarityAcquisitionDivisors.initialize(serverDir);
		LootGroupConfig.initialize(serverDir);
		YupConfig.initialize(serverDir);
		// Another test may have filled the candidate cache under a different config.
		PlushLootCandidates.invalidate();
		ready = true;
	}
}
