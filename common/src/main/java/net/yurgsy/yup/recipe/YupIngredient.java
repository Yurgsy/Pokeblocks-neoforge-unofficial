package net.yurgsy.yup.recipe;

import com.mojang.datafixers.util.Either;
import com.mojang.serialization.Codec;
import com.mojang.serialization.DataResult;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.yurgsy.yup.item.custom.PlushItem;
import net.yurgsy.yup.plush.ModelFlag;
import net.yurgsy.yup.registry.ItemRegistry;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.Ingredient;

import java.util.ArrayList;
import java.util.EnumSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;

/**
 * A crafting ingredient that can match either a vanilla item/tag (via {@link Ingredient})
 * or a specific Pokeblocks doll variant.
 * <p>
 * Dolls are not distinct registered items — every doll is the single {@code pokeblocks:pokedoll}
 * item with its species and variant stored in data components. A plain vanilla ingredient therefore
 * cannot tell an "Applin Doll" apart from a "Shiny Applin Doll". This class adds a {@code doll}
 * matcher that compares the species and the exact flag set stored on the stack.
 * <p>
 * JSON forms:
 * <pre>
 *   { "item": "minecraft:pink_wool" }      // a specific item
 *   { "tag": "minecraft:planks" }          // any item in a tag
 *   { "doll": "applin" }                   // an Applin doll with no flags
 *   { "doll": "applin", "flags": ["shiny"] } // a Shiny Applin doll
 * </pre>
 */
public final class YupIngredient {

	/** Shared codec mapping a flag's tag name (e.g. {@code "shiny"}) to a {@link ModelFlag}. */
	public static final Codec<ModelFlag> FLAG_CODEC = Codec.STRING.comapFlatMap(
			name -> {
				ModelFlag flag = ModelFlag.fromTagName(name);
				return flag != null
						? DataResult.success(flag)
						: DataResult.error(() -> "Unknown doll flag '" + name + "'. Valid flags: " + ModelFlag.allTagNames());
			},
			ModelFlag::getTagName
	);

	// Exactly one of these is set: a vanilla ingredient, or a doll species (+ required flags).
	private final Ingredient vanilla;       // nullable
	private final String plushId;       // nullable
	private final Set<ModelFlag> plushFlags; // non-null only when plushId != null

	private YupIngredient(Ingredient vanilla, String plushId, Set<ModelFlag> plushFlags) {
		this.vanilla = vanilla;
		this.plushId = plushId;
		this.plushFlags = plushFlags;
	}

	public static YupIngredient vanilla(Ingredient ingredient) {
		return new YupIngredient(ingredient, null, null);
	}

	public static YupIngredient plush(String plush, Set<ModelFlag> flags) {
		Set<ModelFlag> copy = EnumSet.noneOf(ModelFlag.class);
		copy.addAll(flags);
		return new YupIngredient(null, plush.toLowerCase(Locale.ROOT), copy);
	}

	public boolean isPlush() {
		return plushId != null;
	}

	/**
	 * Every stack this ingredient accepts, for display in recipe viewers (JEI cycles through them).
	 * A doll ingredient yields exactly one stack — the species with its exact flag set, i.e. the same
	 * stack {@link #test} matches; a vanilla ingredient yields its {@link Ingredient#getItems()}.
	 */
	public List<ItemStack> displayStacks() {
		if (isPlush()) {
			return List.of(PlushItem.createPlush(plushId, plushFlags.toArray(new ModelFlag[0])));
		}
		return List.of(vanilla.getItems());
	}

	/** Tests whether the given stack satisfies this ingredient. */
	public boolean test(ItemStack stack) {
		if (isPlush()) {
			if (stack.isEmpty() || !stack.is(ItemRegistry.PLUSH_ITEM.get())) return false;
			if (!PlushItem.getPlushIdFromStack(stack).equalsIgnoreCase(plushId)) return false;
			// Exact flag match so "Applin Doll" ({}) and "Shiny Applin Doll" ({shiny}) stay distinct.
			return PlushItem.getFlagsFromStack(stack).equals(plushFlags);
		}
		return vanilla.test(stack);
	}

	// --- Codecs ---

	private static final Codec<YupIngredient> PLUSH_CODEC = RecordCodecBuilder.create(instance -> instance.group(
			Codec.STRING.fieldOf("doll").forGetter(ingredient -> ingredient.plushId),
			FLAG_CODEC.listOf().optionalFieldOf("flags", List.of()).forGetter(ingredient -> new ArrayList<>(ingredient.plushFlags))
	).apply(instance, (plush, flags) -> {
		Set<ModelFlag> set = EnumSet.noneOf(ModelFlag.class);
		set.addAll(flags);
		return plush(plush, set);
	}));

	/** Tries the doll form first; anything else is parsed as a vanilla item/tag ingredient. */
	public static final Codec<YupIngredient> CODEC = Codec.either(PLUSH_CODEC, Ingredient.CODEC).xmap(
			either -> either.map(plushIngredient -> plushIngredient, YupIngredient::vanilla),
			ingredient -> ingredient.isPlush() ? Either.left(ingredient) : Either.right(ingredient.vanilla)
	);

	public static final StreamCodec<RegistryFriendlyByteBuf, YupIngredient> STREAM_CODEC =
			StreamCodec.of(YupIngredient::encode, YupIngredient::decode);

	private static void encode(RegistryFriendlyByteBuf buf, YupIngredient ingredient) {
		buf.writeBoolean(ingredient.isPlush());
		if (ingredient.isPlush()) {
			buf.writeUtf(ingredient.plushId);
			buf.writeVarInt(ingredient.plushFlags.size());
			for (ModelFlag flag : ingredient.plushFlags) {
				buf.writeVarInt(flag.ordinal());
			}
		} else {
			Ingredient.CONTENTS_STREAM_CODEC.encode(buf, ingredient.vanilla);
		}
	}

	private static YupIngredient decode(RegistryFriendlyByteBuf buf) {
		if (buf.readBoolean()) {
			String plush = buf.readUtf();
			int count = buf.readVarInt();
			Set<ModelFlag> flags = EnumSet.noneOf(ModelFlag.class);
			for (int i = 0; i < count; i++) {
				flags.add(ModelFlag.values()[buf.readVarInt()]);
			}
			return plush(plush, flags);
		}
		return vanilla(Ingredient.CONTENTS_STREAM_CODEC.decode(buf));
	}
}
