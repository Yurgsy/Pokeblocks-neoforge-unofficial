package registry;

import dev.mrshawn.pokeblocks.pokemon.ModelFlag;
import dev.mrshawn.pokeblocks.pokemon.PlushNames;
import org.junit.jupiter.api.Test;

import java.util.EnumSet;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.*;

/** The {@code pokedoll_<id>__<flags>} file-name scheme: building, parsing and upgrading old names. */
class PlushNamesTest {

	@Test
	void suffixListsFlagsAlphabeticallyAfterADoubleUnderscore() {
		assertEquals("", PlushNames.suffix(Set.of()));
		assertEquals("__shiny", PlushNames.suffix(EnumSet.of(ModelFlag.SHINY)));
		assertEquals("__animated_family_shiny",
				PlushNames.suffix(EnumSet.of(ModelFlag.SHINY, ModelFlag.FAMILY, ModelFlag.ANIMATED)));
		assertEquals("__shiny_squeak", PlushNames.suffix(EnumSet.of(ModelFlag.SHINY), PlushNames.SQUEAK));
		assertEquals("__squeak", PlushNames.suffix(Set.of(), PlushNames.SQUEAK));
	}

	@Test
	void modelSuffixKeepsOnlyShapeFlags() {
		assertEquals("__family", PlushNames.modelSuffix(EnumSet.of(ModelFlag.FAMILY, ModelFlag.SHINY, ModelFlag.GIGANTIC)));
		assertEquals("", PlushNames.modelSuffix(EnumSet.of(ModelFlag.SHINY, ModelFlag.MALE, ModelFlag.NETHERITE)));
	}

	@Test
	void parseSplitsIdFlagsAndMarker() {
		PlushNames.Parsed base = PlushNames.parse("applin_basket");
		assertNotNull(base);
		assertEquals("applin_basket", base.id(), "single underscores belong to the id");
		assertTrue(base.flags().isEmpty());
		assertNull(base.marker());

		PlushNames.Parsed variant = PlushNames.parse("snorunt__animated_family_shiny");
		assertNotNull(variant);
		assertEquals("snorunt", variant.id());
		assertEquals(EnumSet.of(ModelFlag.ANIMATED, ModelFlag.FAMILY, ModelFlag.SHINY), variant.flags());

		PlushNames.Parsed squeak = PlushNames.parse("bellibolt__shiny_squeak_3");
		assertNotNull(squeak);
		assertEquals("squeak_3", squeak.marker());
		assertTrue(PlushNames.isSqueakMarker(squeak.marker()));

		PlushNames.Parsed state = PlushNames.parse("amongsans1015__state_1");
		assertNotNull(state);
		assertEquals("state_1", state.marker());
	}

	@Test
	void parseRejectsMalformedNames() {
		assertNull(PlushNames.parse("__morph"), "empty id");
		assertNull(PlushNames.parse("x__sparkly"), "unknown flag");
		assertNull(PlushNames.parse("x__gigantic"), "gigantic never appears in file names");
		assertNull(PlushNames.parse("x__squeak_shiny"), "the marker must be last");
		assertNull(PlushNames.parse("x__state"), "state needs a number");
	}

	@Test
	void canonicalBodyReordersFlags() {
		PlushNames.Parsed parsed = PlushNames.parse("eiscue__shiny_noice");
		assertNotNull(parsed);
		assertEquals("eiscue__noice_shiny", parsed.canonicalBody());
	}

	@Test
	void oldNamesUpgradeToTheCurrentScheme() {
		assertEquals("pokedoll_eiscue__noice_shiny_texture.png",
				PlushNames.upgradeLegacyFileName("pokedoll_eiscue_noice_shiny_texture.png"));
		assertEquals("pokedoll_snorunt__animated_family_shiny_texture.png",
				PlushNames.upgradeLegacyFileName("pokedoll_snorunt_shiny_family_animated_texture.png"));
		assertEquals("pokedoll_calyrex__animated.animation.json",
				PlushNames.upgradeLegacyFileName("pokedoll_calyrex_animated.animation.json"));
		assertEquals("pokedoll_bellibolt__shiny_squeak_1_texture.png",
				PlushNames.upgradeLegacyFileName("pokedoll_bellibolt_shiny_squeak_1_texture.png"));
		assertEquals("pokedoll_x__squeak.png", PlushNames.upgradeLegacyFileName("pokedoll_x_squeak.png"));

		// Already current, flagless, or not a plushie file: unchanged.
		assertEquals("pokedoll_x__shiny_texture.png", PlushNames.upgradeLegacyFileName("pokedoll_x__shiny_texture.png"));
		assertEquals("pokedoll_applin_basket.geo.json", PlushNames.upgradeLegacyFileName("pokedoll_applin_basket.geo.json"));
		assertEquals("pokemon_trophy_texture.png", PlushNames.upgradeLegacyFileName("pokemon_trophy_texture.png"));
	}
}
