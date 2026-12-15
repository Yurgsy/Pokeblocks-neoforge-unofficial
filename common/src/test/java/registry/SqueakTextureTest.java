package registry;

import net.yurgsy.yup.client.model.YupAssetResolver;
import net.yurgsy.yup.plush.ModelFlag;
import net.yurgsy.yup.plush.PlushData;
import net.yurgsy.yup.registry.PlushRegistry;
import org.junit.jupiter.api.Test;

import java.util.EnumSet;
import java.util.List;
import java.util.Set;
import java.util.function.Predicate;

import static org.junit.jupiter.api.Assertions.*;

/**
 * A squeak texture ({@code pokedoll_<name>__[<flags>_]squeak[_<n>]_texture.png}) replaces a doll's
 * regular texture while it is being squeaked, cycling one numbered frame per squeak. It re-skins a
 * variant that already exists, so it must never register as a doll or a flag variant of its own, and
 * it must be matched with the same most-specific-first flag ladder the regular texture uses.
 * <p>
 * Both halves are exercised without a Minecraft bootstrap: the registry scan is plain file-name
 * parsing, and {@link YupAssetResolver#resolveSqueakFramePaths} takes an existence predicate
 * in place of a {@code ResourceManager}.
 */
class SqueakTextureTest {

	private static final String TEX = "textures/block/";

	/** An existence probe backed by a fixed set of asset paths. */
	private static Predicate<String> pack(String... paths) {
		Set<String> present = Set.of(paths);
		return present::contains;
	}

	// --- Registry: squeak textures are not dolls or variants ------------------

	@Test
	void squeakTexturesDoNotRegisterPlushesOrVariants() {
		Set<String> models = Set.of("pokedoll_squeaktest.geo.json");
		Set<String> textures = Set.of(
				"pokedoll_squeaktest_texture.png",
				"pokedoll_squeaktest__squeak_texture.png",
				"pokedoll_squeaktest__squeak_1_texture.png",
				"pokedoll_squeaktest__squeak_2.png",
				// A squeak texture for a flag combination that has no regular texture must NOT
				// make that combination valid — it would offer a variant the game can't render.
				"pokedoll_squeaktest__zenith_squeak_texture.png");

		PlushRegistry.registerFromFileNames(models, textures, Set.of(), "unit-test");

		assertTrue(PlushRegistry.isRegistered("squeaktest"));
		assertFalse(PlushRegistry.isRegistered("squeaktest__squeak"), "a squeak texture is not a doll");

		PlushData data = PlushRegistry.getPlushData("squeaktest");
		assertNotNull(data);
		assertTrue(data.isValidCombination(EnumSet.noneOf(ModelFlag.class)), "the base variant still exists");
		assertFalse(data.isValidCombination(EnumSet.of(ModelFlag.ZENITH)),
				"a squeak-only flag combination must not become a valid variant");
	}

	@Test
	void squeakTextureNamesAreRecognizedButRealNamesAreNot() {
		assertTrue(PlushRegistry.isSqueakTexture("pikachu__squeak"));
		assertTrue(PlushRegistry.isSqueakTexture("pikachu__squeak_texture"));
		assertTrue(PlushRegistry.isSqueakTexture("pikachu__shiny_squeak_2_texture"));
		assertTrue(PlushRegistry.isSqueakTexture("pikachu__squeak_12"));
		// A doll whose own id merely contains "squeak" is a normal texture.
		assertFalse(PlushRegistry.isSqueakTexture("pikachu_squeaker_texture"));
		assertFalse(PlushRegistry.isSqueakTexture("pikachu_squeak_texture"), "no separator: squeak is part of the id");
		assertFalse(PlushRegistry.isSqueakTexture("pikachu__shiny_texture"));
	}

	// --- Resolution: numbering ------------------------------------------------

	@Test
	void numberedFramesResolveInOrderAndStopAtTheFirstGap() {
		List<String> frames = YupAssetResolver.resolveSqueakFramePaths("pikachu", Set.of(), pack(
				TEX + "pokedoll_pikachu__squeak_1_texture.png",
				TEX + "pokedoll_pikachu__squeak_2_texture.png",
				TEX + "pokedoll_pikachu__squeak_3_texture.png",
				// 4 is missing, so 5 is unreachable — the scan stops at the gap.
				TEX + "pokedoll_pikachu__squeak_5_texture.png"));

		assertEquals(List.of(
				TEX + "pokedoll_pikachu__squeak_1_texture.png",
				TEX + "pokedoll_pikachu__squeak_2_texture.png",
				TEX + "pokedoll_pikachu__squeak_3_texture.png"), frames);
	}

	@Test
	void numberedFramesWinOverTheUnnumberedFile() {
		List<String> frames = YupAssetResolver.resolveSqueakFramePaths("pikachu", Set.of(), pack(
				TEX + "pokedoll_pikachu__squeak_texture.png",
				TEX + "pokedoll_pikachu__squeak_1_texture.png",
				TEX + "pokedoll_pikachu__squeak_2_texture.png"));

		assertEquals(List.of(
				TEX + "pokedoll_pikachu__squeak_1_texture.png",
				TEX + "pokedoll_pikachu__squeak_2_texture.png"), frames);
	}

	@Test
	void aLoneUnnumberedFileIsUsedForEverySqueak() {
		List<String> frames = YupAssetResolver.resolveSqueakFramePaths("pikachu", Set.of(),
				pack(TEX + "pokedoll_pikachu__squeak_texture.png"));

		assertEquals(List.of(TEX + "pokedoll_pikachu__squeak_texture.png"), frames);
	}

	@Test
	void barePngIsAcceptedLikeEveryOtherTexture() {
		List<String> frames = YupAssetResolver.resolveSqueakFramePaths("pikachu", Set.of(),
				pack(TEX + "pokedoll_pikachu__squeak_1.png", TEX + "pokedoll_pikachu__squeak_2.png"));

		assertEquals(List.of(
				TEX + "pokedoll_pikachu__squeak_1.png",
				TEX + "pokedoll_pikachu__squeak_2.png"), frames);
	}

	@Test
	void noSqueakTextureResolvesToNothing() {
		assertTrue(YupAssetResolver.resolveSqueakFramePaths("pikachu", Set.of(),
				pack(TEX + "pokedoll_pikachu_texture.png")).isEmpty());
	}

	// --- Resolution: flag matching -------------------------------------------

	@Test
	void theMostSpecificFlagMatchWins() {
		Set<ModelFlag> flags = EnumSet.of(ModelFlag.SHINY, ModelFlag.ZENITH);
		List<String> frames = YupAssetResolver.resolveSqueakFramePaths("pikachu", flags, pack(
				TEX + "pokedoll_pikachu__squeak_texture.png",
				TEX + "pokedoll_pikachu__shiny_squeak_texture.png",
				TEX + "pokedoll_pikachu__shiny_zenith_squeak_texture.png"));

		assertEquals(List.of(TEX + "pokedoll_pikachu__shiny_zenith_squeak_texture.png"), frames);
	}

	@Test
	void flagsAreMatchedInAlphabeticalOrderOnly() {
		Set<ModelFlag> flags = EnumSet.of(ModelFlag.SHINY, ModelFlag.NOICE);
		List<String> frames = YupAssetResolver.resolveSqueakFramePaths("eiscue", flags,
				pack(TEX + "pokedoll_eiscue__noice_shiny_squeak_texture.png"));
		assertEquals(List.of(TEX + "pokedoll_eiscue__noice_shiny_squeak_texture.png"), frames);

		// Out-of-order names are not canonical and are never probed.
		assertTrue(YupAssetResolver.resolveSqueakFramePaths("eiscue", flags,
				pack(TEX + "pokedoll_eiscue__shiny_noice_squeak_texture.png")).isEmpty());
	}

	@Test
	void oneSharedSqueakTextureServesEveryVariant() {
		Set<ModelFlag> flags = EnumSet.of(ModelFlag.SHINY, ModelFlag.ZENITH);
		List<String> frames = YupAssetResolver.resolveSqueakFramePaths("pikachu", flags,
				pack(TEX + "pokedoll_pikachu__squeak_texture.png"));

		assertEquals(List.of(TEX + "pokedoll_pikachu__squeak_texture.png"), frames);
	}

	@Test
	void framesAreNeverMixedAcrossVariants() {
		// The shiny variant supplies its own 2-frame sequence; the base doll's 3 frames must not
		// be spliced onto the end of it.
		Set<ModelFlag> flags = EnumSet.of(ModelFlag.SHINY);
		List<String> frames = YupAssetResolver.resolveSqueakFramePaths("pikachu", flags, pack(
				TEX + "pokedoll_pikachu__shiny_squeak_1_texture.png",
				TEX + "pokedoll_pikachu__shiny_squeak_2_texture.png",
				TEX + "pokedoll_pikachu__squeak_1_texture.png",
				TEX + "pokedoll_pikachu__squeak_2_texture.png",
				TEX + "pokedoll_pikachu__squeak_3_texture.png"));

		assertEquals(List.of(
				TEX + "pokedoll_pikachu__shiny_squeak_1_texture.png",
				TEX + "pokedoll_pikachu__shiny_squeak_2_texture.png"), frames);
	}

	@Test
	void flagsThatDontAffectTexturesAreIgnored() {
		// GIGANTIC only scales the model; it never gets its own texture, squeak or otherwise.
		Set<ModelFlag> flags = EnumSet.of(ModelFlag.GIGANTIC);
		assertFalse(ModelFlag.GIGANTIC.affectsTexture());
		List<String> frames = YupAssetResolver.resolveSqueakFramePaths("pikachu", flags,
				pack(TEX + "pokedoll_pikachu__squeak_texture.png"));

		assertEquals(List.of(TEX + "pokedoll_pikachu__squeak_texture.png"), frames);
	}
}
