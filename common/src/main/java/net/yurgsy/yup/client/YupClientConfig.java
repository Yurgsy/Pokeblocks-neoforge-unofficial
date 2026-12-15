package net.yurgsy.yup.client;

import net.yurgsy.yup.YupLog;
import net.minecraft.client.Minecraft;

import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Properties;

/**
 * Client-only settings: things one player decides for their own machine, unlike {@code YupConfig},
 * which the server owns and syncs. Lives in {@code config/Pokeblocks/client.properties}, is created with
 * defaults on first run and re-read on every resource reload (F3+T), so a change takes effect without a
 * restart.
 */
public final class YupClientConfig {

	private YupClientConfig() {}

	private static final String FILE_NAME = "client.properties";
	private static final String KEY_CHUNK_MESH_PLUSHES = "chunk_mesh_dolls";

	private static volatile boolean chunkMeshPlushes = true;

	/**
	 * Whether still dolls are baked into the chunk mesh (the default) rather than drawn by their block-entity
	 * renderer every frame. The kill switch for the whole chunk-mesh path: off, every doll renders exactly as
	 * before, for shader packs or drivers that misbehave and for A/B comparisons.
	 */
	public static boolean chunkMeshPlushes() {
		return chunkMeshPlushes;
	}

	/** Test / tooling override; the next {@link #reload()} reads the file again. */
	public static void setChunkMeshPlushes(boolean enabled) {
		chunkMeshPlushes = enabled;
	}

	/** (Re)reads the file, writing the defaults first if it doesn't exist. Never throws. */
	public static void reload() {
		Path path = Minecraft.getInstance().gameDirectory.toPath().resolve("config").resolve("Pokeblocks").resolve(FILE_NAME);
		Properties properties = new Properties();
		try {
			if (Files.exists(path)) {
				try (InputStream in = Files.newInputStream(path)) {
					properties.load(in);
				}
			} else {
				Files.createDirectories(path.getParent());
				properties.setProperty(KEY_CHUNK_MESH_PLUSHES, "true");
				try (OutputStream out = Files.newOutputStream(path)) {
					properties.store(out, "Pokeblocks client-side settings (this machine only; re-read on F3+T).\n"
							+ KEY_CHUNK_MESH_PLUSHES + ": bake still dolls into the chunk mesh instead of rendering each one\n"
							+ "every frame. Set to false to force the old per-doll renderer for every doll.");
				}
			}
		} catch (IOException e) {
			YupLog.LOGGER.warn("Could not read {} ({}); using defaults.", path, e.getMessage());
		}
		chunkMeshPlushes = Boolean.parseBoolean(properties.getProperty(KEY_CHUNK_MESH_PLUSHES, "true"));
	}
}
