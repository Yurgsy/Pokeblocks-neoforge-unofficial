package dev.mrshawn.pokeblocks.client.renderer.chunk;

import dev.mrshawn.pokeblocks.PokeblocksLog;
import dev.mrshawn.pokeblocks.client.model.PokeblocksAssetResolver;
import dev.mrshawn.pokeblocks.client.renderer.PokeblocksRenderTypes;
import dev.mrshawn.pokeblocks.client.renderer.animation.AnimationResolver;
import dev.mrshawn.pokeblocks.client.renderer.atlas.DollAtlasNaming;
import dev.mrshawn.pokeblocks.client.renderer.atlas.DollTextureAtlas;
import dev.mrshawn.pokeblocks.constants.ModSettings;
import dev.mrshawn.pokeblocks.pokemon.ModelFlag;
import dev.mrshawn.pokeblocks.pokemon.PokemonData;
import dev.mrshawn.pokeblocks.registry.PokemonRegistry;
import dev.mrshawn.pokeblocks.shape.DollShapes;
import dev.mrshawn.pokeblocks.shape.GeoPose;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.texture.MissingTextureAtlasSprite;
import net.minecraft.client.renderer.texture.TextureAtlas;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.world.level.block.state.properties.RotationSegment;
import org.jetbrains.annotations.Nullable;
import software.bernie.geckolib.cache.GeckoLibCache;
import software.bernie.geckolib.cache.object.BakedGeoModel;

import java.util.Collections;
import java.util.EnumSet;
import java.util.Optional;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Resolves and caches everything the chunk-mesh doll path needs per doll variant.
 * <p>
 * Two caches with two threading contracts:
 * <ul>
 *   <li>{@link #info}: <b>main thread only</b>. Resolves the variant's geo, texture, idle pose and whether it
 *       can be baked at all, through {@link PokeblocksAssetResolver}, whose own caches are plain maps shared
 *       with the live renderer and must not be touched from chunk workers. {@code DollRenderModes} computes
 *       this when it decides a doll's mode, i.e. before any section containing that doll can compile with
 *       {@code baked=true}.</li>
 *   <li>{@link #mesh}: <b>any thread</b>. Builds (once per variant and rotation) and returns the baked quads,
 *       reading only the cached info, GeckoLib's immutable baked model and the block atlas. Returns
 *       {@code null} when the info isn't there yet, so a worker never does asset resolution itself.</li>
 * </ul>
 * Both are dropped on resource reload: GeckoLib re-bakes its models and the atlas re-stitches, so every
 * cached quad would point at dead data.
 */
public final class StaticDollMeshes {

	private StaticDollMeshes() {}

	/**
	 * What one doll variant resolves to. {@code bakeable=false} keeps the doll on the live renderer;
	 * {@code reason} says why (for logs and tooling, never shown to players).
	 */
	public record Info(String pokemon, Set<ModelFlag> flags, ResourceLocation geo, ResourceLocation texture,
					   @Nullable ResourceLocation spriteId, GeoPose pose, boolean bakeable, String reason) {}

	private record Key(String pokemon, int flagBits) {
		static Key of(String pokemon, Set<ModelFlag> flags) {
			int bits = 0;
			for (ModelFlag flag : flags) bits |= 1 << flag.ordinal();
			return new Key(pokemon, bits);
		}
	}

	private record MeshKey(Key variant, int rotation) {}

	private static final ConcurrentHashMap<Key, Info> INFOS = new ConcurrentHashMap<>();
	private static final ConcurrentHashMap<MeshKey, Optional<StaticDollMesh>> MESHES = new ConcurrentHashMap<>();

	/**
	 * The furthest a baked model may reach past its block on any side, in blocks. Chunk sections are
	 * frustum-culled by their exact 16-cube box, so geometry poking out of the section can vanish at the
	 * screen edge while still visible; one block is the envelope vanilla block models themselves allow
	 * ({@code [-16, 32]}), so dolls within it are no worse off than a tall vanilla model.
	 */
	private static final double MAX_OVERHANG = 1.0;

	/** Main thread only (see class doc). Cached per (pokemon, flags). */
	public static Info info(String pokemon, Set<ModelFlag> flags) {
		return INFOS.computeIfAbsent(Key.of(pokemon, flags), key -> resolve(pokemon, flags));
	}

	/** The cached info if {@link #info} has run for this variant, else {@code null}. Any thread. */
	@Nullable
	public static Info cachedInfo(String pokemon, Set<ModelFlag> flags) {
		return INFOS.get(Key.of(pokemon, flags));
	}

	private static Info resolve(String pokemon, Set<ModelFlag> flags) {
		ResourceManager rm = Minecraft.getInstance().getResourceManager();
		Set<ModelFlag> activeFlags = flags.isEmpty() ? Set.of() : Collections.unmodifiableSet(EnumSet.copyOf(flags));
		// Mirror PokedollModel exactly: a doll whose base geo doesn't resolve renders wholesale as the default doll.
		String validated = PokeblocksAssetResolver.validatedPokemon(rm, pokemon);
		String suffix = PokeblocksAssetResolver.pokedollModelSuffix(activeFlags);
		ResourceLocation geo = PokeblocksAssetResolver.pokedollModel(rm, validated, suffix);
		ResourceLocation texture = PokeblocksAssetResolver.pokedollTexture(rm, validated, activeFlags);
		ResourceLocation spriteId = DollAtlasNaming.spriteId(texture);

		String animPath = null;
		PokemonData data = PokemonRegistry.getPokemonData(validated);
		if (data != null) {
			AnimationResolver.AnimationType type = AnimationResolver.resolve(validated, activeFlags, data.animationProfile());
			animPath = PokeblocksAssetResolver.pokedollAnimation(rm, validated, suffix, type).getPath();
		}
		GeoPose pose = DollShapes.poseFor(animPath);

		String reason = "";
		if (pose.hasMotion()) {
			reason = "idle animation moves";
		} else if (GeckoLibCache.getBakedModels().get(geo) == null) {
			reason = "geo not baked by GeckoLib";
		} else if (spriteId == null || isMissing(blockSprite(spriteId))) {
			reason = "texture not in the block atlas";
		} else {
			double[] bounds = DollShapes.modelBounds(geo.getPath(), animPath);
			if (bounds == null) {
				reason = "geo unreadable by the shape pipeline";
			} else if (bounds[0] < -0.5 - MAX_OVERHANG || bounds[3] > 0.5 + MAX_OVERHANG
					|| bounds[2] < -0.5 - MAX_OVERHANG || bounds[5] > 0.5 + MAX_OVERHANG
					|| bounds[1] < -MAX_OVERHANG || bounds[4] > 1.0 + MAX_OVERHANG) {
				reason = "model reaches more than a block past its position";
			}
		}
		if (!reason.isEmpty()) {
			// Once per variant (the info is cached): tells a pack author why this doll still costs a frame each.
			PokeblocksLog.LOGGER.info("Doll '{}'{} stays on the live renderer: {}", validated,
					activeFlags.isEmpty() ? "" : " " + activeFlags, reason);
		}
		return new Info(validated, activeFlags, geo, texture, spriteId, pose, reason.isEmpty(), reason);
	}

	/**
	 * The baked mesh for a variant at a 16-segment rotation, or {@code null} when it can't be baked (or its
	 * info hasn't been resolved on the main thread yet). Any thread; builds at most once per key.
	 */
	@Nullable
	public static StaticDollMesh mesh(String pokemon, Set<ModelFlag> flags, int rotationSegment) {
		Key key = Key.of(pokemon, flags);
		Info info = INFOS.get(key);
		if (info == null || !info.bakeable()) return null;
		return MESHES.computeIfAbsent(new MeshKey(key, rotationSegment & 15), k -> Optional.ofNullable(build(info, k.rotation()))).orElse(null);
	}

	@Nullable
	private static StaticDollMesh build(Info info, int rotationSegment) {
		BakedGeoModel model = GeckoLibCache.getBakedModels().get(info.geo());
		if (model == null || info.spriteId() == null) return null;
		TextureAtlasSprite sprite = blockSprite(info.spriteId());
		if (isMissing(sprite)) return null;
		boolean translucent = DollTextureAtlas.isTranslucent(info.spriteId()) || PokeblocksRenderTypes.needsTranslucency(info.pokemon());
		// Same yaw as PokedollBlockRenderer.rotateBlock: -convertToDegrees(segment).
		float yaw = -RotationSegment.convertToDegrees(rotationSegment);
		return new StaticDollMesh(StaticDollMesh.bakeQuads(model, info.pose(), sprite, yaw, ModSettings.PLUSH_SEALED_BONES),
				translucent, sprite);
	}

	/** The block-atlas sprite for an id (vanilla stitches every namespace's {@code textures/block} into it). */
	public static TextureAtlasSprite blockSprite(ResourceLocation spriteId) {
		return Minecraft.getInstance().getTextureAtlas(TextureAtlas.LOCATION_BLOCKS).apply(spriteId);
	}

	private static boolean isMissing(@Nullable TextureAtlasSprite sprite) {
		return sprite == null || MissingTextureAtlasSprite.getLocation().equals(sprite.contents().name());
	}

	/** Drops everything; call on resource reload. */
	public static void clear() {
		INFOS.clear();
		MESHES.clear();
	}
}
