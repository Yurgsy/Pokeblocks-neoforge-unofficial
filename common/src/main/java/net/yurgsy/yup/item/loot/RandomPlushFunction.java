package net.yurgsy.yup.item.loot;

import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.yurgsy.yup.YupLog;
import net.yurgsy.yup.item.PlushRarity;
import net.yurgsy.yup.item.YupItemData;
import net.yurgsy.yup.item.custom.PlushItem;
import net.yurgsy.yup.item.loot.PlushLootCandidates.DecorativeCandidate;
import net.yurgsy.yup.item.loot.PlushLootCandidates.LootCandidate;
import net.yurgsy.yup.item.loot.PlushLootCandidates.PlushCandidate;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.storage.loot.LootContext;
import net.minecraft.world.level.storage.loot.functions.LootItemConditionalFunction;
import net.minecraft.world.level.storage.loot.functions.LootItemFunctionType;
import net.minecraft.world.level.storage.loot.predicates.LootItemCondition;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/**
 * Loot item function {@code yup:random_plush}: turns a bare {@code yup:plush} stack into
 * a random plush, written in the canonical {@link YupItemData} form so it stacks with picked,
 * crafted and chest-found plushes. Stacks of any other item pass through untouched.
 * <pre>
 * { "function": "yup:random_plush" }                              // the default pool
 * { "function": "yup:random_plush", "decoratives": true }         // exactly what the mod puts in chests
 * { "function": "yup:random_plush", "rarity": "rare" }
 * { "function": "yup:random_plush", "group": "archaeology:common" }
 * { "function": "yup:random_plush", "plush": ["applin", "luvdisc"], "shiny_chance": 0.1 }
 * </pre>
 * All parameters are optional; their meaning is documented on {@link PlushLootRolls}. With
 * {@code decoratives}, the decorative blocks of the same pool (see {@link DecorativeLootCandidates})
 * join the roll, and a decorative pick replaces the stack. The roll reads the current config every
 * time, so reload commands reach chests at once.
 * <p>
 * A parameter set that leaves nothing to roll (unknown group, unregistered plush, everything
 * excluded) drops nothing and logs one warning per function instance, so a pack author sees the
 * mistake without the server log filling up on every chest.
 */
public class RandomPlushFunction extends LootItemConditionalFunction {

	public static final MapCodec<RandomPlushFunction> CODEC = RecordCodecBuilder.mapCodec(instance ->
			commonFields(instance).and(instance.group(
					PlushLootRolls.RARITY_CODEC.optionalFieldOf("rarity").forGetter(f -> f.rarity),
					Codec.STRING.optionalFieldOf("group").forGetter(f -> f.group),
					Codec.STRING.listOf().optionalFieldOf("plush", List.of()).forGetter(f -> f.plush),
					Codec.floatRange(0f, 1f).optionalFieldOf("shiny_chance", 0f).forGetter(f -> f.shinyChance),
					Codec.BOOL.optionalFieldOf("decoratives", false).forGetter(f -> f.decoratives)
			)).apply(instance, RandomPlushFunction::new));

	private final Optional<PlushRarity> rarity;
	private final Optional<String> group;
	private final List<String> plush;
	private final float shinyChance;
	private final boolean decoratives;
	// Transient "already complained" latch; see the class docs. Not part of the codec.
	private boolean warnedEmpty;

	public RandomPlushFunction(List<LootItemCondition> conditions, Optional<PlushRarity> rarity, Optional<String> group,
							  List<String> plush, float shinyChance, boolean decoratives) {
		super(conditions);
		this.rarity = rarity;
		this.group = group;
		this.plush = List.copyOf(plush);
		this.shinyChance = shinyChance;
		this.decoratives = decoratives;
	}

	/** The function the mod injects into a chest pool: the group's plushes and decoratives. */
	public static RandomPlushFunction forPool(Optional<String> group) {
		return new RandomPlushFunction(List.of(), Optional.empty(), group, List.of(), 0f, true);
	}

	public Optional<PlushRarity> rarity() { return rarity; }
	public Optional<String> group() { return group; }
	public List<String> plush() { return plush; }
	public float shinyChance() { return shinyChance; }
	public boolean decoratives() { return decoratives; }

	/** Everything this function can roll under the current config (before the shiny upgrade). */
	public List<LootCandidate> candidates() {
		List<LootCandidate> candidates = new ArrayList<>(PlushLootRolls.plushCandidates(rarity, group, plush));
		if (decoratives) {
			candidates.addAll(PlushLootRolls.filter(DecorativeLootCandidates.current(), rarity, group, plush));
		}
		return candidates;
	}

	@Override
	public LootItemFunctionType<RandomPlushFunction> getType() {
		return YupLootRegistry.RANDOM_PLUSH.get();
	}

	@Override
	protected ItemStack run(ItemStack stack, LootContext context) {
		if (!(stack.getItem() instanceof PlushItem)) return stack;

		Optional<LootCandidate> roll = PlushLootRolls.roll(context.getRandom(), candidates(), shinyChance);
		if (roll.isEmpty()) {
			if (!warnedEmpty) {
				warnedEmpty = true;
				YupLog.LOGGER.warn("[YUP] yup:random_plush (rarity={}, group={}, plush={}) matches nothing that may drop from loot; dropping nothing",
						rarity.map(Enum::name).orElse("any"), group.orElse("default"), plush.isEmpty() ? "any" : plush);
			}
			return ItemStack.EMPTY;
		}
		if (roll.get() instanceof DecorativeCandidate decorative) {
			ItemStack result = DecorativeLootCandidates.createStack(decorative);
			if (!result.isEmpty()) result.setCount(stack.getCount());
			return result;
		}
		PlushCandidate pick = (PlushCandidate) roll.get();
		YupItemData.apply(stack, YupItemData.plushTag(pick.plush(), pick.flags()));
		return stack;
	}
}
