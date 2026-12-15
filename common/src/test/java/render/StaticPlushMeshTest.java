package render;

import net.yurgsy.yup.client.renderer.chunk.PlushDiffuse;
import net.yurgsy.yup.client.renderer.chunk.StaticPlushMesh;
import net.yurgsy.yup.shape.Affine3;
import net.yurgsy.yup.shape.GeoPose;
import net.minecraft.client.renderer.block.model.BakedQuad;
import net.minecraft.core.Direction;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;
import org.joml.Vector3f;
import org.junit.jupiter.api.Test;
import software.bernie.geckolib.cache.object.BakedGeoModel;
import software.bernie.geckolib.cache.object.GeoBone;
import software.bernie.geckolib.cache.object.GeoCube;
import software.bernie.geckolib.cache.object.GeoQuad;
import software.bernie.geckolib.cache.object.GeoVertex;

import java.nio.charset.StandardCharsets;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Pins the chunk-mesh doll bake to the live renderer's math and to vanilla's chunk vertex layout:
 * <ul>
 *   <li>{@link StaticPlushMesh#boneLocalMatrix} must equal the {@code T(-pos) . T(pivot) . Rz.Ry.Rx . S . T(-pivot)}
 *       chain the hitbox pipeline ({@code GeoGeometry.boneLocal}, mirrored here with {@link Affine3}) uses for
 *       the same bind + pose, since both claim to replay {@code RenderUtil.prepMatrixForBone};</li>
 *   <li>a baked unit cube lands at the block centre, rotated by the 16-segment yaw, with entity-style diffuse
 *       in its vertex colours, {@code shade=false}, nearest-axis directions and texture-space UVs;</li>
 *   <li>the z-fight inflate grows a cube about its centre and leaves flat axes alone.</li>
 * </ul>
 */
class StaticPlushMeshTest {

	private static final float EPS = 1e-5f;

	@Test
	void boneLocalMatrixMatchesHitboxPipelineChain() throws Exception {
		// Raw animation-file values, as GeoPose parses them.
		GeoPose pose = GeoPose.parse(("{\"animations\":{\"animation.idle\":{\"bones\":{\"body\":{"
				+ "\"rotation\":[12.5,-30,7],\"position\":[1,2,-3],\"scale\":[0.5,2,1]}}}}}")
				.getBytes(StandardCharsets.UTF_8));
		GeoPose.BonePose bonePose = pose.bone("body");

		// GeckoLib's baked bone values: pivot X negated and /1 (pixels), rotation (-x, -y, +z) in radians.
		double[] rawPivot = {4, 10, -2};
		double[] rawBindRotation = {20, 45, -10};
		float pivotX = (float) -rawPivot[0], pivotY = (float) rawPivot[1], pivotZ = (float) rawPivot[2];
		float bindRotX = (float) Math.toRadians(-rawBindRotation[0]);
		float bindRotY = (float) Math.toRadians(-rawBindRotation[1]);
		float bindRotZ = (float) Math.toRadians(rawBindRotation[2]);

		Matrix4f actual = StaticPlushMesh.boneLocalMatrix(pivotX, pivotY, pivotZ,
				bindRotX, bindRotY, bindRotZ, 0, 0, 0, 1, 1, 1, bonePose);

		// GeoGeometry.boneLocal, verbatim.
		double rotX = rawBindRotation[0] + 12.5, rotY = rawBindRotation[1] + -30, rotZ = rawBindRotation[2] + 7;
		double px = -rawPivot[0] / 16.0, py = rawPivot[1] / 16.0, pz = rawPivot[2] / 16.0;
		Affine3 expected = Affine3.identity()
				.translate(-1 / 16.0, 2 / 16.0, -3 / 16.0)
				.translate(px, py, pz)
				.rotateZYX(Math.toRadians(rotZ), Math.toRadians(-rotY), Math.toRadians(-rotX))
				.scale(0.5, 2, 1)
				.translate(-px, -py, -pz);

		double[] out = new double[3];
		Vector3f probe = new Vector3f();
		for (float[] p : new float[][]{{0, 0, 0}, {0.3f, 0.1f, -0.2f}, {-0.5f, 1.2f, 0.4f}}) {
			expected.transform(p[0], p[1], p[2], out);
			actual.transformPosition(probe.set(p[0], p[1], p[2]));
			assertEquals(out[0], probe.x, 1e-4, "x for " + p[0] + "," + p[1] + "," + p[2]);
			assertEquals(out[1], probe.y, 1e-4, "y for " + p[0] + "," + p[1] + "," + p[2]);
			assertEquals(out[2], probe.z, 1e-4, "z for " + p[0] + "," + p[1] + "," + p[2]);
		}
	}

	@Test
	void unitCubeBakesIntoBlockSpaceWithDiffuseColoursAndNoShade() {
		GeoBone bone = new GeoBone(null, "root", false, null, false, false);
		// An 8px cube centred on the origin, 0..8px tall: x,z in [-4, 4]/16, y in [0, 8]/16.
		bone.getCubes().add(new GeoCube(BakedBoneMeshTest.boxQuads(-0.25f, 0f, -0.25f, 0.25f, 0.5f, 0.25f, false),
				Vec3.ZERO, Vec3.ZERO, new Vec3(8, 8, 8), 0, false));
		BakedGeoModel model = new BakedGeoModel(List.of(bone), null);

		List<BakedQuad> quads = StaticPlushMesh.bakeQuads(model, GeoPose.EMPTY, null, 0f);
		assertEquals(6, quads.size());

		for (BakedQuad quad : quads) {
			assertFalse(quad.isShade(), "shade must be baked into colours, not applied by the chunk renderer");
			assertEquals(-1, quad.getTintIndex());
			int[] data = quad.getVertices();
			assertEquals(32, data.length);
			for (int v = 0; v < 4; v++) {
				float x = Float.intBitsToFloat(data[v * 8]);
				float y = Float.intBitsToFloat(data[v * 8 + 1]);
				float z = Float.intBitsToFloat(data[v * 8 + 2]);
				// Block space: the renderer's translate(0.5, 0, 0.5).
				assertTrue(Math.abs(x - 0.5f) <= 0.25f + EPS && y >= -EPS && y <= 0.5f + EPS && Math.abs(z - 0.5f) <= 0.25f + EPS,
						"vertex outside the expected cube: " + x + "," + y + "," + z);
				int colour = data[v * 8 + 3];
				int expected = PlushDiffuse.packedColour(PlushDiffuse.brightness(
						quad.getDirection().getStepX(), quad.getDirection().getStepY(), quad.getDirection().getStepZ()));
				assertEquals(expected, colour, "diffuse colour for " + quad.getDirection());
				assertEquals(0, data[v * 8 + 6], "light map left for the chunk renderer");
			}
		}
		// Up is the brightest face, down the darkest, exactly like the entity shader.
		int up = quads.stream().filter(q -> q.getDirection() == Direction.UP).findFirst().orElseThrow().getVertices()[3] & 0xFF;
		int down = quads.stream().filter(q -> q.getDirection() == Direction.DOWN).findFirst().orElseThrow().getVertices()[3] & 0xFF;
		assertEquals(255, up);
		assertEquals(Math.round(0.4f * 255f), down);
	}

	@Test
	void yawRotatesAboutTheBlockCentre() {
		GeoBone bone = new GeoBone(null, "root", false, null, false, false);
		// A cube offset toward +z (model space), so a 90-degree yaw visibly moves it.
		bone.getCubes().add(new GeoCube(BakedBoneMeshTest.boxQuads(-0.0625f, 0f, 0.25f, 0.0625f, 0.125f, 0.375f, false),
				Vec3.ZERO, Vec3.ZERO, new Vec3(2, 2, 2), 0, false));
		BakedGeoModel model = new BakedGeoModel(List.of(bone), null);

		float[] centre0 = centreOf(StaticPlushMesh.bakeQuads(model, GeoPose.EMPTY, null, 0f));
		float[] centre90 = centreOf(StaticPlushMesh.bakeQuads(model, GeoPose.EMPTY, null, 90f));

		assertEquals(0.5f, centre0[0], 1e-4);
		assertEquals(0.5f + 0.3125f, centre0[2], 1e-4);
		// Axis.YP.rotationDegrees(90) maps +z to +x.
		assertEquals(0.5f + 0.3125f, centre90[0], 1e-4);
		assertEquals(0.5f, centre90[2], 1e-4);
	}

	@Test
	void zeroScalePoseCullsTheBoneAndItsChildren() throws Exception {
		GeoBone root = new GeoBone(null, "root", false, null, false, false);
		GeoBone hidden = new GeoBone(root, "neck", false, null, false, false);
		root.getChildBones().add(hidden);
		hidden.getCubes().add(new GeoCube(BakedBoneMeshTest.boxQuads(-0.1f, 0f, -0.1f, 0.1f, 0.2f, 0.1f, false),
				Vec3.ZERO, Vec3.ZERO, new Vec3(3.2, 3.2, 3.2), 0, false));
		GeoPose pose = GeoPose.parse("{\"animations\":{\"animation.idle\":{\"bones\":{\"neck\":{\"scale\":0}}}}}"
				.getBytes(StandardCharsets.UTF_8));

		assertTrue(StaticPlushMesh.bakeQuads(new BakedGeoModel(List.of(root), null), pose, null, 0f).isEmpty());
		assertEquals(6, StaticPlushMesh.bakeQuads(new BakedGeoModel(List.of(root), null), GeoPose.EMPTY, null, 0f).size());
	}

	@Test
	void diffuseMatchesTheEntityShaderFormula() {
		Vector3f light0 = new Vector3f(0.2f, 1f, -0.7f).normalize();
		Vector3f light1 = new Vector3f(-0.2f, 1f, 0.7f).normalize();
		float[][] normals = {{0, 1, 0}, {0, -1, 0}, {1, 0, 0}, {-1, 0, 0}, {0, 0, 1}, {0, 0, -1}, {0.577f, 0.577f, 0.577f}};
		for (float[] n : normals) {
			float expected = Math.min(1f, (Math.max(0f, light0.dot(n[0], n[1], n[2])) + Math.max(0f, light1.dot(n[0], n[1], n[2]))) * 0.6f + 0.4f);
			assertEquals(expected, PlushDiffuse.brightness(n[0], n[1], n[2]), 1e-6f);
		}
		assertEquals(0xFFFFFFFF, PlushDiffuse.packedColour(1f));
		assertEquals(0xFF666666, PlushDiffuse.packedColour(0.4f));
	}

	@Test
	void inflateGrowsAboutTheCentreAndSkipsFlatAxes() {
		float[] centre = {0f, 0.5f, 0f};
		Vector3f corner = new Vector3f(0.25f, 1f, -0.25f);
		StaticPlushMesh.inflateAboutCentre(corner, centre, 0.01f);
		assertEquals(0.26f, corner.x, EPS);
		assertEquals(1.01f, corner.y, EPS);
		assertEquals(-0.26f, corner.z, EPS);

		Vector3f onFlatAxis = new Vector3f(0f, 0.5f, 0.1f);
		StaticPlushMesh.inflateAboutCentre(onFlatAxis, centre, 0.01f);
		assertEquals(0f, onFlatAxis.x, EPS);
		assertEquals(0.5f, onFlatAxis.y, EPS);
		assertEquals(0.11f, onFlatAxis.z, EPS);
	}

	private static float[] centreOf(List<BakedQuad> quads) {
		float[] sum = new float[3];
		int count = 0;
		for (BakedQuad quad : quads) {
			int[] data = quad.getVertices();
			for (int v = 0; v < 4; v++) {
				sum[0] += Float.intBitsToFloat(data[v * 8]);
				sum[1] += Float.intBitsToFloat(data[v * 8 + 1]);
				sum[2] += Float.intBitsToFloat(data[v * 8 + 2]);
				count++;
			}
		}
		return new float[]{sum[0] / count, sum[1] / count, sum[2] / count};
	}
}
