package net.yurgsy.yup.mixin;

import net.yurgsy.yup.YupServerLifecycle;
import net.minecraft.server.ReloadableServerRegistries;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Loads the mod's config right before the loot tables are loaded. The first data load of a server
 * happens before any server lifecycle event, so without this the loot tables of a fresh start would
 * be built from the bundled defaults (see {@link YupServerLifecycle#onDataLoading}).
 */
@Mixin(ReloadableServerRegistries.class)
public abstract class ReloadableServerRegistriesMixin {

	@Inject(method = "reload", at = @At("HEAD"))
	private static void yup$beforeLootLoad(CallbackInfoReturnable<?> cir) {
		YupServerLifecycle.onDataLoading();
	}
}
