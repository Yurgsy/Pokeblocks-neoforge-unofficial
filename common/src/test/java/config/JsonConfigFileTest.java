package config;

import net.yurgsy.yup.config.ConfigMergers;
import net.yurgsy.yup.config.ConfigProblems;
import net.yurgsy.yup.config.IdTextFormat;
import net.yurgsy.yup.config.JsonConfigFile;
import net.yurgsy.yup.config.JsonConfigFormat;
import net.yurgsy.yup.item.PlushRarity;
import net.yurgsy.yup.item.PlushRarityAcquisitionDivisors;
import net.yurgsy.yup.item.PlushRarityIgnoredFlags;
import net.yurgsy.yup.item.PlushRarityOverrides;
import net.yurgsy.yup.item.RarityWeightConfig;
import net.yurgsy.yup.item.loot.LootGroupConfig;
import net.yurgsy.yup.plush.ModelFlag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Map;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.*;

/** The shared JSON config loader: per-entry validation, broken-file handling and pack layering. */
class JsonConfigFileTest {

	@TempDir
	Path serverDir;

	@Test
	void mistypedFlagRejectsTheWholeEntry() throws Exception {
		ConfigProblems problems = ConfigProblems.silent();
		Map<String, PlushRarity> rarities = PlushRarityOverrides.FORMAT.parse(
				"[\"applin shinny legendary\", \"luvdisc rare\"]", problems);

		assertEquals(1, problems.skipped(), "the entry with the unknown flag is skipped");
		assertNull(rarities.get("applin"), "a typo must not turn into an entry for the base variant");
		assertEquals(PlushRarity.RARE, rarities.get("luvdisc"));
	}

	@Test
	void badValuesAndNonStringsAreSkippedIndividually() throws Exception {
		ConfigProblems problems = ConfigProblems.silent();
		Map<String, PlushRarity> rarities = PlushRarityOverrides.FORMAT.parse(
				"[\"applin mythic\", 42, \"applin\", \"Luvdisc Shiny RARE\"]", problems);

		assertEquals(3, problems.skipped());
		assertEquals(PlushRarity.RARE, rarities.get(PlushRarityOverrides.buildKey("luvdisc", Set.of(ModelFlag.SHINY))),
				"ids, flags and rarities are case-insensitive");

		Map<String, Integer> divisors = PlushRarityAcquisitionDivisors.FORMAT.parse(
				"[\"sinistea antique 0\", \"sinistea antique 12\"]", ConfigProblems.silent());
		assertEquals(12, divisors.get(PlushRarityOverrides.buildKey("sinistea", Set.of(ModelFlag.ANTIQUE))));
	}

	@Test
	void wrongShapeIsAFormatError() {
		assertThrows(JsonConfigFormat.FormatException.class,
				() -> PlushRarityOverrides.FORMAT.parse("{\"applin\": \"rare\"}", ConfigProblems.silent()));
		assertThrows(JsonConfigFormat.FormatException.class,
				() -> PlushRarityOverrides.FORMAT.parse("[\"unclosed", ConfigProblems.silent()));
	}

	@Test
	void weightsAcceptZeroAndSkipBadKeys() throws Exception {
		ConfigProblems problems = ConfigProblems.silent();
		Map<PlushRarity, Integer> weights = RarityWeightConfig.FORMAT.parse(
				"{\"_comment\": \"x\", \"common\": 0, \"rare\": \"lots\", \"epic\": -1, \"mythic\": 3, \"legendary\": 30}",
				problems);

		assertEquals(3, problems.skipped(), "rare (not a number), epic (negative) and mythic (not a tier)");
		assertEquals(0, weights.get(PlushRarity.COMMON), "0 is a valid weight: the tier never drops");
		assertEquals(30, weights.get(PlushRarity.LEGENDARY));
		assertFalse(weights.containsKey(PlushRarity.RARE));
	}

	@Test
	void ignoredFlagPacksAddToTheBase() throws Exception {
		PlushRarityIgnoredFlags.Format format = PlushRarityIgnoredFlags.FORMAT;
		PlushRarityIgnoredFlags.Rules base = format.parse("[\"eiscue noice\"]", ConfigProblems.silent());
		PlushRarityIgnoredFlags.Rules pack = format.parse("[\"eiscue shiny\", \"posed\"]", ConfigProblems.silent());
		PlushRarityIgnoredFlags.Rules merged = format.merge(base, pack);

		assertEquals(Set.of(ModelFlag.NOICE, ModelFlag.SHINY), merged.byPlush().get("eiscue"));
		assertEquals(Set.of(ModelFlag.POSED), merged.global());
	}

	@Test
	void brokenFileOnReloadKeepsThePreviousValues() throws Exception {
		Path file = configDir().resolve("test_names.json");
		Files.writeString(file, "[\"applin Apple Friend\"]");
		JsonConfigFile<Map<String, String>> names = new JsonConfigFile<>("test_names.json", new IdTextFormat("name"));
		names.initialize(serverDir);
		assertEquals("Apple Friend", names.get().get("applin"));

		Files.writeString(file, "[\"applin Typo\", ");
		assertFalse(names.reload(), "a broken file is reported");
		assertEquals("Apple Friend", names.get().get("applin"), "the previous values stay in effect");
	}

	@Test
	void problemsListSkippedEntriesAndUnusableFiles() throws Exception {
		Path file = configDir().resolve("test_rarity.json");
		Files.writeString(file, "[\"applin shinny legendary\", \"luvdisc rare\"]");
		JsonConfigFile<Map<String, PlushRarity>> rarity = new JsonConfigFile<>("test_rarity.json",
				PlushRarityOverrides.FORMAT);
		rarity.initialize(serverDir);

		assertEquals(1, rarity.problems().size());
		assertTrue(rarity.problems().get(0).contains("applin shinny legendary"), rarity.problems().get(0));

		Files.writeString(file, "[\"unclosed");
		assertFalse(rarity.reload());
		assertEquals(1, rarity.problems().size());
		assertTrue(rarity.problems().get(0).contains("kept the previous values"), rarity.problems().get(0));

		Files.writeString(file, "[\"luvdisc rare\"]");
		assertTrue(rarity.reload());
		assertTrue(rarity.problems().isEmpty(), "a clean reload clears the old problems");
	}

	@Test
	void brokenFileOnFirstLoadUsesTheBundledDefault() throws Exception {
		Files.writeString(configDir().resolve("plush_names.json"), "not json at all");
		JsonConfigFile<Map<String, String>> names = new JsonConfigFile<>("plush_names.json", new IdTextFormat("name"));
		names.initialize(serverDir);

		assertFalse(names.get().isEmpty(), "the bundled plush_names.json applies until the file is fixed");
	}

	@Test
	void packOverridesReplaceByKeyInLoadOrder() throws Exception {
		Files.writeString(configDir().resolve("test_names.json"), "[\"applin Apple\", \"luvdisc Heart\"]");
		Path packA = configDir().resolve("resourcepack").resolve("a_pack").resolve("yup").resolve("config");
		Path custom = configDir().resolve("resourcepack").resolve("custom").resolve("yup").resolve("config");
		Files.createDirectories(packA);
		Files.createDirectories(custom);
		Files.writeString(packA.resolve("test_names.json"), "[\"applin From Pack\", \"gura Shark\"]");
		Files.writeString(custom.resolve("test_names.json"), "[\"gura From Custom\"]");

		JsonConfigFile<Map<String, String>> names = new JsonConfigFile<>("test_names.json", new IdTextFormat("name"));
		names.initialize(serverDir);

		assertEquals("From Pack", names.get().get("applin"));
		assertEquals("Heart", names.get().get("luvdisc"));
		assertEquals("From Custom", names.get().get("gura"), "custom/ loads last and wins");
	}

	@Test
	void lootGroupPackReplacesAGroupByName() throws Exception {
		LootGroupConfig.Groups base = LootGroupConfig.FORMAT.parse("""
				{"groups": {
				  "dig": {"loot_tables": ["minecraft:archaeology/*"], "plushes": ["applin"]},
				  "keep": {"loot_tables": ["minecraft:chests/a"], "plushes": ["luvdisc"]}
				}}""", ConfigProblems.silent());
		ConfigProblems problems = ConfigProblems.silent();
		LootGroupConfig.Groups pack = LootGroupConfig.FORMAT.parse("""
				{"groups": {"dig": {"loot_tables": ["minecraft:chests/b"], "plushes": ["gura", "gura shinyy"]}}}""",
				problems);
		LootGroupConfig.Groups merged = LootGroupConfig.FORMAT.merge(base, pack);

		assertEquals(1, problems.skipped(), "the mistyped flag skips only that plush entry");
		assertEquals(Set.of("keep", "dig"), merged.byName().keySet());
		assertTrue(merged.byName().get("dig").get(0).containsPlush("gura", Set.of()));
		assertFalse(merged.byName().get("dig").get(0).containsPlush("applin", Set.of()), "the pack replaced the group");
	}

	@Test
	void mergeKeysIgnoreFlagOrder() {
		assertEquals(ConfigMergers.keyVariantAllButLast("snorunt animated family legendary"),
				ConfigMergers.keyVariantAllButLast("Snorunt  family animated epic"));
		assertEquals(ConfigMergers.keyVariantWhole("eiscue shiny noice"), ConfigMergers.keyVariantWhole("eiscue noice shiny"));
		assertNotEquals(ConfigMergers.keyVariantAllButLast("applin rare"), ConfigMergers.keyVariantAllButLast("applin shiny rare"));
	}

	private Path configDir() throws Exception {
		Path dir = serverDir.resolve("config").resolve("yup");
		Files.createDirectories(dir);
		return dir;
	}
}
