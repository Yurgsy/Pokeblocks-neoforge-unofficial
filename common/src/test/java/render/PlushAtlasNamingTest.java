package render;

import net.yurgsy.yup.client.renderer.atlas.PlushAtlasNaming;
import net.minecraft.resources.ResourceLocation;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** The doll atlas's texture-to-sprite naming and its translucency classification. */
class PlushAtlasNamingTest {

	@Test
	void textureFileMapsToDirectorySourceSpriteId() {
		assertEquals(ResourceLocation.fromNamespaceAndPath("pokeblocks", "block/pokedoll_snorunt_shiny_texture"),
				PlushAtlasNaming.spriteId(ResourceLocation.fromNamespaceAndPath("pokeblocks", "textures/block/pokedoll_snorunt_shiny_texture.png")));
		assertEquals(ResourceLocation.fromNamespaceAndPath("pokeblocks", "block/pokemon_trophy"),
				PlushAtlasNaming.spriteId(ResourceLocation.fromNamespaceAndPath("pokeblocks", "textures/block/pokemon_trophy.png")));
	}

	@Test
	void nonTexturePathsAreNotStitchable() {
		assertNull(PlushAtlasNaming.spriteId(ResourceLocation.fromNamespaceAndPath("pokeblocks", "geo/block/pokedoll_x.geo.json")));
		assertNull(PlushAtlasNaming.spriteId(ResourceLocation.fromNamespaceAndPath("pokeblocks", "textures/block/x.png.mcmeta")));
		assertNull(PlushAtlasNaming.spriteId(ResourceLocation.fromNamespaceAndPath("pokeblocks", "textures/.png")));
	}

	@Test
	void onlyPartialAlphaNeedsBlending() {
		int opaque = 0xFF_00_00_00;
		int clear = 0x00_FF_FF_FF;
		int half = 0x80_10_20_30;
		int[][] cutout = {{opaque, clear}, {clear, opaque}};
		int[][] translucent = {{opaque, clear}, {half, opaque}};
		assertFalse(PlushAtlasNaming.hasPartialAlpha(2, 2, (x, y) -> cutout[y][x]), "opaque + fully transparent pixels only");
		assertTrue(PlushAtlasNaming.hasPartialAlpha(2, 2, (x, y) -> translucent[y][x]), "one half-transparent pixel");
		assertFalse(PlushAtlasNaming.hasPartialAlpha(0, 0, (x, y) -> half), "empty image");
	}
}
