package dev.mrshawn.pokeblocks.block.entity.custom;

import dev.mrshawn.pokeblocks.block.entity.DollBlockEntity;
import dev.mrshawn.pokeblocks.block.entity.DollRenderMode;
import dev.mrshawn.pokeblocks.block.entity.DollRenderSnapshot;
import dev.mrshawn.pokeblocks.client.renderer.animation.AnimationResolver;
import dev.mrshawn.pokeblocks.constants.ModSettings;
import dev.mrshawn.pokeblocks.item.PokeblocksItemData;
import dev.mrshawn.pokeblocks.pokemon.ModelFlag;
import dev.mrshawn.pokeblocks.pokemon.PokemonData;
import dev.mrshawn.pokeblocks.registry.BlockEntityRegistry;
import dev.mrshawn.pokeblocks.registry.PokemonRegistry;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import software.bernie.geckolib.animatable.GeoBlockEntity;
import software.bernie.geckolib.animatable.instance.AnimatableInstanceCache;
import software.bernie.geckolib.animation.*;
import software.bernie.geckolib.util.GeckoLibUtil;

import java.util.EnumMap;
import java.util.EnumSet;
import java.util.Map;
import java.util.Set;
import java.util.function.Consumer;
import java.util.function.Function;

public class PokedollBlockEntity extends BlockEntity implements GeoBlockEntity, DollBlockEntity {
	/** See {@link DollBlockEntity#renderDataVersion()}; bumped on every NBT (re)load, i.e. every client sync. */
	private int renderDataVersion;

	private final AnimatableInstanceCache cache = GeckoLibUtil.createInstanceCache(this);
	private String pokemon = ModSettings.DEFAULT_POKEMON;
	private final Map<ModelFlag, Boolean> flags = new EnumMap<>(ModelFlag.class);

	// Tracks which pokemon's animation is currently loaded in the GeckoLib controller.
	// Used to detect changes so the controller reloads the animation from the correct file.
	private String lastAnimPokemon = "";

	// Game time (in ticks) when the last squish was triggered. -1 means no squish active.
	private long squishStartTick = -1;
	// Duration of the squish animation in ticks.
	public static final int SQUISH_DURATION_TICKS = 8;
	/**
	 * How many times this doll has been squeaked, used to pick the squeak texture frame (see
	 * {@code PokeblocksAssetResolver.pokedollSqueakTextures}). Starts at -1 so the first squeak lands on
	 * frame 0 ({@code _squeak_1}). Synced to clients — the texture swap is purely visual, but every
	 * player watching the doll must land on the same frame. Wraps at {@link #SQUEAK_INDEX_WRAP} rather
	 * than overflowing; the one repeated frame at the wrap is not worth persisting a long for.
	 */
	private int squeakIndex = -1;
	/** Wrap point for {@link #squeakIndex}; a power of two so power-of-two frame counts keep cycling cleanly. */
	private static final int SQUEAK_INDEX_WRAP = 1 << 16;

	// --- Render path (see DollRenderMode) ---------------------------------------------------------

	/**
	 * Which path draws this doll on the client; meaningless on the server. Starts LIVE so a doll whose
	 * data hasn't arrived yet (or whose client never installed the hooks) renders the old way.
	 */
	private DollRenderMode renderMode = DollRenderMode.LIVE;
	/** Immutable view of (pokemon, flags, baked) for chunk compile threads; replaced, never mutated. */
	private volatile DollRenderSnapshot renderSnapshot = new DollRenderSnapshot(ModSettings.DEFAULT_POKEMON, Set.of(), false);

	/**
	 * Client-side hooks, installed once by {@code PokeblocksClient}. Kept as plain functional fields so this
	 * common class never references client classes: a dedicated server leaves them null and the doll stays LIVE
	 * (which it never renders anyway).
	 */
	@org.jetbrains.annotations.Nullable
	private static Consumer<PokedollBlockEntity> clientTrack;
	@org.jetbrains.annotations.Nullable
	private static Consumer<PokedollBlockEntity> clientUntrack;
	@org.jetbrains.annotations.Nullable
	private static Function<PokedollBlockEntity, DollRenderMode> clientEvaluate;
	@org.jetbrains.annotations.Nullable
	private static Consumer<PokedollBlockEntity> clientRemesh;

	/**
	 * @param track    called when a doll gets a client level (start deciding its render mode each tick)
	 * @param untrack  called when a client doll is removed
	 * @param evaluate the render mode a doll should be in right now
	 * @param remesh   marks the doll's chunk section dirty after a snapshot change
	 */
	public static void setClientRenderHooks(Consumer<PokedollBlockEntity> track, Consumer<PokedollBlockEntity> untrack,
											Function<PokedollBlockEntity, DollRenderMode> evaluate, Consumer<PokedollBlockEntity> remesh) {
		clientTrack = track;
		clientUntrack = untrack;
		clientEvaluate = evaluate;
		clientRemesh = remesh;
	}

	public PokedollBlockEntity(BlockPos pos, BlockState state) {
		super(BlockEntityRegistry.POKEDOLL_BLOCK_ENTITY.get(), pos, state);
		for (ModelFlag flag : ModelFlag.values()) {
			flags.put(flag, false);
		}
	}

	@Override
	public void setLevel(Level level) {
		super.setLevel(level);
		if (level.isClientSide() && clientTrack != null) clientTrack.accept(this);
	}

	@Override
	public void setRemoved() {
		super.setRemoved();
		if (this.level != null && this.level.isClientSide() && clientUntrack != null) clientUntrack.accept(this);
	}

	/** Client: which path draws this doll right now. */
	public DollRenderMode renderMode() {
		return this.renderMode;
	}

	/** Thread-safe view for chunk compiles; see {@link DollRenderSnapshot}. */
	public DollRenderSnapshot renderSnapshot() {
		return this.renderSnapshot;
	}

	/**
	 * Fabric's {@code RenderDataBlockEntity#getRenderData} (interface-injected into {@code BlockEntity} by
	 * Fabric API, so this is a real override there and a plain method on the other loaders; deliberately no
	 * {@code @Override}). Hands the chunk compiler the same snapshot {@link #renderSnapshot()} does.
	 */
	public Object getRenderData() {
		return this.renderSnapshot;
	}

	/** Game time of the last squish, or -1. */
	public long squishStartTick() {
		return this.squishStartTick;
	}

	/** The flags currently set, as a fresh set. */
	public Set<ModelFlag> activeFlags() {
		Set<ModelFlag> active = EnumSet.noneOf(ModelFlag.class);
		for (Map.Entry<ModelFlag, Boolean> entry : this.flags.entrySet()) {
			if (Boolean.TRUE.equals(entry.getValue())) active.add(entry.getKey());
		}
		return active;
	}

	/**
	 * Client: re-decides the render mode (via the installed hook) and republishes the snapshot. Called after
	 * every data (re)load, so the first chunk compile after a doll's data arrives already knows its path.
	 */
	private void refreshClientRender() {
		if (this.level == null || !this.level.isClientSide()) return;
		applyClientRenderMode(clientEvaluate != null ? clientEvaluate.apply(this) : DollRenderMode.LIVE, true);
	}

	/**
	 * Client: adopts {@code mode}, and when that (or the doll's identity) changed what the chunk mesh should
	 * contain, publishes a new snapshot and asks for the section to be rebuilt. A no-op when nothing changed,
	 * so the per-tick re-evaluation is free for settled dolls.
	 */
	public void applyClientRenderMode(DollRenderMode mode) {
		applyClientRenderMode(mode, false);
	}

	/**
	 * @param identityChanged whether pokemon/flags may have changed since the last snapshot (a data reload).
	 *                        The per-tick re-evaluation passes false: with the mode unchanged too, the snapshot
	 *                        is known to be current and nothing is allocated or compared.
	 */
	private void applyClientRenderMode(DollRenderMode mode, boolean identityChanged) {
		boolean baked = mode == DollRenderMode.BAKED;
		if (!identityChanged && mode == this.renderMode && this.renderSnapshot.baked() == baked) return;
		this.renderMode = mode;
		DollRenderSnapshot next = new DollRenderSnapshot(this.pokemon, activeFlags(), baked);
		if (next.equals(this.renderSnapshot)) return;
		this.renderSnapshot = next;
		this.renderDataVersion++;
		if (this.level != null && this.level.isClientSide() && clientRemesh != null) clientRemesh.accept(this);
	}

	@Override
	public void registerControllers(AnimatableManager.ControllerRegistrar controllers) {
		controllers.add(new AnimationController<>(this, "pokedoll_controller", 0, state -> {
			PokemonData data = PokemonRegistry.getPokemonData(pokemon);
			if (data == null) return PlayState.STOP;

			// When the pokemon changes (e.g. after the server sync packet arrives on a freshly
			// placed doll), force GeckoLib to reload the animation resource from the new file.
			// Without this, the controller stays bound to the old (default) pokemon's animation
			// and silently fails to play the new one.
			if (!pokemon.equals(lastAnimPokemon)) {
				lastAnimPokemon = pokemon;
				state.getController().forceAnimationReset();
			}

			AnimationResolver.AnimationType type = AnimationResolver.resolve(pokemon, this, data.animationProfile());

			return switch (type) {
				case VARIANT, BASE -> state.setAndContinue(RawAnimation.begin().thenLoop("animation.idle"));
				default -> PlayState.STOP;
			};
		}));
	}

	@Override
	public AnimatableInstanceCache getAnimatableInstanceCache() {
		return this.cache;
	}

	public void setPokemon(String pokemon) {
		this.pokemon = pokemon == null || pokemon.isEmpty() ? ModSettings.DEFAULT_POKEMON : pokemon;
		syncToClient();
	}

	public String getPokemon() {
		return this.pokemon;
	}

	public void setFlag(ModelFlag flag, boolean value) {
		flags.put(flag, value);
		syncToClient();
	}

	public boolean getFlag(ModelFlag flag) {
		return Boolean.TRUE.equals(flags.get(flag));
	}

	public boolean isGigantic() {
		return getFlag(ModelFlag.GIGANTIC);
	}

	// --- Squish animation ---

	public void triggerSquish() {
		if (this.level != null) {
			this.squishStartTick = this.level.getGameTime();
			this.squeakIndex = (this.squeakIndex + 1) % SQUEAK_INDEX_WRAP;
			// Transient state: send it to clients without marking the chunk for saving.
			sendUpdateToClients();
		}
	}

	/**
	 * Whether the doll is mid-squeak right now, i.e. within {@link #SQUISH_DURATION_TICKS} of the last
	 * squish. Drives the swap to the doll's squeak texture while the squish plays out.
	 */
	public boolean isSqueaking() {
		if (squishStartTick < 0 || level == null) return false;
		long elapsed = level.getGameTime() - squishStartTick;
		return elapsed >= 0 && elapsed <= SQUISH_DURATION_TICKS;
	}

	/** 0-based count of squeaks so far, picking which numbered squeak texture this squeak shows. */
	public int getSqueakIndex() {
		return Math.max(squeakIndex, 0);
	}

	public float getSquishScale(float partialTick) {
		if (squishStartTick < 0 || level == null) return 1.0f;

		float elapsed = (level.getGameTime() - squishStartTick) + partialTick;
		if (elapsed < 0 || elapsed > SQUISH_DURATION_TICKS) return 1.0f;

		float progress = elapsed / SQUISH_DURATION_TICKS;

		float squishAmount;
		if (progress < 0.35f) {
			float t = progress / 0.35f;
			squishAmount = 1.0f - 0.2f * (float) Math.sin(t * Math.PI * 0.5);
		} else if (progress < 0.65f) {
			float t = (progress - 0.35f) / 0.3f;
			squishAmount = 0.8f + 0.25f * (float) Math.sin(t * Math.PI * 0.5);
		} else {
			float t = (progress - 0.65f) / 0.35f;
			squishAmount = 1.05f - 0.05f * (float) Math.sin(t * Math.PI * 0.5 + Math.PI * 0.5);
		}

		return squishAmount;
	}

	public float getSquishScaleY(float partialTick) {
		float xzScale = getSquishScale(partialTick);
		if (xzScale <= 0.01f) return 1.0f;
		return 1.0f / xzScale;
	}

	/**
	 * Called during ctrl+middle-click to write block entity data onto the picked item.
	 * Writes only the pokemon name and active flags — the same minimal tag that
	 * {@link dev.mrshawn.pokeblocks.item.custom.PokedollItem#createPokedoll} writes —
	 * so that ctrl+pick produces an identical ItemStack to regular pick, and all dolls
	 * with the same pokemon and flags stack together regardless of how they were obtained.
	 * Transient state (squish tick, squeak index) is intentionally excluded.
	 */
	@Override
	public void saveToItem(ItemStack stack, HolderLookup.Provider registries) {
		Set<ModelFlag> activeFlags = EnumSet.noneOf(ModelFlag.class);
		for (ModelFlag flag : ModelFlag.values()) {
			if (getFlag(flag)) activeFlags.add(flag);
		}
		PokeblocksItemData.apply(stack, PokeblocksItemData.pokedollTag(this.pokemon, activeFlags));
	}

	// --- Sync & persistence ---

	private void syncToClient() {
		setChanged();
		sendUpdateToClients();
	}

	private void sendUpdateToClients() {
		if (this.level != null && !this.level.isClientSide()) {
			this.level.sendBlockUpdated(this.worldPosition, this.getBlockState(), this.getBlockState(), 3);
		}
	}

	@Override
	protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
		super.saveAdditional(tag, registries);
		tag.putString("pokemon", this.pokemon);
		for (ModelFlag flag : ModelFlag.values()) {
			tag.putBoolean(flag.getTagName(), getFlag(flag));
		}
		// The squish tick and squeak index are transient: they're sent to clients in getUpdateTag but
		// not saved. Old saves may still carry them; loadAdditional reads them once and they drop out.
	}

	@Override
	protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
		super.loadAdditional(tag, registries);
		this.renderDataVersion++;
		if (tag.contains("pokemon")) {
			this.pokemon = tag.getString("pokemon");
			if (this.pokemon.isEmpty()) {
				this.pokemon = ModSettings.DEFAULT_POKEMON;
			}
		}
		for (ModelFlag flag : ModelFlag.values()) {
			if (tag.contains(flag.getTagName())) {
				flags.put(flag, tag.getBoolean(flag.getTagName()));
			}
		}
		if (tag.contains("squishStartTick")) {
			this.squishStartTick = tag.getLong("squishStartTick");
		}
		if (tag.contains("squeakIndex")) {
			this.squeakIndex = tag.getInt("squeakIndex");
		}
		refreshClientRender();
	}

	@Override
	public CompoundTag getUpdateTag(HolderLookup.Provider registries) {
		CompoundTag tag = super.getUpdateTag(registries);
		tag.putString("pokemon", this.pokemon);
		for (ModelFlag flag : ModelFlag.values()) {
			tag.putBoolean(flag.getTagName(), getFlag(flag));
		}
		tag.putLong("squishStartTick", this.squishStartTick);
		tag.putInt("squeakIndex", this.squeakIndex);
		return tag;
	}

	@Override
	public ClientboundBlockEntityDataPacket getUpdatePacket() {
		return ClientboundBlockEntityDataPacket.create(this);
	}

	@Override
	public int renderDataVersion() {
		return this.renderDataVersion;
	}
}
