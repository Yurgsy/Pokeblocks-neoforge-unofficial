package net.yurgsy.yup.client.renderer.chunk;

import org.joml.Vector3f;

/**
 * Vanilla's entity diffuse lighting ({@code minecraft_mix_light} in the entity shaders, fed by
 * {@code Lighting.setupLevel}'s two fixed world-space lights), evaluated on the CPU.
 * <p>
 * Chunk geometry is not lit by normals — the terrain shaders only multiply the vertex colour by the
 * light map — while GeckoLib block entities are. So a doll baked into the chunk mesh gets the same
 * per-face brightness the live renderer would give it <em>pre-multiplied into its vertex colours</em>
 * (and {@code shade=false} so the terrain path adds no directional shading of its own). Both paths
 * therefore look identical, and a doll flipping between them never pops.
 */
public final class PlushDiffuse {

	private PlushDiffuse() {}

	private static final Vector3f LIGHT_0 = new Vector3f(0.2f, 1.0f, -0.7f).normalize();
	private static final Vector3f LIGHT_1 = new Vector3f(-0.2f, 1.0f, 0.7f).normalize();
	private static final float LIGHT_POWER = 0.6f;
	private static final float AMBIENT_LIGHT = 0.4f;

	/** Brightness factor in {@code [AMBIENT_LIGHT, 1]} for a unit world-space normal. */
	public static float brightness(float nx, float ny, float nz) {
		float light0 = Math.max(0f, LIGHT_0.x * nx + LIGHT_0.y * ny + LIGHT_0.z * nz);
		float light1 = Math.max(0f, LIGHT_1.x * nx + LIGHT_1.y * ny + LIGHT_1.z * nz);
		return Math.min(1f, (light0 + light1) * LIGHT_POWER + AMBIENT_LIGHT);
	}

	/** The brightness as a packed opaque grey in the chunk vertex format's byte order (R lowest). */
	public static int packedColour(float brightness) {
		int channel = Math.round(Math.max(0f, Math.min(1f, brightness)) * 255f);
		return 0xFF000000 | (channel << 16) | (channel << 8) | channel;
	}
}
