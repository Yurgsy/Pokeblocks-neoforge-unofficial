package dev.mrshawn.pokeblocks.mixin;

import dev.mrshawn.pokeblocks.client.renderer.chunk.DollRenderModes;
import net.minecraft.client.Minecraft;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * The mod's per-tick client jobs. A common client mixin (declared in the mixin config's "client" array)
 * so every loader shares one hook instead of a loader-native ClientTickEvent registration each — same
 * approach as the server-side ServerTickMixin.
 */
@Mixin(Minecraft.class)
public abstract class ClientTickMixin {

	@Inject(method = "tick", at = @At("TAIL"))
	private void pokeblocks$clientTick(CallbackInfo ci) {
		// Chunk-mesh dolls: flip dolls between the chunk mesh and the live renderer as they start/stop moving.
		DollRenderModes.tick((Minecraft) (Object) this);
	}
}
