package net.yurgsy.yup.registry;

import net.yurgsy.yup.Yup;
import net.yurgsy.yup.block.entity.custom.CustomDecorationBlockEntity;
import net.yurgsy.yup.block.entity.custom.PlushBlockEntity;
import net.yurgsy.yup.constants.ModSettings;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityType;

import java.util.function.Supplier;

public final class BlockEntityRegistry {
	private BlockEntityRegistry() {}

	public static void init() {}

	public static final Supplier<BlockEntityType<PlushBlockEntity>> PLUSH_BLOCK_ENTITY = registerBlockEntity("pokedoll", () -> BlockEntityType.Builder.of(PlushBlockEntity::new, BlockRegistry.PLUSH_BLOCK.get()).build(null));
	public static final Supplier<BlockEntityType<CustomDecorationBlockEntity>> CUSTOM_DECORATION_BLOCK_ENTITY = registerBlockEntity(ModSettings.CUSTOM_DECORATION_ID, () -> BlockEntityType.Builder.of(CustomDecorationBlockEntity::new, BlockRegistry.CUSTOM_DECORATION_BLOCK.get()).build(null));

	private static <T extends BlockEntity> Supplier<BlockEntityType<T>> registerBlockEntity(String id, Supplier<BlockEntityType<T>> blockEntity) {
		return Yup.COMMON_PLATFORM.registerBlockEntity(id, blockEntity);
	}
}
