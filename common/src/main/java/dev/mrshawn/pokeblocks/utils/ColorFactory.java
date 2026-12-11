package dev.mrshawn.pokeblocks.utils;

import com.mojang.blaze3d.platform.NativeImage;
import dev.mrshawn.pokeblocks.item.DollRarity;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.Resource;
import net.minecraft.world.item.ItemStack;
import org.joml.Vector3f;

import java.io.InputStream;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Texture-derived color helpers for particle tints.
 * <p>
 * <b>Texture sampling is CLIENT-ONLY.</b> Every method that reads a texture ({@link #sampleAverageColor},
 * {@link #sampleAverageColorCached}) resolves it through the client {@link net.minecraft.client.Minecraft}
 * resource manager and decodes it with blaze3d's {@link NativeImage} — neither class exists on a dedicated
 * server, so calling them there throws {@link NoClassDefFoundError} (an {@link Error}, NOT caught by
 * {@code catch (Exception)}). Do not call them from a server-reachable path. Only {@link #getFormattingFor}
 * and {@link #clearCaches} are pure logic and safe on any side.
 */
public class ColorFactory {

	private ColorFactory() {}

	/**
	 * Cache of the average color per texture, shared by the break/sprint particle mixins. Computed once per
	 * texture, cleared on client resource reload (see
	 * {@link dev.mrshawn.pokeblocks.client.PokeblocksClient#reloadPokeblocksAssets}) since a resource pack can
	 * swap textures under the same id.
	 */
	private static final Map<ResourceLocation, Vector3f> AVERAGE_COLOR_CACHE = new ConcurrentHashMap<>();

	public static ChatFormatting getFormattingFor(ItemStack stack) {
		return DollRarity.getRarity(stack).getFormatting();
	}

	public static Vector3f sampleAverageColor(ResourceLocation textureLoc, Vector3f fallBack) {
		try {
			Optional<Resource> resource = Minecraft.getInstance().getResourceManager().getResource(textureLoc);
			if (resource.isPresent()) {
				try (InputStream is = resource.get().open();
					 NativeImage image = NativeImage.read(is)) {
					long r = 0, g = 0, b = 0;
					int count = 0;
					for (int x = 0; x < image.getWidth(); x++) {
						for (int y = 0; y < image.getHeight(); y++) {
							int pixel = image.getPixelRGBA(x, y);
							int a = (pixel >> 24) & 0xFF;
							if (a < 128) continue;
							r += pixel & 0xFF;
							g += (pixel >> 8) & 0xFF;
							b += (pixel >> 16) & 0xFF;
							count++;
						}
					}
					if (count > 0) {
						return new Vector3f(
								(r / (float) count) / 255f,
								(g / (float) count) / 255f,
								(b / (float) count) / 255f
						);
					}
				}
			}
		} catch (Exception e) {}
		return fallBack;
	}

	/**
	 * Cached variant of {@link #sampleAverageColor}: samples each texture once and reuses the result.
	 * Used for the particle tint on doll break/sprint; the cache is cleared on resource reload.
	 */
	public static Vector3f sampleAverageColorCached(ResourceLocation textureLoc, Vector3f fallBack) {
		Vector3f cached = AVERAGE_COLOR_CACHE.get(textureLoc);
		if (cached != null) return cached;
		Vector3f color = sampleAverageColor(textureLoc, fallBack);
		AVERAGE_COLOR_CACHE.put(textureLoc, color);
		return color;
	}

	/** Clears all texture-derived color caches; call on client resource reload since textures may have changed. */
	public static void clearCaches() {
		AVERAGE_COLOR_CACHE.clear();
	}
}
