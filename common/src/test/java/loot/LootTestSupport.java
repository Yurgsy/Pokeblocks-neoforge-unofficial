package loot;

import dev.mrshawn.pokeblocks.config.PokeblocksConfig;
import dev.mrshawn.pokeblocks.item.DollRarityAcquisitionDivisors;
import dev.mrshawn.pokeblocks.item.DollRarityIgnoredFlags;
import dev.mrshawn.pokeblocks.item.DollRarityOverrides;
import dev.mrshawn.pokeblocks.item.loot.LootGroupConfig;
import net.minecraft.SharedConstants;
import net.minecraft.server.Bootstrap;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

/**
 * Shared set-up for the loot API tests: boots the vanilla registries (so {@code ItemStack}s and the
 * loot codecs work) and loads the rarity/loot-group config from a temp server dir whose
 * {@code loot_groups.json} routes {@link #GROUPED_POKEMON} into {@link #TEST_GROUP} and whose
 * {@code config.toml} excludes {@link #EXCLUDED_POKEMON} from loot.
 * <p>
 * The mod's own item registry is NOT available here (there is no loader platform in unit tests, and
 * the vanilla registries are frozen after bootstrap), which is why the loot classes keep their
 * selection and matching logic reachable without a pokedoll {@code ItemStack}.
 */
final class LootTestSupport {

	/** A named loot group defined by the test {@code loot_groups.json}. */
	static final String TEST_GROUP = "test_group";
	/** The doll routed into {@link #TEST_GROUP} (all of its variants). */
	static final String GROUPED_POKEMON = "chikorita";
	/** A real doll the test {@code config.toml} keeps out of loot ({@code [loot] excluded_dolls}). */
	static final String EXCLUDED_POKEMON = "luvdisc";

	private static boolean ready;

	private LootTestSupport() {}

	static synchronized void setUp() throws IOException {
		if (ready) return;

		SharedConstants.tryDetectVersion();
		Bootstrap.bootStrap();

		Path serverDir = Files.createTempDirectory("pokeblocks-loot-api-test");
		Path configDir = serverDir.resolve("config").resolve("Pokeblocks");
		Files.createDirectories(configDir);
		Files.writeString(configDir.resolve("loot_groups.json"), """
				{
				  "groups": {
				    "%s": {
				      "loot_tables": ["minecraft:chests/test_only"],
				      "dolls": ["%s"]
				    }
				  }
				}
				""".formatted(TEST_GROUP, GROUPED_POKEMON));
		// Missing keys are filled in with their defaults by initialize (patchMissingKeys).
		Files.writeString(configDir.resolve("config.toml"), """
				[loot]
				excluded_dolls = [
				  "%s"
				]
				""".formatted(EXCLUDED_POKEMON));

		DollRarityOverrides.initialize(serverDir);
		DollRarityIgnoredFlags.initialize(serverDir);
		DollRarityAcquisitionDivisors.initialize(serverDir);
		LootGroupConfig.initialize(serverDir);
		PokeblocksConfig.initialize(serverDir);
		ready = true;
	}
}
