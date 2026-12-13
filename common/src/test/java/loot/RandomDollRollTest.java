package loot;

import dev.mrshawn.pokeblocks.config.PokeblocksConfig;
import dev.mrshawn.pokeblocks.item.DollRarity;
import dev.mrshawn.pokeblocks.item.PokeblocksItemData;
import dev.mrshawn.pokeblocks.item.RarityScoreCalculator;
import dev.mrshawn.pokeblocks.item.RarityScoreCalculator.DollVariant;
import dev.mrshawn.pokeblocks.item.loot.DollLootCandidates;
import dev.mrshawn.pokeblocks.item.loot.DollLootCandidates.DollCandidate;
import dev.mrshawn.pokeblocks.item.loot.DollLootCandidates.FigurineCandidate;
import dev.mrshawn.pokeblocks.item.loot.DollLootRolls;
import dev.mrshawn.pokeblocks.item.loot.LootTableItemMap;
import dev.mrshawn.pokeblocks.item.loot.RandomDollFunction;
import dev.mrshawn.pokeblocks.pokemon.ModelFlag;
import dev.mrshawn.pokeblocks.registry.PokemonRegistry;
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
 * The selection behind {@code pokeblocks:random_doll} / {@code random_figurine}: the parameter-less roll
 * is the chest-injection distribution, {@code rarity} / {@code group} / {@code pokemon} narrow it as
 * documented, the shiny upgrade only produces real variants, and the config's {@code excluded_dolls}
 * ({@link LootTestSupport#EXCLUDED_POKEMON}) is respected everywhere.
 */
class RandomDollRollTest {

	private static final int ROLLS = 2_000;

	@BeforeAll
	static void setUp() throws Exception {
		LootTestSupport.setUp();
	}

	private static Set<String> pokemonOf(Collection<DollCandidate> candidates) {
		return candidates.stream().map(DollCandidate::pokemon).collect(Collectors.toSet());
	}

	@Test
	void configExclusionReachesTheConfigHook() {
		assertTrue(PokeblocksConfig.isDollExcludedFromLoot(LootTestSupport.EXCLUDED_POKEMON, EnumSet.noneOf(ModelFlag.class)),
				"the test config's excluded_dolls must be consulted by isDollExcludedFromLoot");
		assertTrue(PokemonRegistry.isRegistered(LootTestSupport.EXCLUDED_POKEMON), "sanity: the excluded doll is a real registered doll");
	}

	@Test
	void defaultRollIsTheChestInjectionDistribution() {
		List<DollCandidate> candidates = DollLootRolls.dollCandidates(Optional.empty(), Optional.empty(), List.of());
		assertFalse(candidates.isEmpty());

		// Independent re-derivation of what LootTableItemMap used to compute inline.
		Set<ModelFlag> excludedFlags = PokeblocksConfig.getExcludedLootFlags();
		Map<String, Integer> expected = new HashMap<>();
		for (DollVariant variant : RarityScoreCalculator.computeAllVariants(excludedFlags)) {
			if (variant.rarity() == DollRarity.NONE) continue;
			if (PokeblocksConfig.isDollExcludedFromLoot(variant.pokemon(), variant.flags())) continue;
			if (variant.pokemon().equals(LootTestSupport.GROUPED_POKEMON)) continue; // routed to the named group
			expected.put(variant.pokemon() + variant.flags(), Math.max(1, (int) (variant.weight() * 100)));
		}
		Map<String, Integer> actual = new HashMap<>();
		for (DollCandidate candidate : candidates) {
			assertEquals(LootTableItemMap.DEFAULT_GROUP, candidate.group());
			actual.put(candidate.pokemon() + candidate.flags(), candidate.weight());
		}
		assertEquals(expected, actual);

		Set<String> pokemon = pokemonOf(candidates);
		assertFalse(pokemon.contains(LootTestSupport.EXCLUDED_POKEMON), "config-excluded doll must not be in the default pool");
		assertFalse(pokemon.contains(LootTestSupport.GROUPED_POKEMON), "a group-routed doll must leave the default pool");
		assertTrue(candidates.stream().noneMatch(c -> c.flags().contains(ModelFlag.GIGANTIC)), "config excluded_flags apply");
		assertTrue(candidates.stream().noneMatch(c -> c.rarity() == DollRarity.NONE));

		// And it is the same list LootTableItemMap now builds its doll entries from.
		assertEquals(candidates, DollLootCandidates.dolls(excludedFlags).stream()
				.filter(c -> c.group().equals(LootTableItemMap.DEFAULT_GROUP)).toList());
	}

	@Test
	void groupParameterSelectsTheNamedPool() {
		List<DollCandidate> candidates = DollLootRolls.dollCandidates(Optional.empty(), Optional.of(LootTestSupport.TEST_GROUP), List.of());
		assertFalse(candidates.isEmpty());
		assertEquals(Set.of(LootTestSupport.GROUPED_POKEMON), pokemonOf(candidates));

		assertTrue(DollLootRolls.dollCandidates(Optional.empty(), Optional.of("no_such_group"), List.of()).isEmpty());
	}

	@Test
	void rarityParameterIsHonoured() {
		for (DollRarity rarity : List.of(DollRarity.COMMON, DollRarity.LEGENDARY, DollRarity.SHINY)) {
			List<DollCandidate> candidates = DollLootRolls.dollCandidates(Optional.of(rarity), Optional.empty(), List.of());
			assertFalse(candidates.isEmpty(), "expected some " + rarity + " dolls");
			assertTrue(candidates.stream().allMatch(c -> c.rarity() == rarity), rarity + " filter leaked other tiers");

			RandomSource random = RandomSource.create(7);
			for (int i = 0; i < ROLLS; i++) {
				DollCandidate pick = DollLootRolls.rollDoll(random, candidates, 0f).orElseThrow();
				assertEquals(rarity, pick.rarity());
			}
		}
	}

	@Test
	void pokemonListIsHonouredAndStillFilteredByExclusions() {
		List<String> wanted = List.of("Applin", LootTestSupport.EXCLUDED_POKEMON, LootTestSupport.GROUPED_POKEMON, "not_a_real_doll");
		List<DollCandidate> candidates = DollLootRolls.dollCandidates(Optional.empty(), Optional.empty(), wanted);

		Set<String> pokemon = pokemonOf(candidates);
		assertTrue(pokemon.contains("applin"), "listed dolls are matched case-insensitively");
		assertTrue(pokemon.contains(LootTestSupport.GROUPED_POKEMON), "an explicit list reaches dolls routed to a named group");
		assertFalse(pokemon.contains(LootTestSupport.EXCLUDED_POKEMON), "an explicit list cannot bypass the config exclusion");
		assertEquals(Set.of("applin", LootTestSupport.GROUPED_POKEMON), pokemon);

		RandomSource random = RandomSource.create(11);
		Set<String> seen = new HashSet<>();
		for (int i = 0; i < ROLLS; i++) {
			DollCandidate pick = DollLootRolls.rollDoll(random, candidates, 0f).orElseThrow();
			assertNotEquals(LootTestSupport.EXCLUDED_POKEMON, pick.pokemon());
			seen.add(pick.pokemon());
		}
		assertEquals(pokemon, seen, "every listed eligible doll should be rolled within " + ROLLS + " rolls");

		assertTrue(DollLootRolls.rollDoll(random, DollLootRolls.dollCandidates(Optional.empty(), Optional.empty(),
				List.of(LootTestSupport.EXCLUDED_POKEMON)), 0f).isEmpty(), "nothing to roll when every listed doll is excluded");
	}

	@Test
	void weightedPickFollowsTheWeights() {
		List<DollCandidate> candidates = DollLootRolls.dollCandidates(Optional.empty(), Optional.empty(), List.of("applin"));
		DollCandidate plain = candidates.stream().filter(c -> c.flags().isEmpty()).findFirst().orElseThrow();
		DollCandidate shiny = candidates.stream().filter(c -> c.flags().equals(EnumSet.of(ModelFlag.SHINY))).findFirst().orElseThrow();
		assertTrue(plain.weight() > shiny.weight(), "sanity: the plain doll is the likelier one");

		RandomSource random = RandomSource.create(3);
		int plainHits = 0;
		int total = 20_000;
		for (int i = 0; i < total; i++) {
			if (DollLootRolls.rollDoll(random, List.of(plain, shiny), 0f).orElseThrow() == plain) plainHits++;
		}
		double expected = (double) plain.weight() / (plain.weight() + shiny.weight());
		assertEquals(expected, (double) plainHits / total, 0.03, "observed plain share should track the weight ratio");
	}

	@Test
	void shinyChanceUpgradesOnlyToRealEligibleVariants() {
		DollCandidate plainApplin = DollLootRolls.dollCandidates(Optional.empty(), Optional.empty(), List.of("applin")).stream()
				.filter(c -> c.flags().isEmpty()).findFirst().orElseThrow();

		RandomSource random = RandomSource.create(5);
		for (int i = 0; i < 50; i++) {
			DollCandidate pick = DollLootRolls.rollDoll(random, List.of(plainApplin), 1f).orElseThrow();
			assertEquals("applin", pick.pokemon());
			assertEquals(EnumSet.of(ModelFlag.SHINY), pick.flags(), "shiny_chance=1 must upgrade a doll that ships a shiny texture");
			assertEquals(DollRarity.SHINY, pick.rarity(), "the upgraded candidate carries the shiny variant's own tier/weight");
		}
		for (int i = 0; i < 50; i++) {
			assertEquals(plainApplin, DollLootRolls.rollDoll(random, List.of(plainApplin), 0f).orElseThrow(), "shiny_chance=0 never upgrades");
		}

		// The excluded doll's shiny form is not eligible either, so a (hypothetical) plain pick of it would stay plain.
		DollCandidate excluded = new DollCandidate(LootTestSupport.EXCLUDED_POKEMON, EnumSet.noneOf(ModelFlag.class), DollRarity.COMMON, 100, "");
		assertTrue(DollLootRolls.shinyCounterpart(excluded).isEmpty(), "the shiny upgrade must respect the exclusion hook too");
	}

	@Test
	void figurineCandidatesComeFromRarityOverrides() {
		List<FigurineCandidate> all = DollLootRolls.figurineCandidates(Optional.empty(), Optional.empty(), List.of());
		assertFalse(all.isEmpty(), "doll_rarity.json gives at least one figurine a tier");
		assertTrue(all.stream().noneMatch(c -> c.rarity() == DollRarity.NONE));

		List<FigurineCandidate> epic = DollLootRolls.figurineCandidates(Optional.of(DollRarity.EPIC), Optional.empty(), List.of());
		assertTrue(epic.stream().allMatch(c -> c.rarity() == DollRarity.EPIC));

		List<FigurineCandidate> listed = DollLootRolls.figurineCandidates(Optional.empty(), Optional.empty(), List.of("doncheadle", "nobody"));
		assertEquals(List.of("doncheadle"), listed.stream().map(FigurineCandidate::figurine).toList());
		assertEquals("doncheadle", DollLootRolls.rollFigurine(RandomSource.create(1), listed).orElseThrow().figurine());
	}

	@Test
	void rolledTagIsTheCanonicalDollTag() {
		DollCandidate pick = DollLootRolls.rollDoll(RandomSource.create(9),
				DollLootRolls.dollCandidates(Optional.empty(), Optional.empty(), List.of()), 0f).orElseThrow();
		CompoundTag tag = PokeblocksItemData.pokedollTag(pick.pokemon(), pick.flags());
		assertEquals(PokeblocksItemData.blockEntityId("pokedoll"), tag.getString(PokeblocksItemData.KEY_ID));
		assertEquals(pick.pokemon(), tag.getString(PokeblocksItemData.KEY_POKEMON));
		for (ModelFlag flag : ModelFlag.values()) {
			assertEquals(pick.flags().contains(flag), tag.contains(flag.getTagName()), "only true flags are written: " + flag);
		}
	}

	@Test
	void functionLeavesOtherItemsUntouched() {
		RandomDollFunction function = new RandomDollFunction(List.of(), Optional.empty(), Optional.empty(), List.of(), 0f);
		ItemStack stick = new ItemStack(Items.STICK, 3);
		// No conditions, so the (null) loot context is never consulted for a non-doll stack.
		ItemStack result = function.apply(stick, null);
		assertSame(stick, result);
		assertNull(result.get(DataComponents.BLOCK_ENTITY_DATA));
		assertEquals(3, result.getCount());
	}
}
