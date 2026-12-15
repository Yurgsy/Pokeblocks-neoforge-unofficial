package net.yurgsy.yup;

import net.yurgsy.yup.platform.YupPlatform;
import net.minecraft.advancements.critereon.ItemSubPredicate;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.crafting.RecipeSerializer;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.storage.loot.functions.LootItemFunctionType;

import java.util.function.Supplier;

public class YupNeoForgePlatform implements YupPlatform {
    @Override
    public <T extends BlockEntity> Supplier<BlockEntityType<T>> registerBlockEntity(String id, Supplier<BlockEntityType<T>> blockEntityType) {
        return YupNeoForge.BLOCK_ENTITIES.register(id, blockEntityType);
    }

    @Override
    public <T extends Entity> Supplier<EntityType<T>> registerEntity(String id, Supplier<EntityType<T>> entity) {
        return YupNeoForge.ENTITIES.register(id, entity);
    }

    @Override
    public <T extends Block> Supplier<T> registerBlock(String id, Supplier<T> block) {
        return YupNeoForge.BLOCKS.register(id, block);
    }

    @Override
    public <T extends Item> Supplier<T> registerItem(String id, Supplier<T> item) {
        return YupNeoForge.ITEMS.register(id, item);
    }

    @Override
    public <T extends CreativeModeTab> Supplier<T> registerCreativeModeTab(String id, Supplier<T> tab) {
        return YupNeoForge.CREATIVE_TABS.register(id, tab);
    }

    @Override
    public <T extends SoundEvent> Supplier<T> registerSound(String id, Supplier<T> sound) {
        return YupNeoForge.SOUND_EVENTS.register(id, sound);
    }

    @Override
    public <T extends RecipeSerializer<?>> Supplier<T> registerRecipeSerializer(String id, Supplier<T> serializer) {
        return YupNeoForge.RECIPE_SERIALIZERS.register(id, serializer);
    }

    @Override
    public <T extends LootItemFunctionType<?>> Supplier<T> registerLootFunctionType(String id, Supplier<T> type) {
        return YupNeoForge.LOOT_FUNCTION_TYPES.register(id, type);
    }

    @Override
    public <T extends ItemSubPredicate.Type<?>> Supplier<T> registerItemSubPredicateType(String id, Supplier<T> type) {
        return YupNeoForge.ITEM_SUB_PREDICATE_TYPES.register(id, type);
    }

    @Override
    public CreativeModeTab.Builder newCreativeTabBuilder() {
        return CreativeModeTab.builder();
    }

    @Override
    public boolean isModLoaded(String modId) {
        return net.neoforged.fml.ModList.get().isLoaded(modId);
    }
}
