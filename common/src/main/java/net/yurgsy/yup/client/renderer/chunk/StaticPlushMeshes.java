package net.yurgsy.yup.client.renderer.chunk;

import net.yurgsy.yup.YupLog;
import net.yurgsy.yup.client.model.PlushAppearance;
import net.yurgsy.yup.client.model.YupAssetResolver;
import net.yurgsy.yup.client.renderer.YupRenderTypes;
import net.yurgsy.yup.client.renderer.atlas.PlushAtlasNaming;
import net.yurgsy.yup.client.renderer.atlas.PlushTextureAtlas;
import net.yurgsy.yup.constants.ModSettings;
import net.yurgsy.yup.plush.ModelFlag;
import net.yurgsy.yup.plush.PlushVariant;
import net.yurgsy.yup.shape.PlushShapes;
import net.yurgsy.yup.shape.GeoPose;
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

import java.util.Optional;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Resolves and caches everything the chunk-mesh doll path needs per doll variant.
 * <p>
 * Two caches with two threading contracts:
 * <ul>
 *   <li>{@link #info}: <b>main thread only</b>. Resolves the variant's geo, texture, idle pose and whether it
 *       can be baked at all, through {@link YupAssetResolver}, whose own caches are plain maps shared
 *       with the live renderer and must not be touched from chunk workers. {@code PlushRenderModes} computes
 *       this when it decides a doll's mode, i.e. before any section containing that doll can compile with
 *       {@code baked=true}.</li>
 *   <li>{@link #mesh}: <b>any thread</b>. Builds (once per variant and rotation) and returns the baked quads,
 *       reading only the cached info, GeckoLib's immutable baked model and the block atlas. Returns
 *       {@code null} when the info isn't there yet, so a worker never does asset resolution itself.</li>
 * </ul>
 * Both are dropped on resource reload: GeckoLib re-bakes its models and the atlas re-stitches, so every
 * cached quad would point at dead data.
 */
public final class StaticPlushMeshes {

	private StaticPlushMeshes() {}

	/**
	 * What one doll variant resolves to. {@code bakeable=false} keeps the doll on the live renderer;
	 * {@code reason} says why (for logs and tooling, never shown to players).
	 */
	public record Info(String plush, Set<ModelFlag> flags, ResourceLocation geo, ResourceLocation texture,
					   @Nullable ResourceLocation spriteId, GeoPose pose, boolean bakeable, String reason) {}

	private record Key(String plush, int flagBits) {
		static Key of(String plush, Set<ModelFlag> flags) {
			int bits = 0;
			for (ModelFlag flag : flags) bits |= 1 << flag.ordinal();
			return new Key(plush, bits);
		}
	}

	private record MeshKey(Key variant, int rotation) {}

	private static final ConcurrentHashMap<Key, Info> INFOS = new ConcurrentHashMap<>();
	private static final ConcurrentHashMap<MeshKey, Optional<StaticPlushMesh>> MESHES = new ConcurrentHashMap<>();

	/**
	 * The furthest a baked model may reach past its block on any side, in blocks. Chunk sections are
	 * frustum-culled by their exact 16-cube box, so geometry poking out of the section can vanish at the
	 * screen edge while still visible; one block is the envelope vanilla block models themselves allow
	 * ({@code [-16, 32]}), so dolls within it are no worse off than a tall vanilla model.
	 */
	private static final double MAX_OVERHANG = 1.0;

	/** Main thread only (see class doc). Cached per (pokemon, flags). */
	public static Info info(String plush, Set<ModelFlag> flags) {
		return INFOS.computeIfAbsent(Key.of(plush, flags), key -> resolve(plush, flags));
	}

	/** The cached info if {@link #info} has run for this variant, else {@code null}. Any thread. */
	@Nullable
	public static Info cachedInfo(String plush, Set<ModelFlag> flags) {
		return INFOS.get(Key.of(plush, flags));
	}

	private static Info resolve(String plush, Set<ModelFlag> flags) {
		ResourceManager rm = Minecraft.getInstance().getResourceManager();
		// The same appearance the block model draws: a doll whose base geo doesn't resolve renders
		// wholesale as the default doll.
		PlushAppearance appearance = YupAssetResolver.plushAppearance(rm, new PlushVariant(plush, flags));
		Set<ModelFlag> activeFlags = appearance.flags();
		String validated = appearance.id();
		ResourceLocation geo = appearance.model();
		ResourceLocation texture = appearance.texture();
		ResourceLocation spriteId = PlushAtlasNaming.spriteId(texture);

		String animPath = appearance.animation() != null ? appearance.animation().getPath() : null;
		GeoPose pose = PlushShapes.poseFor(animPath);

		String reason = "";
		if (pose.hasMotion()) {
			reason = "idle animation moves";
		} else if (GeckoLibCache.getBakedModels().get(geo) == null) {
			reason = "geo not baked by GeckoLib";
		} else if (spriteId == null || isMissing(blockSprite(spriteId))) {
			reason = "texture not in the block atlas";
		} else {
			double[] bounds = PlushShapes.modelBounds(geo.getPath(), animPath);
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
			YupLog.LOGGER.info("Plush '{}'{} stays on the live renderer: {}", validated,
					activeFlags.isEmpty() ? "" : " " + activeFlags, reason);
		}
		return new Info(validated, activeFlags, geo, texture, spriteId, pose, reason.isEmpty(), reason);
	}

	/**
	 * The baked mesh for a variant at a 16-segment rotation, or {@code null} when it can't be baked (or its
	 * info hasn't been resolved on the main thread yet). Any thread; builds at most once per key.
	 */
	@Nullable
	public static StaticPlushMesh mesh(String plush, Set<ModelFlag> flags, int rotationSegment) {
		Key key = Key.of(plush, flags);
		Info info = INFOS.get(key);
		if (info == null || !info.bakeable()) return null;
		return MESHES.computeIfAbsent(new MeshKey(key, rotationSegment & 15), k -> Optional.ofNullable(build(info, k.rotation()))).orElse(null);
	}

	@Nullable
	private static StaticPlushMesh build(Info info, int rotationSegment) {
		BakedGeoModel model = GeckoLibCache.getBakedModels().get(info.geo());
		if (model == null || info.spriteId() == null) return null;
		TextureAtlasSprite sprite = blockSprite(info.spriteId());
		if (isMissing(sprite)) return null;
		boolean translucent = PlushTextureAtlas.isTranslucent(info.spriteId()) || YupRenderTypes.needsTranslucency(info.plush());
		// Same yaw as PlushBlockRenderer.rotateBlock: -convertToDegrees(segment).
		float yaw = -RotationSegment.convertToDegrees(rotationSegment);
		return new StaticPlushMesh(StaticPlushMesh.bakeQuads(model, info.pose(), sprite, yaw, ModSettings.PLUSH_SEALED_BONES),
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
