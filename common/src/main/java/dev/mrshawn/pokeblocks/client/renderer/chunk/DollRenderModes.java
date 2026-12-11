package dev.mrshawn.pokeblocks.client.renderer.chunk;

import dev.mrshawn.pokeblocks.block.entity.DollRenderMode;
import dev.mrshawn.pokeblocks.block.entity.custom.PokedollBlockEntity;
import dev.mrshawn.pokeblocks.client.PokeblocksClientConfig;
import dev.mrshawn.pokeblocks.client.screen.CompendiumScreen;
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
 * ({@link DollRenderMode#BAKED}) or by its GeckoLib block-entity renderer ({@link DollRenderMode#LIVE}),
 * and flips it (re-meshing its section) when the answer changes.
 * <p>
 * A doll is live while anything about it is in motion or render-time: its model's idle animation moves,
 * it is gigantic (reaches past its section, see {@code CullAwareGeoBlockRenderer}), it is squishing (held
 * for {@link #HOLD_TICKS} after the last click so rapid squeaking re-meshes once, not per click), or the
 * compendium is open (dolls turn toward the camera). Everything else is baked.
 * <p>
 * Runs once per client tick over every tracked doll (block entities register themselves via
 * {@link PokedollBlockEntity#setClientRenderHooks} when they get a client level): a handful of field
 * reads each, so thousands of dolls cost a fraction of a millisecond. The same {@link #evaluate} also
 * produces a doll's first mode when its data arrives, so a section's first compile already knows.
 * Main thread only.
 */
public final class DollRenderModes {

	private DollRenderModes() {}

	/** Ticks a doll stays live after its last squish. */
	public static final long HOLD_TICKS = 40;

	private static final Set<PokedollBlockEntity> DOLLS = Collections.newSetFromMap(new IdentityHashMap<>());

	public static void track(PokedollBlockEntity doll) {
		DOLLS.add(doll);
	}

	public static void untrack(PokedollBlockEntity doll) {
		DOLLS.remove(doll);
	}

	/** Marks the doll's chunk section for an (asynchronous) rebuild. */
	public static void remesh(PokedollBlockEntity doll) {
		Minecraft mc = Minecraft.getInstance();
		if (mc.levelRenderer == null) return;
		BlockPos pos = doll.getBlockPos();
		mc.levelRenderer.setSectionDirty(SectionPos.blockToSectionCoord(pos.getX()),
				SectionPos.blockToSectionCoord(pos.getY()), SectionPos.blockToSectionCoord(pos.getZ()));
	}

	/** The mode this doll should be in right now. Main thread. */
	public static DollRenderMode evaluate(PokedollBlockEntity doll) {
		if (!PokeblocksClientConfig.chunkMeshDolls()) return DollRenderMode.LIVE;
		if (doll.isGigantic()) return DollRenderMode.LIVE;
		Level level = doll.getLevel();
		if (level == null) return DollRenderMode.LIVE;

		StaticDollMeshes.Info info = StaticDollMeshes.info(doll.getPokemon(), doll.activeFlags());
		if (!info.bakeable()) return DollRenderMode.LIVE;

		long now = level.getGameTime();
		long squish = doll.squishStartTick();
		if (squish >= 0 && now - squish <= HOLD_TICKS) return DollRenderMode.LIVE;
		if (CompendiumScreen.isOpen()) return DollRenderMode.LIVE;
		return DollRenderMode.BAKED;
	}

	/** Once per client tick: re-evaluates every tracked doll and flips the ones whose answer changed. */
	public static void tick(Minecraft mc) {
		if (mc.level == null) {
			if (!DOLLS.isEmpty()) DOLLS.clear();
			return;
		}
		if (DOLLS.isEmpty()) return;
		// Copy: applyClientRenderMode never mutates DOLLS, but keep the iteration independent of callbacks.
		List<PokedollBlockEntity> dolls = new ArrayList<>(DOLLS);
		for (PokedollBlockEntity doll : dolls) {
			if (doll.isRemoved() || doll.getLevel() != mc.level) {
				DOLLS.remove(doll);
				continue;
			}
			doll.applyClientRenderMode(evaluate(doll));
		}
	}

	/**
	 * After a resource reload: every variant's info was dropped (models re-baked, atlas re-stitched), so
	 * re-decide every doll now rather than one tick later. Vanilla re-renders all sections on reload anyway.
	 */
	public static void onResourceReload() {
		for (PokedollBlockEntity doll : new ArrayList<>(DOLLS)) {
			if (!doll.isRemoved()) doll.applyClientRenderMode(evaluate(doll));
		}
	}

	/** Debug / test hook: how many dolls are tracked on this client. */
	public static int trackedCount() {
		return DOLLS.size();
	}
}
