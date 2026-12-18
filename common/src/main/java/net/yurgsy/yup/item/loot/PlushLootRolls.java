package net.yurgsy.yup.item.loot;

import com.mojang.serialization.Codec;
import com.mojang.serialization.DataResult;
import net.yurgsy.yup.item.PlushRarity;
import net.yurgsy.yup.item.loot.PlushLootCandidates.LootCandidate;
import net.yurgsy.yup.item.loot.PlushLootCandidates.PlushCandidate;
import net.yurgsy.yup.plush.ModelFlag;
import net.yurgsy.yup.plush.PlushData;
import net.yurgsy.yup.recipe.YupIngredient;
import net.yurgsy.yup.registry.PlushRegistry;
import net.minecraft.util.RandomSource;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.EnumSet;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.Set;
import java.util.function.ToIntFunction;
import java.util.stream.Collectors;

/**
 * The selection logic behind the {@code yup:random_plush} loot function, kept apart from the
 * {@code LootItemFunction} wrapper so it can be unit-tested without a bootstrapped item registry.
 *
 * <h2>Filter semantics</h2>
 * <ul>
 *   <li>No parameters: the {@link PlushLootCandidates#DEFAULT_GROUP default pool}, the same weighted
 *       distribution the mod injects into chests (which also turns on decoratives).</li>
 *   <li>{@code group}: that {@code loot_groups.json} group's pool instead (a tiered group's pools are
 *       named {@code group:tier}).</li>
 *   <li>An explicit {@code plush} list replaces the group entirely: every eligible
 *       variant of the listed entries is a candidate wherever it is routed, still rarity-weighted.</li>
 *   <li>{@code rarity} then narrows whichever candidate set resulted to one resolved tier.</li>
 * </ul>
 * Eligibility always comes from {@link PlushLootCandidates}, so the config's excluded flags/dolls and
 * the add-on {@code excludesFromLoot} hook apply to every parameter combination — a pack cannot roll a
 * doll the server has kept out of loot.
 */
public final class PlushLootRolls {

	private PlushLootRolls() {}

	/** Codec for a {@link PlushRarity} tier by its lower-case name ({@code "rare"}, {@code "shiny"}, …). */
	public static final Codec<PlushRarity> RARITY_CODEC = Codec.STRING.comapFlatMap(
			name -> {
				for (PlushRarity rarity : PlushRarity.values()) {
					if (rarity.name().equalsIgnoreCase(name)) return DataResult.success(rarity);
				}
				return DataResult.error(() -> "Unknown plush rarity '" + name + "'. Valid rarities: "
						+ Arrays.stream(PlushRarity.values()).map(r -> r.name().toLowerCase(Locale.ROOT)).collect(Collectors.joining(", ")));
			},
			rarity -> rarity.name().toLowerCase(Locale.ROOT));

	/**
	 * Codec for a set of {@link ModelFlag}s written as a JSON list of tag names. Encodes in enum order
	 * so the same set always serialises identically.
	 */
	public static final Codec<Set<ModelFlag>> FLAG_SET_CODEC = YupIngredient.FLAG_CODEC.listOf().xmap(
			list -> list.isEmpty() ? EnumSet.noneOf(ModelFlag.class) : EnumSet.copyOf(list),
			set -> List.copyOf(set.isEmpty() ? EnumSet.noneOf(ModelFlag.class) : EnumSet.copyOf(set)));

	/** Plush candidates for a parameter combination; see the class docs for the semantics. */
	public static List<PlushCandidate> plushCandidates(Optional<PlushRarity> rarity, Optional<String> group, List<String> plush) {
		return filter(PlushLootCandidates.current(), rarity, group, plush);
	}

	/**
	 * The candidates in {@code all} that a parameter combination selects (see the class docs). Works
	 * the same for plushes and decoratives; a {@code plush} list matches decorative ids too.
	 */
	public static <C extends LootCandidate> List<C> filter(List<C> all, Optional<PlushRarity> rarity,
			Optional<String> group, List<String> plush) {
		List<C> result = new ArrayList<>();
		Set<String> wanted = lowerCase(plush);
		String wantedGroup = group.orElse(PlushLootCandidates.DEFAULT_GROUP);
		for (C candidate : all) {
			if (wanted.isEmpty() ? !candidate.group().equals(wantedGroup) : !wanted.contains(candidate.id())) continue;
			if (rarity.isPresent() && candidate.rarity() != rarity.get()) continue;
			result.add(candidate);
		}
		return result;
	}

	/**
	 * Rolls one plush: a rarity-weighted pick among {@code candidates}, then an independent
	 * {@code shinyChance} roll that upgrades the pick to its shiny counterpart when that counterpart
	 * exists. "Exists" means the plush ships a shiny texture for exactly that flag combination
	 * ({@link PlushData#isValidCombination}) <em>and</em> the shiny variant is itself an eligible loot
	 * candidate (not excluded by config or an add-on): the upgrade may not smuggle in a variant the
	 * plain roll could never produce. A pick that is already shiny is returned as is.
	 *
	 * @return the chosen variant, or empty when there is nothing to choose from
	 */
	public static Optional<PlushCandidate> rollPlush(RandomSource random, List<PlushCandidate> candidates, float shinyChance) {
		return roll(random, candidates, shinyChance).map(PlushCandidate.class::cast);
	}

	/**
	 * {@link #rollPlush} over plushes and decoratives together. The shiny upgrade applies to plush
	 * picks only.
	 */
	public static Optional<LootCandidate> roll(RandomSource random, List<? extends LootCandidate> candidates, float shinyChance) {
		LootCandidate pick = pickWeighted(random, candidates, LootCandidate::weight);
		if (pick == null) return Optional.empty();
		if (!(pick instanceof PlushCandidate plushPick) || shinyChance <= 0f
				|| plushPick.flags().contains(ModelFlag.SHINY) || random.nextFloat() >= shinyChance) {
			return Optional.of(pick);
		}
		return Optional.of(shinyCounterpart(plushPick).orElse(plushPick));
	}

	/**
	 * The eligible shiny variant with the same pokemon and the same other flags as {@code pick}, if the
	 * pokemon has one (see {@link #rollPlush}).
	 */
	public static Optional<PlushCandidate> shinyCounterpart(PlushCandidate pick) {
		PlushData data = PlushRegistry.getPlushData(pick.plush());
		if (data == null || !Boolean.TRUE.equals(data.modelFlags().get(ModelFlag.SHINY))) return Optional.empty();

		Set<ModelFlag> shinyFlags = EnumSet.noneOf(ModelFlag.class);
		shinyFlags.addAll(pick.flags());
		shinyFlags.add(ModelFlag.SHINY);
		if (!data.isValidCombination(shinyFlags)) return Optional.empty();

		// Look the shiny variant up in the eligible list rather than building it: that is what applies
		// the NONE-tier, excluded-flag and excluded-doll rules to the upgraded variant too.
		for (PlushCandidate candidate : PlushLootCandidates.current()) {
			if (candidate.plush().equals(pick.plush()) && candidate.flags().equals(shinyFlags)) {
				return Optional.of(candidate);
			}
		}
		return Optional.empty();
	}

	/**
	 * Weighted pick: the same "one roll over the summed weights" selection a {@code LootPool} performs
	 * over its weighted entries, so the function and the injected pool agree on the odds.
	 */
	static <T> T pickWeighted(RandomSource random, List<? extends T> candidates, ToIntFunction<? super T> weight) {
		if (candidates.isEmpty()) return null;
		long total = 0;
		for (T candidate : candidates) total += Math.max(0, weight.applyAsInt(candidate));
		if (total <= 0) return candidates.get(random.nextInt(candidates.size()));

		long roll = (long) (random.nextDouble() * total);
		for (T candidate : candidates) {
			roll -= Math.max(0, weight.applyAsInt(candidate));
			if (roll < 0) return candidate;
		}
		return candidates.get(candidates.size() - 1);
	}

	/** Lower-cases a JSON name list so it compares against the registries' lower-case keys. */
	static Set<String> lowerCase(List<String> names) {
		Set<String> result = new HashSet<>();
		for (String name : names) result.add(name.toLowerCase(Locale.ROOT));
		return result;
	}
}
