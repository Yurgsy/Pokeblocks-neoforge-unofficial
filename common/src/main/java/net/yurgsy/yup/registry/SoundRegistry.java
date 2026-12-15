package net.yurgsy.yup.registry;

import net.yurgsy.yup.Yup;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvent;

import java.util.function.Supplier;

public final class SoundRegistry {
	private SoundRegistry() {}

	public static void init() {}

	public static final Supplier<SoundEvent> PLUSH_SQUEAK = registerSound(
			"pokedoll_squeak",
			() -> SoundEvent.createVariableRangeEvent(ResourceLocation.fromNamespaceAndPath("pokeblocks", "pokedoll_squeak"))
	);

	private static Supplier<SoundEvent> registerSound(String id, Supplier<SoundEvent> sound) {
		return Yup.COMMON_PLATFORM.registerSound(id, sound);
	}
}
