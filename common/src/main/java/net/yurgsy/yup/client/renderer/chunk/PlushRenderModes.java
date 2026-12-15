package net.yurgsy.yup.client.renderer.chunk;

import net.yurgsy.yup.block.entity.PlushRenderMode;
import net.yurgsy.yup.block.entity.custom.PlushBlockEntity;
import net.yurgsy.yup.client.YupClientConfig;
import net.yurgsy.yup.client.screen.CompendiumScreen;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.core.SectionPos;
import net.minecraft.world.level.Level;

import java.util.ArrayList;
import java.util.Collections;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Set;

/**
 * Decides, per placed pokedoll on the client, whether it is drawn by the chunk mesh
 * ({@link PlushRenderMode#BAKED}) or by its GeckoLib block-entity renderer ({@link PlushRenderMode#LIVE}),
 * and flips it (re-meshing its section) when the answer changes.
 * <p>
 * A doll is live while anything about it is in motion or render-time: its model's idle animation moves,
 * it is gigantic (reaches past its section, see {@code CullAwareGeoBlockRenderer}), it is squishing (held
 * for {@link #HOLD_TICKS} after the last click so rapid squeaking re-meshes once, not per click), or the
 * compendium is open (dolls turn toward the camera). Everything else is baked.
 * <p>
 * Runs once per client tick over every tracked doll (block entities register themselves via
 * {@link PlushBlockEntity#setClientRenderHooks} when they get a client level): a handful of field
 * reads each, so thousands of dolls cost a fraction of a millisecond. The same {@link #evaluate} also
 * produces a doll's first mode when its data arrives, so a section's first compile already knows.
 * Main thread only.
 */
public final class PlushRenderModes {

	private PlushRenderModes() {}

	/** Ticks a doll stays live after its last squish. */
	public static final long HOLD_TICKS = 40;

	private static final Set<PlushBlockEntity> DOLLS = Collections.newSetFromMap(new IdentityHashMap<>());

	public static void track(PlushBlockEntity plushEntity) {
		DOLLS.add(plushEntity);
	}

	public static void untrack(PlushBlockEntity plushEntity) {
		DOLLS.remove(plushEntity);
	}

	/** Marks the doll's chunk section for an (asynchronous) rebuild. */
	public static void remesh(PlushBlockEntity plushEntity) {
		Minecraft mc = Minecraft.getInstance();
		if (mc.levelRenderer == null) return;
		BlockPos pos = plushEntity.getBlockPos();
		mc.levelRenderer.setSectionDirty(SectionPos.blockToSectionCoord(pos.getX()),
				SectionPos.blockToSectionCoord(pos.getY()), SectionPos.blockToSectionCoord(pos.getZ()));
	}

	/** The mode this doll should be in right now. Main thread. */
	public static PlushRenderMode evaluate(PlushBlockEntity plushEntity) {
		if (!YupClientConfig.chunkMeshPlushes()) return PlushRenderMode.LIVE;
		if (plushEntity.isGigantic()) return PlushRenderMode.LIVE;
		Level level = plushEntity.getLevel();
		if (level == null) return PlushRenderMode.LIVE;

		StaticPlushMeshes.Info info = StaticPlushMeshes.info(plushEntity.getPlushId(), plushEntity.activeFlags());
		if (!info.bakeable()) return PlushRenderMode.LIVE;

		long now = level.getGameTime();
		long squish = plushEntity.squishStartTick();
		if (squish >= 0 && now - squish <= HOLD_TICKS) return PlushRenderMode.LIVE;
		if (CompendiumScreen.isOpen()) return PlushRenderMode.LIVE;
		return PlushRenderMode.BAKED;
	}

	/** Once per client tick: re-evaluates every tracked doll and flips the ones whose answer changed. */
	public static void tick(Minecraft mc) {
		if (mc.level == null) {
			if (!DOLLS.isEmpty()) DOLLS.clear();
			return;
		}
		if (DOLLS.isEmpty()) return;
		// Copy: applyClientRenderMode never mutates DOLLS, but keep the iteration independent of callbacks.
		List<PlushBlockEntity> plushes = new ArrayList<>(DOLLS);
		for (PlushBlockEntity plushEntity : plushes) {
			if (plushEntity.isRemoved() || plushEntity.getLevel() != mc.level) {
				DOLLS.remove(plushEntity);
				continue;
			}
			plushEntity.applyClientRenderMode(evaluate(plushEntity));
		}
	}

	/**
	 * After a resource reload: every variant's info was dropped (models re-baked, atlas re-stitched), so
	 * re-decide every doll now rather than one tick later. Vanilla re-renders all sections on reload anyway.
	 */
	public static void onResourceReload() {
		for (PlushBlockEntity plushEntity : new ArrayList<>(DOLLS)) {
			if (!plushEntity.isRemoved()) plushEntity.applyClientRenderMode(evaluate(plushEntity));
		}
	}

	/** Debug / test hook: how many dolls are tracked on this client. */
	public static int trackedCount() {
		return DOLLS.size();
	}
}
