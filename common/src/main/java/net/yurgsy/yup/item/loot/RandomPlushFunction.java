package net.yurgsy.yup.item.loot;

import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.yurgsy.yup.YupLog;
import net.yurgsy.yup.item.PlushRarity;
import net.yurgsy.yup.item.YupItemData;
import net.yurgsy.yup.item.custom.PlushItem;
import net.yurgsy.yup.item.loot.PlushLootCandidates.PlushCandidate;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.storage.loot.LootContext;
import net.minecraft.world.level.storage.loot.functions.LootItemConditionalFunction;
import net.minecraft.world.level.storage.loot.functions.LootItemFunctionType;
import net.minecraft.world.level.storage.loot.predicates.LootItemCondition;

import java.util.List;
import java.util.Optional;

/**
 * Loot item function {@code pokeblocks:random_doll}: turns a bare {@code pokeblocks:pokedoll} stack into
 * a random doll, written in the canonical {@link YupItemData} form so it stacks with picked,
 * crafted and chest-found dolls. Stacks of any other item pass through untouched.
 * <pre>
 * { "function": "pokeblocks:random_doll" }                              // the chest-injection distribution
 * { "function": "pokeblocks:random_doll", "rarity": "rare" }
 * { "function": "pokeblocks:random_doll", "group": "archaeology:common" }
 * { "function": "pokeblocks:random_doll", "pokemon": ["applin", "luvdisc"], "shiny_chance": 0.1 }
 * </pre>
 * All parameters are optional; their meaning is documented on {@link PlushLootRolls}. A parameter set
 * that leaves nothing to roll (unknown group, unregistered pokemon, excluded dolls) leaves the stack
 * alone and logs one warning per function instance, so a pack author sees the mistake without the
 * server log filling up on every chest.
 */
public class RandomPlushFunction extends LootItemConditionalFunction {

	public static final MapCodec<RandomPlushFunction> CODEC = RecordCodecBuilder.mapCodec(instance ->
			commonFields(instance).and(instance.group(
					PlushLootRolls.RARITY_CODEC.optionalFieldOf("rarity").forGetter(f -> f.rarity),
					Codec.STRING.optionalFieldOf("group").forGetter(f -> f.group),
					Codec.STRING.listOf().optionalFieldOf("pokemon", List.of()).forGetter(f -> f.plush),
					Codec.floatRange(0f, 1f).optionalFieldOf("shiny_chance", 0f).forGetter(f -> f.shinyChance)
			)).apply(instance, RandomPlushFunction::new));

	private final Optional<PlushRarity> rarity;
	private final Optional<String> group;
	private final List<String> plush;
	private final float shinyChance;
	// Transient "already complained" latch; see the class docs. Not part of the codec.
	private boolean warnedEmpty;

	public RandomPlushFunction(List<LootItemCondition> conditions, Optional<PlushRarity> rarity, Optional<String> group,
							  List<String> plush, float shinyChance) {
		super(conditions);
		this.rarity = rarity;
		this.group = group;
		this.plush = List.copyOf(plush);
		this.shinyChance = shinyChance;
	}

	public Optional<PlushRarity> rarity() { return rarity; }
	public Optional<String> group() { return group; }
	public List<String> plush() { return plush; }
	public float shinyChance() { return shinyChance; }

	@Override
	public LootItemFunctionType<RandomPlushFunction> getType() {
		return YupLootRegistry.RANDOM_PLUSH.get();
	}

	@Override
	protected ItemStack run(ItemStack stack, LootContext context) {
		if (!(stack.getItem() instanceof PlushItem)) return stack;

		Optional<PlushCandidate> roll = PlushLootRolls.rollPlush(context.getRandom(),
				PlushLootRolls.plushCandidates(rarity, group, plush), shinyChance);
		if (roll.isEmpty()) {
			if (!warnedEmpty) {
				warnedEmpty = true;
				YupLog.LOGGER.warn("[Pokeblocks] pokeblocks:random_doll (rarity={}, group={}, pokemon={}) matches no doll that may drop from loot; leaving the stack unchanged",
						rarity.map(Enum::name).orElse("any"), group.orElse("default"), plush.isEmpty() ? "any" : plush);
			}
			return stack;
		}
		YupItemData.apply(stack, YupItemData.plushTag(roll.get().plush(), roll.get().flags()));
		return stack;
	}
}
