package item;

import net.yurgsy.yup.item.PlushRarity;
import net.yurgsy.yup.item.PlushRarityAcquisitionDivisors;
import net.yurgsy.yup.item.PlushRarityIgnoredFlags;
import net.yurgsy.yup.item.PlushRarityOverrides;
import net.yurgsy.yup.item.PlushDescriptionOverrides;
import net.yurgsy.yup.item.PlushNameOverrides;
import net.yurgsy.yup.item.RarityWeightConfig;
import net.yurgsy.yup.item.ServerOverrides;
import net.yurgsy.yup.plush.ModelFlag;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Path;
import java.util.EnumSet;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.*;

/**
 * The pack-borne server override snapshot: while a snapshot is applied, every override holder
 * answers from the SERVER's values (remote replaces local — including absence); clearing it
 * restores local behavior. Also proves the server-side export → client-side parse roundtrip using
 * the real bundled config defaults.
 */
class ServerOverridesTest {

	@TempDir
	Path serverDir;

	@AfterEach
	void tearDown() {
		ServerOverrides.clear();
	}

	@Test
	void appliedSnapshotReplacesLocalAnswers() {
		String json = """
				{
				  "format": 1,
				  "plush_rarity": ["testmon legendary", "othermon shiny rare"],
				  "rarity_acquisition_divisors": ["testmon 4"],
				  "ignored_rarity_flags": ["noice", "testmon shiny"],
				  "rarity_weights": {"common": 123, "legendary": 7},
				  "plush_names": ["somedoll Fancy Doll Name"],
				  "plush_descriptions": ["somedoll A description with spaces"]
				}
				""";
		ServerOverrides.applyJson(json);
		assertNotNull(ServerOverrides.current());

		assertEquals(PlushRarity.LEGENDARY, PlushRarityOverrides.getOverride("testmon", EnumSet.noneOf(ModelFlag.class)));
		assertEquals(PlushRarity.RARE, PlushRarityOverrides.getOverride("othermon", EnumSet.of(ModelFlag.SHINY)));
		assertNull(PlushRarityOverrides.getOverride("unlisted", EnumSet.noneOf(ModelFlag.class)),
				"a key absent on the server must resolve as absent, whatever local files say");

		assertEquals(4, PlushRarityAcquisitionDivisors.getAcquisitionDivisor("testmon", EnumSet.noneOf(ModelFlag.class)));
		assertEquals(1, PlushRarityAcquisitionDivisors.getAcquisitionDivisor("othermon", EnumSet.noneOf(ModelFlag.class)));

		Set<ModelFlag> ignored = PlushRarityIgnoredFlags.getIgnoredFlags("testmon");
		assertTrue(ignored.contains(ModelFlag.NOICE), "blanket rule applies to every pokemon");
		assertTrue(ignored.contains(ModelFlag.SHINY), "pokemon-specific rule applies");
		assertEquals(Set.of(ModelFlag.NOICE), PlushRarityIgnoredFlags.getIgnoredFlags("othermon"));

		assertEquals(123, RarityWeightConfig.getWeight(PlushRarity.COMMON));
		assertEquals(123, PlushRarity.COMMON.getWeight(), "DollRarity.getWeight must honor the snapshot even uninitialized");
		assertEquals(7, PlushRarity.LEGENDARY.getWeight());
		assertEquals(PlushRarity.EPIC.getDefaultWeight(), PlushRarity.EPIC.getWeight(),
				"weights absent from the snapshot fall back to defaults");

		assertEquals("Fancy Doll Name", PlushNameOverrides.getOverride("somedoll"));
		assertEquals("A description with spaces", PlushDescriptionOverrides.getOverride("somedoll"));
		assertNull(PlushNameOverrides.getOverride("otherdoll"));
	}

	@Test
	void clearRestoresLocalBehavior() {
		ServerOverrides.applyJson("{\"format\":1,\"plush_rarity\":[\"testmon legendary\"]}");
		assertEquals(PlushRarity.LEGENDARY, PlushRarityOverrides.getOverride("testmon", EnumSet.noneOf(ModelFlag.class)));

		ServerOverrides.clear();
		assertNull(ServerOverrides.current());
		assertNull(PlushRarityOverrides.getOverride("testmon", EnumSet.noneOf(ModelFlag.class)));
	}

	@Test
	void malformedJsonKeepsPreviousState() {
		ServerOverrides.applyJson("{\"format\":1,\"plush_rarity\":[\"testmon legendary\"]}");
		ServerOverrides.applyJson("this is not json {{{");
		assertNotNull(ServerOverrides.current(), "a malformed document must not wipe the active snapshot");
		assertEquals(PlushRarity.LEGENDARY, PlushRarityOverrides.getOverride("testmon", EnumSet.noneOf(ModelFlag.class)));
	}

	@Test
	void oversizedDocumentIsRejectedAndKeepsPreviousState() {
		ServerOverrides.applyJson("{\"format\":1,\"plush_rarity\":[\"testmon legendary\"]}");
		// A hostile server pack could carry an enormous override document; it must be dropped by the
		// size guard before we allocate a parse tree, leaving the active snapshot intact.
		String huge = "{\"plush_rarity\":[" + "\"a b\",".repeat(ServerOverrides.MAX_JSON_CHARS / 3) + "\"c d\"]}";
		assertTrue(huge.length() > ServerOverrides.MAX_JSON_CHARS);
		ServerOverrides.applyJson(huge);
		assertNotNull(ServerOverrides.current(), "an oversized document must not wipe the active snapshot");
		assertEquals(PlushRarity.LEGENDARY, PlushRarityOverrides.getOverride("testmon", EnumSet.noneOf(ModelFlag.class)));
	}

	@Test
	void deeplyNestedDocumentIsContainedAndKeepsPreviousState() {
		ServerOverrides.applyJson("{\"format\":1,\"plush_rarity\":[\"testmon legendary\"]}");
		// Deeply nested JSON makes a recursive-descent parser overflow the stack (a StackOverflowError,
		// which is NOT an Exception). applyJson must catch it and keep the previous snapshot rather than
		// letting it escape into the client's resource-reload thread.
		String nested = "[".repeat(50_000) + "]".repeat(50_000);
		assertDoesNotThrow(() -> ServerOverrides.applyJson(nested));
		assertNotNull(ServerOverrides.current(), "a pathological document must not wipe the active snapshot");
		assertEquals(PlushRarity.LEGENDARY, PlushRarityOverrides.getOverride("testmon", EnumSet.noneOf(ModelFlag.class)));
	}

	@Test
	void nullLiteralDocumentKeepsPreviousState() {
		ServerOverrides.applyJson("{\"format\":1,\"plush_rarity\":[\"testmon legendary\"]}");
		ServerOverrides.applyJson("null"); // parses to a null tree — must be a no-op, not a wipe/NPE
		assertNotNull(ServerOverrides.current(), "a null document must not wipe the active snapshot");
		assertEquals(PlushRarity.LEGENDARY, PlushRarityOverrides.getOverride("testmon", EnumSet.noneOf(ModelFlag.class)));
	}

	@Test
	void exportRoundtripsThroughApply() {
		// Load the real bundled defaults into the holders (extracted into a throwaway server dir),
		// export them the way the pack builder does, then parse the export like a client would.
		PlushRarityOverrides.initialize(serverDir);
		PlushRarityIgnoredFlags.initialize(serverDir);
		PlushRarityAcquisitionDivisors.initialize(serverDir);
		PlushNameOverrides.initialize(serverDir);
		PlushDescriptionOverrides.initialize(serverDir);
		RarityWeightConfig.initialize(serverDir);

		// Snapshot a couple of LOCAL answers before applying the export as remote.
		PlushRarity localVenusaur = PlushRarityOverrides.getOverride("venusaur", EnumSet.noneOf(ModelFlag.class));
		assertNotNull(localVenusaur, "bundled plush_rarity.json is expected to configure venusaur");
		int localCommonWeight = RarityWeightConfig.getWeight(PlushRarity.COMMON);

		ServerOverrides.applyJson(ServerOverrides.buildJson());
		assertNotNull(ServerOverrides.current());

		assertEquals(localVenusaur, PlushRarityOverrides.getOverride("venusaur", EnumSet.noneOf(ModelFlag.class)),
				"export → parse must preserve rarity override entries");
		assertEquals(localCommonWeight, RarityWeightConfig.getWeight(PlushRarity.COMMON),
				"export → parse must preserve rarity weights");
	}
}
