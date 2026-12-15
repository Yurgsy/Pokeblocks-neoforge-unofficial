package net.yurgsy.yup.registry;

import net.yurgsy.yup.Yup;
import net.yurgsy.yup.block.custom.CustomDecorationBlock;
import net.yurgsy.yup.block.custom.PlushBlock;
import net.yurgsy.yup.constants.ModSettings;
import net.minecraft.world.level.block.Block;

import java.util.function.Supplier;

public final class BlockRegistry {
	private BlockRegistry() {}

	public static void init() {}

	public static final Supplier<PlushBlock> PLUSH_BLOCK = registerBlock(ModSettings.PLUSH_ID, PlushBlock::new);
	public static final Supplier<CustomDecorationBlock> CUSTOM_DECORATION_BLOCK = registerBlock(ModSettings.CUSTOM_DECORATION_ID, CustomDecorationBlock::new);

	private static <T extends Block> Supplier<T> registerBlock(String id, Supplier<T> block) {
		return Yup.COMMON_PLATFORM.registerBlock(id, block);
	}
}
