package dev.mrshawn.pokeblocks.block.custom;

import com.mojang.serialization.MapCodec;
import dev.mrshawn.pokeblocks.block.ParticleSourceBlock;
import dev.mrshawn.pokeblocks.block.entity.custom.PokedollBlockEntity;
import dev.mrshawn.pokeblocks.addon.PokeblocksAddon;
import dev.mrshawn.pokeblocks.addon.PokeblocksAddons;
import dev.mrshawn.pokeblocks.interaction.DollInteractionRegistry;
import dev.mrshawn.pokeblocks.item.custom.PokedollItem;
import dev.mrshawn.pokeblocks.pokemon.ModelFlag;
import dev.mrshawn.pokeblocks.registry.BlockEntityRegistry;
import dev.mrshawn.pokeblocks.registry.SoundRegistry;
import dev.mrshawn.pokeblocks.shape.DollShapes;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.ItemInteractionResult;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.storage.loot.LootParams;
import net.minecraft.world.level.storage.loot.parameters.LootContextParams;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.level.block.state.properties.RotationSegment;
import net.minecraft.world.level.material.FluidState;
import net.minecraft.world.level.material.Fluids;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.jetbrains.annotations.Nullable;

import java.util.EnumMap;
import java.util.Map;

/**
 * Simple pokedoll block. Mostly a wrapper to provide a BlockEntity and render as an entity.
 */
public class PokedollBlock extends BaseEntityBlock implements EntityBlock, SimpleWaterloggedBlock, ParticleSourceBlock {
	/**
	 * Fine-grained placement rotation (0-15), matching vanilla standing signs/banners.
	 * The doll's GeckoLib model is rotated by {@link dev.mrshawn.pokeblocks.client.renderer.block.PokedollBlockRenderer}.
	 */
	public static final IntegerProperty ROTATION = BlockStateProperties.ROTATION_16;
	public static final BooleanProperty WATERLOGGED = BlockStateProperties.WATERLOGGED;

	public PokedollBlock() {
		// noLootTable: drops are built from the block entity in getDrops (NBT-preserving), not a json table.
		// dynamicShape: the hitbox depends on the block entity's pokemon/flags (see getShape), so vanilla
		// must not precompute per-state shape caches from a BE-less EmptyBlockGetter.
		super(Properties.of().sound(SoundType.WOOL).strength(0.4f).noOcclusion().noLootTable().dynamicShape());
		this.registerDefaultState(this.stateDefinition.any()
				.setValue(ROTATION, 0)
				.setValue(WATERLOGGED, false));
	}

	@Override
	protected MapCodec<? extends BaseEntityBlock> codec() {
		return null;
	}

	/**
	 * MODEL, not ENTITYBLOCK_ANIMATED: still dolls are baked into the chunk mesh by the block's baked model
	 * ({@code ChunkDollModel}, installed per loader), while the GeckoLib block-entity renderer stays registered
	 * and draws only the dolls that are currently moving. Vanilla renders block entities regardless of the
	 * render shape, so both paths coexist; {@link dev.mrshawn.pokeblocks.block.entity.DollRenderMode} says
	 * which one a given doll takes.
	 */
	@Override
	public RenderShape getRenderShape(BlockState state) {
		return RenderShape.MODEL;
	}

	@Override
	protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
		builder.add(ROTATION, WATERLOGGED);
	}

	@Nullable
	@Override
	public BlockState getStateForPlacement(BlockPlaceContext context) {
		FluidState fluidState = context.getLevel().getFluidState(context.getClickedPos());
		return this.defaultBlockState()
				// Face the placer. (No +180 offset; the model's authored front already faces the player.)
				.setValue(ROTATION, RotationSegment.convertToSegment(context.getRotation()))
				.setValue(WATERLOGGED, fluidState.getType() == Fluids.WATER);
	}

	@Override
	public void setPlacedBy(Level level, BlockPos pos, BlockState state, @Nullable LivingEntity placer, ItemStack stack) {
		super.setPlacedBy(level, pos, state, placer, stack);
		if (level instanceof ServerLevel serverLevel && level.getBlockEntity(pos) instanceof PokedollBlockEntity pokedoll) {
			for (PokeblocksAddon addon : PokeblocksAddons.all()) {
				addon.onDollPlaced(serverLevel, pos, pokedoll, placer, stack);
			}
		}
	}

	@Override
	protected BlockState rotate(BlockState state, Rotation rotation) {
		return state.setValue(ROTATION, rotation.rotate(state.getValue(ROTATION), 16));
	}

	@Override
	protected BlockState mirror(BlockState state, Mirror mirror) {
		return state.setValue(ROTATION, mirror.mirror(state.getValue(ROTATION), 16));
	}

	@Override
	public BlockState updateShape(BlockState state, Direction direction, BlockState neighborState,
								  LevelAccessor level, BlockPos pos, BlockPos neighborPos) {
		if (state.getValue(WATERLOGGED)) {
			level.scheduleTick(pos, Fluids.WATER, Fluids.WATER.getTickDelay(level));
		}
		return super.updateShape(state, direction, neighborState, level, pos, neighborPos);
	}

	@Override
	public FluidState getFluidState(BlockState state) {
		return state.getValue(WATERLOGGED) ? Fluids.WATER.getSource(false) : super.getFluidState(state);
	}

	@Nullable
	@Override
	public BlockEntity newBlockEntity(BlockPos blockPos, BlockState blockState) {
		return BlockEntityRegistry.POKEDOLL_BLOCK_ENTITY.get().create(blockPos, blockState);
	}

	// --- Pick block (middle-click in creative) and drops ---

	/** A fresh doll item matching the placed doll's pokemon and flags. */
	private static ItemStack dollItemOf(PokedollBlockEntity pokedoll) {
		Map<ModelFlag, Boolean> flagMap = new EnumMap<>(ModelFlag.class);
		for (ModelFlag flag : ModelFlag.values()) {
			flagMap.put(flag, pokedoll.getFlag(flag));
		}
		return PokedollItem.createPokedoll(pokedoll.getPokemon(), flagMap);
	}

	/**
	 * Returns a copy of the doll with its pokemon and flags intact, so middle-clicking
	 * in creative gives the exact variant rather than the default placeholder.
	 */
	@Override
	public ItemStack getCloneItemStack(LevelReader level, BlockPos pos, BlockState state) {
		if (level.getBlockEntity(pos) instanceof PokedollBlockEntity pokedoll) {
			return dollItemOf(pokedoll);
		}
		return super.getCloneItemStack(level, pos, state);
	}

	/**
	 * Mining the block drops the doll itself with its pokemon + flags intact (the data-driven block has no
	 * loot-table json, so the drop is built from the block entity here — mirrors {@link #getCloneItemStack}).
	 */
	@Override
	protected java.util.List<ItemStack> getDrops(BlockState state, LootParams.Builder params) {
		if (params.getOptionalParameter(LootContextParams.BLOCK_ENTITY) instanceof PokedollBlockEntity pokedoll) {
			return java.util.List.of(dollItemOf(pokedoll));
		}
		return super.getDrops(state, params);
	}

	// --- Interaction: custom handlers (e.g. shearing eiscue) ---

	@Override
	protected ItemInteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos,
											  Player player, InteractionHand hand, BlockHitResult hit) {
		if (level.isClientSide()) return ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION;

		if (!(level.getBlockEntity(pos) instanceof PokedollBlockEntity pokedoll)) {
			return ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION;
		}

		// Pokemon-specific interactions registered via DollInteractionRegistry (e.g. shearing eiscue).
		ItemInteractionResult custom = DollInteractionRegistry.dispatch(
				pokedoll.getPokemon(), stack, state, level, pos, player, hand, pokedoll);
		if (custom != null) return custom;

		return ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION;
	}

	// --- Interaction: squish ---

	@Override
	protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
		if (level.isClientSide()) return InteractionResult.SUCCESS;

		BlockEntity be = level.getBlockEntity(pos);
		if (be instanceof PokedollBlockEntity pokedoll) {
			if (level instanceof ServerLevel serverLevel) {
				for (PokeblocksAddon addon : PokeblocksAddons.all()) {
					InteractionResult result = addon.useDoll(serverLevel, pos, state, pokedoll, player);
					if (result != null) return result;
				}
			}

			pokedoll.triggerSquish();

			level.playSound(
					null,
					pos,
					SoundRegistry.POKEDOLL_SQUEAK.get(),
					SoundSource.BLOCKS,
					0.8f,
					0.9f + level.getRandom().nextFloat() * 0.2f
			);
		}

		return InteractionResult.SUCCESS;
	}

	/**
	 * Hitbox derived from the doll's own {@code .geo.json} (cached per model + rotation + gigantic),
	 * so each pokemon is targeted/collided at its rendered silhouette instead of a generic box. Falls
	 * back to the legacy centered box whenever the block entity or its model isn't available.
	 */
	@Override
	public VoxelShape getShape(BlockState state, BlockGetter world, BlockPos pos, CollisionContext context) {
		if (world.getBlockEntity(pos) instanceof PokedollBlockEntity pokedoll) {
			return DollShapes.pokedoll(pokedoll, state.getValue(ROTATION));
		}
		return DollShapes.DEFAULT_SHAPE;
	}

	@Override
	public boolean canSurvive(BlockState state, LevelReader world, BlockPos pos) {
		return true;
	}
}
