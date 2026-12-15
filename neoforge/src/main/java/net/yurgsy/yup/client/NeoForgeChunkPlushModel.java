package net.yurgsy.yup.client;

import net.yurgsy.yup.block.entity.PlushRenderSnapshot;
import net.yurgsy.yup.client.renderer.chunk.ChunkPlushModel;
import net.yurgsy.yup.client.renderer.chunk.StaticPlushMesh;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.block.model.BakedQuad;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.BlockAndTintGetter;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.client.ChunkRenderTypeSet;
import net.neoforged.neoforge.client.model.data.ModelData;
import net.neoforged.neoforge.client.model.data.ModelProperty;
import net.neoforged.neoforge.common.util.TriState;
import org.jetbrains.annotations.Nullable;

import java.util.List;

/**
 * NeoForge half of the chunk-mesh doll path. The section compiler asks {@link #getModelData} with the
 * compile region, which is where the doll's {@link PlushRenderSnapshot} is read off its block entity and
 * attached as model data; the quad and render-type queries then work from that snapshot alone, so the
 * worker never touches the block entity again. Sodium/Embeddium on NeoForge drive the same methods.
 */
public final class NeoForgeChunkPlushModel extends ChunkPlushModel {

	public static final NeoForgeChunkPlushModel INSTANCE = new NeoForgeChunkPlushModel();

	private static final ModelProperty<PlushRenderSnapshot> SNAPSHOT = new ModelProperty<>();

	private NeoForgeChunkPlushModel() {}

	@Override
	public ModelData getModelData(BlockAndTintGetter level, BlockPos pos, BlockState state, ModelData modelData) {
		PlushRenderSnapshot snapshot = snapshotAt(level, pos);
		return snapshot == null ? modelData : modelData.derive().with(SNAPSHOT, snapshot).build();
	}

	@Override
	public List<BakedQuad> getQuads(@Nullable BlockState state, @Nullable Direction side, RandomSource rand, ModelData data, @Nullable RenderType renderType) {
		if (side != null || state == null) return List.of();
		StaticPlushMesh mesh = meshFor(data.get(SNAPSHOT), state);
		if (mesh == null) return List.of();
		if (renderType != null && renderType != layerOf(mesh)) return List.of();
		return mesh.quads();
	}

	@Override
	public ChunkRenderTypeSet getRenderTypes(BlockState state, RandomSource rand, ModelData data) {
		StaticPlushMesh mesh = meshFor(data.get(SNAPSHOT), state);
		return mesh == null ? ChunkRenderTypeSet.none() : ChunkRenderTypeSet.of(layerOf(mesh));
	}

	/** Lighting is pre-baked into the vertex colours; AO on top would darken the doll twice. */
	@Override
	public TriState useAmbientOcclusion(BlockState state, ModelData data, RenderType renderType) {
		return TriState.FALSE;
	}

	@Override
	public TextureAtlasSprite getParticleIcon(ModelData data) {
		PlushRenderSnapshot snapshot = data.get(SNAPSHOT);
		if (snapshot != null) {
			StaticPlushMesh mesh = meshFor(snapshot, null);
			if (mesh != null) return mesh.sprite();
		}
		return getParticleIcon();
	}

	private static RenderType layerOf(StaticPlushMesh mesh) {
		return mesh.translucent() ? RenderType.translucent() : RenderType.cutoutMipped();
	}
}
