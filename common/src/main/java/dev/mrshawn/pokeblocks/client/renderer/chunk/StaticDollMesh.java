package dev.mrshawn.pokeblocks.client.renderer.chunk;

import dev.mrshawn.pokeblocks.client.renderer.GeoDepthBias;
import dev.mrshawn.pokeblocks.client.renderer.block.BakedBoneMesh;
import dev.mrshawn.pokeblocks.shape.GeoPose;
import net.minecraft.client.renderer.block.model.BakedQuad;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.core.Direction;
import org.jetbrains.annotations.Nullable;
import org.joml.Matrix3f;
import org.joml.Matrix4f;
import org.joml.Vector3f;
import software.bernie.geckolib.animation.state.BoneSnapshot;
import software.bernie.geckolib.cache.object.BakedGeoModel;
import software.bernie.geckolib.cache.object.GeoBone;
import software.bernie.geckolib.cache.object.GeoCube;
import software.bernie.geckolib.cache.object.GeoQuad;
import software.bernie.geckolib.cache.object.GeoVertex;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;

/**
 * A pokedoll's posed GeckoLib model baked into vanilla {@link BakedQuad}s in block space, ready to be
 * emitted into a chunk section like any block model's geometry.
 * <p>
 * The bake replays exactly what the live renderer does per frame, once: {@code GeoBlockRenderer}'s
 * {@code translate(0.5, 0, 0.5)} and the doll's 16-segment yaw ({@code PokedollBlockRenderer.rotateBlock}),
 * then per bone {@code RenderUtil.prepMatrixForBone} with the bind pose plus the static {@code animation.idle}
 * {@link GeoPose} the way {@code AnimationProcessor} would apply it (rotation added, position and scale
 * replaced; see {@code GeoGeometry} for the same math on the hitbox side), then per cube the pivot
 * rotation {@link BakedBoneMesh#cubeTransform} and GeckoLib's flat-cube normal fix. Vertices land in the
 * same places the live renderer puts them (up to float rounding), so a doll switching render paths doesn't move.
 * <p>
 * Two things differ from the live path on purpose:
 * <ul>
 *   <li><b>Lighting</b> is baked into the vertex colours ({@link DollDiffuse}) because chunk geometry isn't
 *       lit by normals; quads are emitted with {@code shade=false}.</li>
 *   <li><b>Z-fighting</b> can't use the live renderer's eye-space depth bias ({@link GeoDepthBias}) inside a
 *       chunk mesh, so the same coplanar-overlap detection drives a tiny <em>geometric</em> inflate instead:
 *       the outer cube of each fighting pair grows by {@link #ZFIGHT_INFLATE} per depth rank, about its own
 *       centre, in cube space. Abutting cubes are never touched (the detection excludes adjacency), so
 *       continuous surfaces stay seamless; the inflate is far below a texel so nothing visibly thickens.</li>
 * </ul>
 * Pure geometry: no GL, no level access. Safe to build on chunk worker threads as long as the inputs are
 * immutable, which the bind-pose values ({@link GeoBone#getInitialSnapshot()}), cubes and pose are.
 */
public record StaticDollMesh(List<BakedQuad> quads, boolean translucent, TextureAtlasSprite sprite) {

	/**
	 * Geometric outward growth per z-fight depth rank, in blocks. Big enough to beat 24-bit depth precision
	 * out to the ~20 blocks a doll is still legible at, small enough (about 1/50 of a 64px doll texel) to be
	 * invisible as thickness.
	 */
	public static final float ZFIGHT_INFLATE = 0.0015f;

	/**
	 * A bone chain this collapsed renders as nothing (chikorita hides its neck whips with {@code scale: 0});
	 * mirrors {@code GeoGeometry.DEGENERATE_DET}.
	 */
	private static final float DEGENERATE_DET = 1.0e-9f;

	/**
	 * Bakes {@code model} in {@code pose}, rotated by {@code yawDegrees} about the block centre.
	 *
	 * @param sprite the block-atlas region the model's texture was stitched to; {@code null} leaves UVs in
	 *               texture space (tests)
	 */
	public static List<BakedQuad> bakeQuads(BakedGeoModel model, GeoPose pose, @Nullable TextureAtlasSprite sprite, float yawDegrees) {
		return bakeQuads(model, pose, sprite, yawDegrees, Set.of());
	}

	/**
	 * As {@link #bakeQuads(BakedGeoModel, GeoPose, TextureAtlasSprite, float)}, leaving out every bone named in
	 * {@code skippedBones} together with its subtree (e.g. the bones only a sealed plushie shows).
	 */
	public static List<BakedQuad> bakeQuads(BakedGeoModel model, GeoPose pose, @Nullable TextureAtlasSprite sprite, float yawDegrees,
											Set<String> skippedBones) {
		Matrix4f root = new Matrix4f().translation(0.5f, 0f, 0.5f).rotateY((float) Math.toRadians(yawDegrees));
		List<BakedQuad> out = new ArrayList<>();
		for (GeoBone bone : model.topLevelBones()) {
			visit(bone, root, pose, sprite, skippedBones, out);
		}
		return List.copyOf(out);
	}

	private static void visit(GeoBone bone, Matrix4f parent, GeoPose pose, @Nullable TextureAtlasSprite sprite,
							  Set<String> skippedBones, List<BakedQuad> out) {
		if (skippedBones.contains(bone.getName())) return;
		Matrix4f chain = new Matrix4f(parent).mul(boneLocalMatrix(bone, pose.bone(bone.getName())));
		if (Math.abs(chain.determinant3x3()) < DEGENERATE_DET) return;

		if (!bone.isHidden()) {
			Matrix3f chainNormal = chain.normal(new Matrix3f());
			emitCubes(bone.getCubes(), chain, chainNormal, sprite, out);
		}
		if (!bone.isHidingChildren()) {
			for (GeoBone child : bone.getChildBones()) {
				visit(child, chain, pose, sprite, skippedBones, out);
			}
		}
	}

	/**
	 * The bone's local transform under {@code bonePose}, read from its bind values. GeckoLib saves the bind
	 * pose as the bone's initial snapshot the first time an animation processor registers the model; before
	 * that the live fields <em>are</em> the bind values (nothing has animated them yet), so either source is
	 * correct and neither races with the render thread.
	 */
	static Matrix4f boneLocalMatrix(GeoBone bone, @Nullable GeoPose.BonePose bonePose) {
		BoneSnapshot bind = bone.getInitialSnapshot();
		float rotX, rotY, rotZ, posX, posY, posZ, scaleX, scaleY, scaleZ;
		if (bind != null) {
			rotX = bind.getRotX(); rotY = bind.getRotY(); rotZ = bind.getRotZ();
			posX = bind.getOffsetX(); posY = bind.getOffsetY(); posZ = bind.getOffsetZ();
			scaleX = bind.getScaleX(); scaleY = bind.getScaleY(); scaleZ = bind.getScaleZ();
		} else {
			rotX = bone.getRotX(); rotY = bone.getRotY(); rotZ = bone.getRotZ();
			posX = bone.getPosX(); posY = bone.getPosY(); posZ = bone.getPosZ();
			scaleX = bone.getScaleX(); scaleY = bone.getScaleY(); scaleZ = bone.getScaleZ();
		}
		return boneLocalMatrix(bone.getPivotX(), bone.getPivotY(), bone.getPivotZ(),
				rotX, rotY, rotZ, posX, posY, posZ, scaleX, scaleY, scaleZ, bonePose);
	}

	/**
	 * {@code RenderUtil.prepMatrixForBone} as a matrix: {@code T(-posX, posY, posZ)/16 . T(pivot/16) . Rz.Ry.Rx .
	 * S . T(-pivot/16)}, with the pose overlaid the way {@code AnimationProcessor} does: rotation <i>added</i> to
	 * the bind rotation with GeckoLib's baked signs ({@code toRadians(-x), toRadians(-y), toRadians(+z)}), position
	 * and scale <i>replacing</i> the bind values. Pivot and bind rotation are GeckoLib's already-baked values
	 * (pivot X negated, rotation in radians with signs applied); pose values are raw animation-file units.
	 */
	public static Matrix4f boneLocalMatrix(float pivotX, float pivotY, float pivotZ,
										   float bindRotX, float bindRotY, float bindRotZ,
										   float bindPosX, float bindPosY, float bindPosZ,
										   float bindScaleX, float bindScaleY, float bindScaleZ,
										   @Nullable GeoPose.BonePose pose) {
		float rotX = bindRotX, rotY = bindRotY, rotZ = bindRotZ;
		float posX = bindPosX, posY = bindPosY, posZ = bindPosZ;
		float scaleX = bindScaleX, scaleY = bindScaleY, scaleZ = bindScaleZ;
		if (pose != null) {
			double[] rotation = pose.rotationDeg();
			if (rotation != null) {
				rotX += (float) Math.toRadians(-rotation[0]);
				rotY += (float) Math.toRadians(-rotation[1]);
				rotZ += (float) Math.toRadians(rotation[2]);
			}
			double[] position = pose.positionPx();
			if (position != null) {
				posX = (float) position[0];
				posY = (float) position[1];
				posZ = (float) position[2];
			}
			double[] scale = pose.scale();
			if (scale != null) {
				scaleX = (float) scale[0];
				scaleY = (float) scale[1];
				scaleZ = (float) scale[2];
			}
		}
		return new Matrix4f()
				.translation(-posX / 16f, posY / 16f, posZ / 16f)
				.translate(pivotX / 16f, pivotY / 16f, pivotZ / 16f)
				.rotateZ(rotZ).rotateY(rotY).rotateX(rotX)
				.scale(scaleX, scaleY, scaleZ)
				.translate(-pivotX / 16f, -pivotY / 16f, -pivotZ / 16f);
	}

	private static void emitCubes(List<GeoCube> cubes, Matrix4f chain, Matrix3f chainNormal,
								  @Nullable TextureAtlasSprite sprite, List<BakedQuad> out) {
		int[] ranks = GeoDepthBias.computeRanks(cubes);
		Matrix4f cubePose = new Matrix4f();
		Matrix3f cubeNormal = new Matrix3f();
		Matrix4f full = new Matrix4f();
		Matrix3f fullNormal = new Matrix3f();
		Vector3f normal = new Vector3f();
		Vector3f position = new Vector3f();
		float[] centre = new float[3];

		for (int i = 0; i < cubes.size(); i++) {
			GeoCube cube = cubes.get(i);
			BakedBoneMesh.cubeTransform(cube, cubePose, cubeNormal);
			full.set(chain).mul(cubePose);
			fullNormal.set(chainNormal).mul(cubeNormal);
			int flatFlags = BakedBoneMesh.flatFlags(cube);
			float inflate = ranks[i] * ZFIGHT_INFLATE;
			if (inflate > 0) cubeCentre(cube, centre);

			for (GeoQuad quad : cube.quads()) {
				if (quad == null) continue;

				fullNormal.transform(quad.normal(), normal);
				BakedBoneMesh.fixFlatNormal(normal, flatFlags);
				if (normal.lengthSquared() > 0) normal.normalize();
				int colour = DollDiffuse.packedColour(DollDiffuse.brightness(normal.x, normal.y, normal.z));
				int packedNormal = packNormal(normal);

				int[] data = new int[32];
				GeoVertex[] vertices = quad.vertices();
				for (int v = 0; v < 4; v++) {
					GeoVertex vertex = vertices[v];
					position.set(vertex.position());
					if (inflate > 0) inflateAboutCentre(position, centre, inflate);
					full.transformPosition(position);
					float u = vertex.texU();
					float w = vertex.texV();
					if (sprite != null) {
						u = sprite.getU(u);
						w = sprite.getV(w);
					}
					int o = v * 8;
					data[o] = Float.floatToRawIntBits(position.x);
					data[o + 1] = Float.floatToRawIntBits(position.y);
					data[o + 2] = Float.floatToRawIntBits(position.z);
					data[o + 3] = colour;
					data[o + 4] = Float.floatToRawIntBits(u);
					data[o + 5] = Float.floatToRawIntBits(w);
					data[o + 6] = 0; // light map, filled by the chunk renderer
					data[o + 7] = packedNormal;
				}
				out.add(new BakedQuad(data, -1, Direction.getNearest(normal.x, normal.y, normal.z), sprite, false));
			}
		}
	}

	/** Centre of a cube's vertices in bone space (pre cube-rotation), for the z-fight inflate. */
	private static void cubeCentre(GeoCube cube, float[] centre) {
		float minX = Float.POSITIVE_INFINITY, minY = Float.POSITIVE_INFINITY, minZ = Float.POSITIVE_INFINITY;
		float maxX = Float.NEGATIVE_INFINITY, maxY = Float.NEGATIVE_INFINITY, maxZ = Float.NEGATIVE_INFINITY;
		for (GeoQuad quad : cube.quads()) {
			if (quad == null) continue;
			for (GeoVertex vertex : quad.vertices()) {
				Vector3f p = vertex.position();
				minX = Math.min(minX, p.x); maxX = Math.max(maxX, p.x);
				minY = Math.min(minY, p.y); maxY = Math.max(maxY, p.y);
				minZ = Math.min(minZ, p.z); maxZ = Math.max(maxZ, p.z);
			}
		}
		centre[0] = (minX + maxX) * 0.5f;
		centre[1] = (minY + maxY) * 0.5f;
		centre[2] = (minZ + maxZ) * 0.5f;
	}

	/** Moves an axis-aligned cube vertex {@code amount} away from the cube centre on every axis it isn't centred on. */
	public static void inflateAboutCentre(Vector3f position, float[] centre, float amount) {
		position.x += Math.signum(position.x - centre[0]) * amount;
		position.y += Math.signum(position.y - centre[1]) * amount;
		position.z += Math.signum(position.z - centre[2]) * amount;
	}

	private static int packNormal(Vector3f normal) {
		return ((int) (normal.x * 127f) & 0xFF) | (((int) (normal.y * 127f) & 0xFF) << 8) | (((int) (normal.z * 127f) & 0xFF) << 16);
	}
}
