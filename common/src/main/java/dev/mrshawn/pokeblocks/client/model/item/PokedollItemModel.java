package dev.mrshawn.pokeblocks.client.model.item;

import dev.mrshawn.pokeblocks.client.model.PlushAppearance;
import dev.mrshawn.pokeblocks.client.model.PokeblocksAssetResolver;
import dev.mrshawn.pokeblocks.client.renderer.PokeblocksRenderTypes;
import dev.mrshawn.pokeblocks.constants.ModSettings;
import dev.mrshawn.pokeblocks.item.custom.PokedollItem;
import dev.mrshawn.pokeblocks.pokemon.PlushVariant;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import software.bernie.geckolib.cache.object.BakedGeoModel;
import software.bernie.geckolib.model.GeoModel;

public class PokedollItemModel extends GeoModel<PokedollItem> {

    /** The variant of the stack being rendered, read once per render (not once per getter). */
    private PlushVariant currentVariant = PlushVariant.DEFAULT;

    public void setCurrentItemStack(ItemStack stack) {
        this.currentVariant = stack.isEmpty() ? PlushVariant.DEFAULT : PokedollItem.variantOf(stack);
    }

    /** The variant of the stack being rendered. */
    public PlushVariant currentVariant() {
        return this.currentVariant;
    }

    /** The stack's resolved files (shared with the block model and chunk mesh; cached per variant). */
    private PlushAppearance appearance() {
        return PokeblocksAssetResolver.pokedollAppearance(Minecraft.getInstance().getResourceManager(), this.currentVariant);
    }

    @Override
    public BakedGeoModel getBakedModel(ResourceLocation location) {
        try {
            return super.getBakedModel(location);
        } catch (RuntimeException e) {
            return super.getBakedModel(PokeblocksAssetResolver.loc(
                    "geo/block/pokedoll_" + ModSettings.DEFAULT_POKEMON + ".geo.json"));
        }
    }

    @Override
    public ResourceLocation getModelResource(PokedollItem animatable) {
        return appearance().model();
    }

    @Override
    public ResourceLocation getTextureResource(PokedollItem animatable) {
        return appearance().texture();
    }

    @Override
    public ResourceLocation getAnimationResource(PokedollItem animatable) {
        return appearance().animationOrEmpty();
    }

    @Override
    public RenderType getRenderType(PokedollItem animatable, ResourceLocation texture) {
        return PokeblocksRenderTypes.forModel(appearance().id(), texture);
    }
}
