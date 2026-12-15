package net.yurgsy.yup.recipe;

import com.mojang.serialization.MapCodec;
import net.yurgsy.yup.constants.ModSettings;
import net.yurgsy.yup.item.custom.PlushItem;
import net.yurgsy.yup.plush.ModelFlag;
import net.yurgsy.yup.registry.ItemRegistry;
import net.minecraft.core.HolderLookup;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.tags.ItemTags;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.CraftingBookCategory;
import net.minecraft.world.item.crafting.CraftingInput;
import net.minecraft.world.item.crafting.CraftingRecipe;
import net.minecraft.world.item.crafting.RecipeSerializer;
import net.minecraft.world.level.Level;

import java.util.Map;
import java.util.Set;

/**
 * A dynamic crafting recipe that converts four identical pokedolls arranged in a
 * plus pattern around any wool block into the gigantic version of that doll.
 *
 * <pre>
 *   .  D  .
 *   D  W  D
 *   .  D  .
 * </pre>
 *
 * <ul>
 *   <li>{@code D} — any non-gigantic pokedoll; all four must share the same species and flags.</li>
 *   <li>{@code W} — any wool block (any colour).</li>
 *   <li>Corner slots must be empty.</li>
 * </ul>
 *
 * <p>The result carries the same pokemon and flags as the inputs, with
 * {@link ModelFlag#GIGANTIC} added.
 *
 * <p>Registered as {@code pokeblocks:gigantic_doll}. The recipe JSON requires no
 * additional parameters:
 * <pre>{ "type": "pokeblocks:gigantic_doll" }</pre>
 */
public class GiganticPlushRecipe implements CraftingRecipe {

    // Linear indices into a 3×3 CraftingInput (index = col + row * width, width = 3):
    //
    //   0  [1]  2
    //  [3] [4] [5]
    //   6  [7]  8
    //
    // [n] = slots used by this recipe; 0/2/6/8 are the corners (must be empty).
    private static final int TOP    = 1;
    private static final int LEFT   = 3;
    private static final int CENTER = 4;
    private static final int RIGHT  = 5;
    private static final int BOTTOM = 7;

    @Override
    public boolean matches(CraftingInput input, Level level) {
        if (input.width() < 3 || input.height() < 3) return false;

        // Corners must be empty
        if (!input.getItem(0).isEmpty()) return false;
        if (!input.getItem(2).isEmpty()) return false;
        if (!input.getItem(6).isEmpty()) return false;
        if (!input.getItem(8).isEmpty()) return false;

        // Center must be any wool
        ItemStack center = input.getItem(CENTER);
        if (center.isEmpty() || !center.is(ItemTags.WOOL)) return false;

        // Top doll anchors the species + flags; the other three must match it exactly
        ItemStack top = input.getItem(TOP);
        if (!isValidPlush(top)) return false;

        String plush = PlushItem.getPlushIdFromStack(top);
        Set<ModelFlag> flags = PlushItem.getFlagsFromStack(top);

        return plushMatches(input.getItem(LEFT),   plush, flags)
            && plushMatches(input.getItem(RIGHT),  plush, flags)
            && plushMatches(input.getItem(BOTTOM), plush, flags);
    }

    @Override
    public ItemStack assemble(CraftingInput input, HolderLookup.Provider registries) {
        ItemStack source = input.getItem(TOP);
        String plush = PlushItem.getPlushIdFromStack(source);
        Map<ModelFlag, Boolean> flags = PlushItem.getFlagsMapFromStack(source);
        flags.put(ModelFlag.GIGANTIC, true);
        return PlushItem.createPlush(plush, flags);
    }

    @Override
    public boolean canCraftInDimensions(int width, int height) {
        return width >= 3 && height >= 3;
    }

    /**
     * Static preview shown in the recipe book. Returns a Gigantic Substitute Pokedoll
     * as a representative output, since the actual result depends on the input species.
     */
    @Override
    public ItemStack getResultItem(HolderLookup.Provider registries) {
        return PlushItem.createPlush(ModSettings.DEFAULT_PLUSH, ModelFlag.GIGANTIC);
    }

    @Override
    public CraftingBookCategory category() {
        return CraftingBookCategory.MISC;
    }

    @Override
    public RecipeSerializer<?> getSerializer() {
        return YupRecipeSerializers.GIGANTIC_PLUSH.get();
    }

    // ── Helpers ──────────────────────────────────────────────────────────────

    /** Returns true when the stack is a non-gigantic pokedoll. */
    private static boolean isValidPlush(ItemStack stack) {
        if (stack.isEmpty() || !stack.is(ItemRegistry.PLUSH_ITEM.get())) return false;
        return !PlushItem.getFlagsFromStack(stack).contains(ModelFlag.GIGANTIC);
    }

    /** Returns true when the stack is a non-gigantic doll with the given species and flags. */
    private static boolean plushMatches(ItemStack stack, String plush, Set<ModelFlag> flags) {
        if (!isValidPlush(stack)) return false;
        return PlushItem.getPlushIdFromStack(stack).equalsIgnoreCase(plush)
            && PlushItem.getFlagsFromStack(stack).equals(flags);
    }

    // ── Serializer ────────────────────────────────────────────────────────────

    /**
     * Trivial serializer — this recipe has no configurable parameters, so the codec
     * always encodes/decodes the same singleton instance.
     */
    public static class Serializer implements RecipeSerializer<GiganticPlushRecipe> {

        private static final GiganticPlushRecipe INSTANCE = new GiganticPlushRecipe();

        public static final MapCodec<GiganticPlushRecipe> CODEC = MapCodec.unit(INSTANCE);
        public static final StreamCodec<RegistryFriendlyByteBuf, GiganticPlushRecipe> STREAM_CODEC =
                StreamCodec.unit(INSTANCE);

        @Override
        public MapCodec<GiganticPlushRecipe> codec() {
            return CODEC;
        }

        @Override
        public StreamCodec<RegistryFriendlyByteBuf, GiganticPlushRecipe> streamCodec() {
            return STREAM_CODEC;
        }
    }
}
