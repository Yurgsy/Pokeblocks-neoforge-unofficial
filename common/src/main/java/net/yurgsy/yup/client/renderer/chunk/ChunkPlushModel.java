package net.yurgsy.yup.client.renderer.chunk;

import net.yurgsy.yup.block.custom.PlushBlock;
import net.yurgsy.yup.block.entity.PlushRenderSnapshot;
import net.yurgsy.yup.block.entity.custom.PlushBlockEntity;
import net.yurgsy.yup.client.model.YupAssetResolver;
import net.yurgsy.yup.client.renderer.atlas.PlushAtlasNaming;
import net.yurgsy.yup.constants.ModSettings;
import net.minecraft.client.renderer.block.BlockModelShaper;
import net.minecraft.client.renderer.block.model.BakedQuad;
import net.minecraft.client.renderer.block.model.ItemOverrides;
import net.minecraft.client.renderer.block.model.ItemTransforms;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.client.resources.model.BakedModel;
import net.minecraft.client.resources.model.ModelResourceLocation;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.BlockAndTintGetter;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import org.jetbrains.annotations.Nullable;

import java.util.List;
import java.util.function.BiConsumer;

/**
 * The pokedoll block's baked model: the loader-neutral half of the chunk-mesh doll path.
 * <p>
 * Vanilla's {@code BakedModel} has no way to see the block entity, so the vanilla methods here return no
 * geometry; each loader subclass plugs into its own block-entity-aware hook ({@code ModelData} on
 * NeoForge/Forge, {@code RenderDataBlockEntity} + {@code emitBlockQuads} on Fabric) and uses
 * {@link #meshFor} to turn the doll's {@link PlushRenderSnapshot} into quads. A doll whose snapshot says
 * {@code baked=false} contributes nothing — its {@code PlushBlockRenderer} draws it instead.
 * <p>
 * Installed for every doll block state by {@link #installFor} from each loader's model-baking hook, so no
 * JSON model is ever consulted for the block (the blockstate/model files only exist to keep vanilla's model
 * loader quiet and to name a particle texture).
 */
public abstract class ChunkPlushModel implements BakedModel {

	/** Reads the doll at {@code pos} off the compile region; {@code null} when it isn't a pokedoll. */
	@Nullable
	protected static PlushRenderSnapshot snapshotAt(BlockAndTintGetter level, BlockPos pos) {
		BlockEntity be = level.getBlockEntity(pos);
		return be instanceof PlushBlockEntity plushEntity ? plushEntity.renderSnapshot() : null;
	}

	/**
	 * The baked mesh for a snapshot at the block's rotation, or {@code null} if the doll is live / unbakeable.
	 * {@code state} may be {@code null} (NeoForge's particle-sprite query has no state); rotation 0 is used
	 * then, which doesn't change the sprite.
	 */
	@Nullable
	protected static StaticPlushMesh meshFor(@Nullable PlushRenderSnapshot snapshot, @Nullable BlockState state) {
		if (snapshot == null || !snapshot.baked()) return null;
		int rotation = state != null && state.hasProperty(PlushBlock.ROTATION) ? state.getValue(PlushBlock.ROTATION) : 0;
		return StaticPlushMeshes.mesh(snapshot.plush(), snapshot.flags(), rotation);
	}

	/** Puts {@code model} in for every block state of {@code block} (never its {@code inventory} item variant). */
	public static void installFor(Block block, BakedModel model, BiConsumer<ModelResourceLocation, BakedModel> put) {
		for (BlockState state : block.getStateDefinition().getPossibleStates()) {
			put.accept(BlockModelShaper.stateToModelLocation(state), model);
		}
	}

	// --- Vanilla BakedModel: no block entity in sight, so no geometry ------------------------------------

	@Override
	public List<BakedQuad> getQuads(@Nullable BlockState state, @Nullable Direction direction, RandomSource random) {
		return List.of();
	}

	/** Decided per doll in the loader hooks (always off); the vanilla flag only matters for the no-data path. */
	@Override
	public boolean useAmbientOcclusion() {
		return false;
	}

	@Override
	public boolean isGui3d() {
		return false;
	}

	@Override
	public boolean usesBlockLight() {
		return true;
	}

	@Override
	public boolean isCustomRenderer() {
		return false;
	}

	/** The default doll's texture; the loader hooks return the actual doll's sprite when they have the data. */
	@Override
	public TextureAtlasSprite getParticleIcon() {
		ResourceLocation spriteId = PlushAtlasNaming.spriteId(
				YupAssetResolver.loc("textures/block/plush_" + ModSettings.DEFAULT_PLUSH + "_texture.png"));
		return StaticPlushMeshes.blockSprite(spriteId);
	}

	@Override
	public ItemTransforms getTransforms() {
		return ItemTransforms.NO_TRANSFORMS;
	}

	@Override
	public ItemOverrides getOverrides() {
		return ItemOverrides.EMPTY;
	}
}
