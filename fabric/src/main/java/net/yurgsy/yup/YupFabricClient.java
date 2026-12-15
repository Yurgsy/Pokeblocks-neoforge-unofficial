package net.yurgsy.yup;

import net.yurgsy.yup.client.FabricChunkPlushModel;
import net.yurgsy.yup.client.YupClient;
import net.yurgsy.yup.client.renderer.chunk.ChunkPlushModel;
import net.yurgsy.yup.registry.BlockRegistry;
import net.yurgsy.yup.client.renderer.atlas.PlushRenderBatch;
import net.yurgsy.yup.client.renderer.atlas.PlushTextureAtlas;
import net.yurgsy.yup.compendium.ClientCompendiumSync;
import net.yurgsy.yup.compendium.CompendiumSyncPayloads;
import net.yurgsy.yup.integration.trinkets.TrinketsIntegration;
import net.yurgsy.yup.resourcepack.sync.ClientPackSync;
import net.yurgsy.yup.resourcepack.sync.PackSyncPayloads;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.loader.api.FabricLoader;
import net.fabricmc.fabric.api.client.model.loading.v1.ModelLoadingPlugin;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.fabricmc.fabric.api.client.rendering.v1.EntityRendererRegistry;
import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderEvents;
import net.fabricmc.fabric.api.resource.IdentifiableResourceReloadListener;
import net.fabricmc.fabric.api.resource.ResourceManagerHelper;
import net.fabricmc.fabric.api.resource.SimpleSynchronousResourceReloadListener;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderers;
import net.minecraft.client.resources.model.ModelResourceLocation;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.PackType;
import net.minecraft.server.packs.resources.PreparableReloadListener;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.util.profiling.ProfilerFiller;

import java.util.concurrent.CompletableFuture;
import java.util.concurrent.Executor;

public final class YupFabricClient implements ClientModInitializer {
    @Override
    public void onInitializeClient() {
        YupClient.registerRenderers(BlockEntityRenderers::register);
        YupClient.registerEntityRenderers(EntityRendererRegistry::register);

        // Chunk-mesh dolls: every pokedoll block state bakes to the doll model that reads the block entity
        // (see ChunkPlushModel). The item variant is untouched; the item renders through GeckoLib.
        ModelLoadingPlugin.register(pluginContext -> pluginContext.modifyModelAfterBake().register((model, context) -> {
            ModelResourceLocation id = context.topLevelId();
            if (id != null && !"inventory".equals(id.getVariant())
                    && id.id().equals(BuiltInRegistries.BLOCK.getKey(BlockRegistry.PLUSH_BLOCK.get()))) {
                return FabricChunkPlushModel.INSTANCE;
            }
            return model;
        }));

        // Optional Trinkets support: register the doll's head-slot renderer only when Trinkets is
        // installed. The isModLoaded() guard keeps the Trinkets-referencing TrinketsIntegration class
        // from being linked when the mod is absent, so this stays load-safe on a Trinkets-less install.
        if (FabricLoader.getInstance().isModLoaded("trinkets")) {
            TrinketsIntegration.registerRenderers();
        }

        // Delta-pack handshake: answer the server's pack manifest with the entries we're missing.
        ClientPlayNetworking.registerGlobalReceiver(PackSyncPayloads.ManifestPayload.TYPE, (payload, context) ->
                ClientPackSync.handleManifest(payload.data()));
        ClientPackSync.setRequestSender(data ->
                ClientPlayNetworking.send(new PackSyncPayloads.RequestPayload(data)));

        // Compendium progress snapshots fill in the collection screens' silhouettes.
        ClientPlayNetworking.registerGlobalReceiver(CompendiumSyncPayloads.ProgressPayload.TYPE, (payload, context) ->
                ClientCompendiumSync.handleProgress(payload.data()));

        // Re-scan client assets on every resource (re)load. This fires on the initial client resource
        // load (replacing the former one-shot CLIENT_STARTED scan) and again whenever packs change
        // (including the server-pushed pack), so pack-added figurines/pokemon appear without a restart.
        ResourceManagerHelper.get(PackType.CLIENT_RESOURCES).registerReloadListener(new SimpleSynchronousResourceReloadListener() {
            @Override
            public ResourceLocation getFabricId() {
                return ResourceLocation.fromNamespaceAndPath(Yup.MOD_ID, "asset_scan");
            }

            @Override
            public void onResourceManagerReload(ResourceManager resourceManager) {
                YupClient.reloadYupAssets();
            }
        });

        // Draw the dolls' own vertex batch once per frame, right after vanilla's block-entity pass. Fabric's
        // AFTER_ENTITIES fires BEFORE block entities; BEFORE_BLOCK_OUTLINE is the first hook after them and
        // fires whether or not an outline is drawn (the return value only gates the outline itself).
        WorldRenderEvents.BEFORE_BLOCK_OUTLINE.register((context, hitResult) -> {
            PlushRenderBatch.flush();
            return true;
        });

        // The shared doll texture atlas (one render type for every placed doll). Stitched on every
        // resource (re)load like vanilla's own atlases; Fabric needs the listener to carry an id.
        ResourceManagerHelper.get(PackType.CLIENT_RESOURCES).registerReloadListener(new IdentifiableResourceReloadListener() {
            @Override
            public ResourceLocation getFabricId() {
                return ResourceLocation.fromNamespaceAndPath(Yup.MOD_ID, "doll_atlas");
            }

            @Override
            public CompletableFuture<Void> reload(PreparableReloadListener.PreparationBarrier barrier, ResourceManager resourceManager,
                                                  ProfilerFiller preparationsProfiler, ProfilerFiller reloadProfiler,
                                                  Executor backgroundExecutor, Executor gameExecutor) {
                return PlushTextureAtlas.get().reload(barrier, resourceManager, preparationsProfiler, reloadProfiler,
                        backgroundExecutor, gameExecutor);
            }
        });
    }
}
