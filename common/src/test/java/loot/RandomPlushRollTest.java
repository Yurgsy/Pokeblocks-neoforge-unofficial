package loot;

import net.yurgsy.yup.config.YupConfig;
import net.yurgsy.yup.item.PlushRarity;
import net.yurgsy.yup.item.YupItemData;
import net.yurgsy.yup.item.RarityScoreCalculator;
import net.yurgsy.yup.item.RarityScoreCalculator.ScoredVariant;
import net.yurgsy.yup.item.loot.PlushLootCandidates;
import net.yurgsy.yup.item.loot.PlushLootCandidates.PlushCandidate;
import net.yurgsy.yup.item.loot.PlushLootRolls;
import net.yurgsy.yup.item.loot.LootTableItemMap;
import net.yurgsy.yup.item.loot.RandomPlushFunction;
import net.yurgsy.yup.plush.ModelFlag;
import net.yurgsy.yup.registry.PlushRegistry;
import net.minecraft.core.component.DataComponents;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.util.RandomSource;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import java.util.*;
import java.util.stream.Collectors;

import static org.junit.jupiter.api.Assertions.*;

/**
 * The selection behind {@code pokeblocks:random_doll}: the parameter-less roll
 * is the chest-injection distribution, {@code rarity} / {@code group} / {@code pokemon} narrow it as
 * documented, the shiny upgrade only produces real variants, and the config's {@code excluded_dolls}
 * ({@link LootTestSupport#EXCLUDED_PLUSH}) is respected everywhere.
 */
class RandomPlushRollTest {

	private static final int ROLLS = 2_000;

	@BeforeAll
	static void setUp() throws Exception {
		LootTestSupport.setUp();
	}

	private static Set<String> plushOf(Collection<PlushCandidate> candidates) {
		return candidates.stream().map(PlushCandidate::plush).collect(Collectors.toSet());
	}

	@Test
	void configExclusionReachesTheConfigHook() {
		assertTrue(YupConfig.isPlushExcludedFromLoot(LootTestSupport.EXCLUDED_PLUSH, EnumSet.noneOf(ModelFlag.class)),
				"the test config's excluded_dolls must be consulted by isDollExcludedFromLoot");
		assertTrue(PlushRegistry.isRegistered(LootTestSupport.EXCLUDED_PLUSH), "sanity: the excluded doll is a real registered doll");
	}

	@Test
	void defaultRollIsTheChestInjectionDistribution() {
		List<PlushCandidate> candidates = PlushLootRolls.plushCandidates(Optional.empty(), Optional.empty(), List.of());
		assertFalse(candidates.isEmpty());

		// Independent re-derivation of what LootTableItemMap used to compute inline.
		Set<ModelFlag> excludedFlags = YupConfig.getExcludedLootFlags();
		Map<String, Integer> expected = new HashMap<>();
		for (ScoredVariant variant : RarityScoreCalculator.computeAllVariants(excludedFlags)) {
			if (variant.rarity() == PlushRarity.NONE) continue;
			if (YupConfig.isPlushExcludedFromLoot(variant.plush(), variant.flags())) continue;
			if (variant.plush().equals(LootTestSupport.GROUPED_PLUSH)) continue; // routed to the named group
			expected.put(variant.plush() + variant.flags(), Math.max(1, (int) (variant.weight() * 100)));
		}
		Map<String, Integer> actual = new HashMap<>();
		for (PlushCandidate candidate : candidates) {
			assertEquals(LootTableItemMap.DEFAULT_GROUP, candidate.group());
			actual.put(candidate.plush() + candidate.flags(), candidate.weight());
		}
		assertEquals(expected, actual);

		Set<String> plush = plushOf(candidates);
		assertFalse(plush.contains(LootTestSupport.EXCLUDED_PLUSH), "config-excluded doll must not be in the default pool");
		assertFalse(plush.contains(LootTestSupport.GROUPED_PLUSH), "a group-routed doll must leave the default pool");
		assertTrue(candidates.stream().noneMatch(c -> c.flags().contains(ModelFlag.GIGANTIC)), "config excluded_flags apply");
		assertTrue(candidates.stream().noneMatch(c -> c.rarity() == PlushRarity.NONE));

		// And it is the same list LootTableItemMap now builds its doll entries from.
		assertEquals(candidates, PlushLootCandidates.plushes(excludedFlags).stream()
				.filter(c -> c.group().equals(LootTableItemMap.DEFAULT_GROUP)).toList());
	}

	@Test
	void groupParameterSelectsTheNamedPool() {
		List<PlushCandidate> candidates = PlushLootRolls.plushCandidates(Optional.empty(), Optional.of(LootTestSupport.TEST_GROUP), List.of());
		assertFalse(candidates.isEmpty());
		assertEquals(Set.of(LootTestSupport.GROUPED_PLUSH), plushOf(candidates));

		assertTrue(PlushLootRolls.plushCandidates(Optional.empty(), Optional.of("no_such_group"), List.of()).isEmpty());
	}

	@Test
	void rarityParameterIsHonoured() {
		for (PlushRarity rarity : List.of(PlushRarity.COMMON, PlushRarity.LEGENDARY, PlushRarity.SHINY)) {
			List<PlushCandidate> candidates = PlushLootRolls.plushCandidates(Optional.of(rarity), Optional.empty(), List.of());
			assertFalse(candidates.isEmpty(), "expected some " + rarity + " dolls");
			assertTrue(candidates.stream().allMatch(c -> c.rarity() == rarity), rarity + " filter leaked other tiers");

			RandomSource random = RandomSource.create(7);
			for (int i = 0; i < ROLLS; i++) {
				PlushCandidate pick = PlushLootRolls.rollPlush(random, candidates, 0f).orElseThrow();
				assertEquals(rarity, pick.rarity());
			}
		}
	}

	@Test
	void plushListIsHonouredAndStillFilteredByExclusions() {
		List<String> wanted = List.of("Applin", LootTestSupport.EXCLUDED_PLUSH, LootTestSupport.GROUPED_PLUSH, "not_a_real_doll");
		List<PlushCandidate> candidates = PlushLootRolls.plushCandidates(Optional.empty(), Optional.empty(), wanted);

		Set<String> plush = plushOf(candidates);
		assertTrue(plush.contains("applin"), "listed dolls are matched case-insensitively");
		assertTrue(plush.contains(LootTestSupport.GROUPED_PLUSH), "an explicit list reaches dolls routed to a named group");
		assertFalse(plush.contains(LootTestSupport.EXCLUDED_PLUSH), "an explicit list cannot bypass the config exclusion");
		assertEquals(Set.of("applin", LootTestSupport.GROUPED_PLUSH), plush);

		RandomSource random = RandomSource.create(11);
		Set<String> seen = new HashSet<>();
		for (int i = 0; i < ROLLS; i++) {
			PlushCandidate pick = PlushLootRolls.rollPlush(random, candidates, 0f).orElseThrow();
			assertNotEquals(LootTestSupport.EXCLUDED_PLUSH, pick.plush());
			seen.add(pick.plush());
		}
		assertEquals(plush, seen, "every listed eligible doll should be rolled within " + ROLLS + " rolls");

		assertTrue(PlushLootRolls.rollPlush(random, PlushLootRolls.plushCandidates(Optional.empty(), Optional.empty(),
				List.of(LootTestSupport.EXCLUDED_PLUSH)), 0f).isEmpty(), "nothing to roll when every listed doll is excluded");
	}

	@Test
	void weightedPickFollowsTheWeights() {
		List<PlushCandidate> candidates = PlushLootRolls.plushCandidates(Optional.empty(), Optional.empty(), List.of("applin"));
		PlushCandidate plain = candidates.stream().filter(c -> c.flags().isEmpty()).findFirst().orElseThrow();
		PlushCandidate shiny = candidates.stream().filter(c -> c.flags().equals(EnumSet.of(ModelFlag.SHINY))).findFirst().orElseThrow();
		assertTrue(plain.weight() > shiny.weight(), "sanity: the plain doll is the likelier one");

		RandomSource random = RandomSource.create(3);
		int plainHits = 0;
		int total = 20_000;
		for (int i = 0; i < total; i++) {
			if (PlushLootRolls.rollPlush(random, List.of(plain, shiny), 0f).orElseThrow() == plain) plainHits++;
		}
		double expected = (double) plain.weight() / (plain.weight() + shiny.weight());
		assertEquals(expected, (double) plainHits / total, 0.03, "observed plain share should track the weight ratio");
	}

	@Test
	void shinyChanceUpgradesOnlyToRealEligibleVariants() {
		PlushCandidate plainApplin = PlushLootRolls.plushCandidates(Optional.empty(), Optional.empty(), List.of("applin")).stream()
				.filter(c -> c.flags().isEmpty()).findFirst().orElseThrow();

		RandomSource random = RandomSource.create(5);
		for (int i = 0; i < 50; i++) {
			PlushCandidate pick = PlushLootRolls.rollPlush(random, List.of(plainApplin), 1f).orElseThrow();
			assertEquals("applin", pick.plush());
			assertEquals(EnumSet.of(ModelFlag.SHINY), pick.flags(), "shiny_chance=1 must upgrade a doll that ships a shiny texture");
			assertEquals(PlushRarity.SHINY, pick.rarity(), "the upgraded candidate carries the shiny variant's own tier/weight");
		}
		for (int i = 0; i < 50; i++) {
			assertEquals(plainApplin, PlushLootRolls.rollPlush(random, List.of(plainApplin), 0f).orElseThrow(), "shiny_chance=0 never upgrades");
		}

		// The excluded doll's shiny form is not eligible either, so a (hypothetical) plain pick of it would stay plain.
		PlushCandidate excluded = new PlushCandidate(LootTestSupport.EXCLUDED_PLUSH, EnumSet.noneOf(ModelFlag.class), PlushRarity.COMMON, 100, "");
		assertTrue(PlushLootRolls.shinyCounterpart(excluded).isEmpty(), "the shiny upgrade must respect the exclusion hook too");
	}

	@Test
	void rolledTagIsTheCanonicalPlushTag() {
		PlushCandidate pick = PlushLootRolls.rollPlush(RandomSource.create(9),
				PlushLootRolls.plushCandidates(Optional.empty(), Optional.empty(), List.of()), 0f).orElseThrow();
		CompoundTag tag = YupItemData.plushTag(pick.plush(), pick.flags());
		assertEquals(YupItemData.blockEntityId("pokedoll"), tag.getString(YupItemData.KEY_ID));
		assertEquals(pick.plush(), tag.getString(YupItemData.KEY_PLUSH));
		for (ModelFlag flag : ModelFlag.values()) {
			assertEquals(pick.flags().contains(flag), tag.contains(flag.getTagName()), "only true flags are written: " + flag);
		}
	}

	@Test
	void functionLeavesOtherItemsUntouched() {
		RandomPlushFunction function = new RandomPlushFunction(List.of(), Optional.empty(), Optional.empty(), List.of(), 0f);
		ItemStack stick = new ItemStack(Items.STICK, 3);
		// No conditions, so the (null) loot context is never consulted for a non-doll stack.
		ItemStack result = function.apply(stick, null);
		assertSame(stick, result);
		assertNull(result.get(DataComponents.BLOCK_ENTITY_DATA));
		assertEquals(3, result.getCount());
	}
}
