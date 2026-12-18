package net.yurgsy.yup;

import net.yurgsy.yup.command.ModCommands;
import net.yurgsy.yup.compendium.CompendiumProgressTracker;
import net.yurgsy.yup.compendium.CompendiumSyncPayloads;
import net.yurgsy.yup.config.YupConfig;
import net.yurgsy.yup.interaction.YupDispenseBehaviors;
import net.yurgsy.yup.item.loot.LootInjector;
import net.yurgsy.yup.resourcepack.CustomPackManager;
import net.yurgsy.yup.resourcepack.sync.PackSyncPayloads;
import net.yurgsy.yup.resourcepack.sync.ServerPackSync;
import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.loot.v3.LootTableEvents;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.world.level.storage.loot.LootPool;

public final class YupFabric implements ModInitializer {

	@Override
	public void onInitialize() {
		Yup.doRegistrations();

		// Fabric registers items immediately inside doRegistrations, so the doll item resolves here.
		YupDispenseBehaviors.register();

		// Delta-pack handshake payloads. Unknown to older clients/servers, which is fine — the
		// server checks channel presence before sending and falls back to the full-pack push.
		PayloadTypeRegistry.playS2C().register(PackSyncPayloads.ManifestPayload.TYPE, PackSyncPayloads.ManifestPayload.CODEC);
		PayloadTypeRegistry.playC2S().register(PackSyncPayloads.RequestPayload.TYPE, PackSyncPayloads.RequestPayload.CODEC);
		ServerPlayNetworking.registerGlobalReceiver(PackSyncPayloads.RequestPayload.TYPE, (payload, context) ->
				ServerPackSync.onPackRequest(context.server(), context.player(), payload.data()));
		ServerPackSync.setNetworkBridge(
				player -> ServerPlayNetworking.canSend(player, PackSyncPayloads.ManifestPayload.TYPE),
				(player, data) -> ServerPlayNetworking.send(player, new PackSyncPayloads.ManifestPayload(data)));

		// Compendium progress sync (S2C only). Same optionality story as the pack handshake:
		// clients without the payload keep the inventory-scan fallback.
		PayloadTypeRegistry.playS2C().register(CompendiumSyncPayloads.ProgressPayload.TYPE, CompendiumSyncPayloads.ProgressPayload.CODEC);
		CompendiumProgressTracker.setNetworkBridge(
				player -> ServerPlayNetworking.canSend(player, CompendiumSyncPayloads.ProgressPayload.TYPE),
				(player, data) -> ServerPlayNetworking.send(player, new CompendiumSyncPayloads.ProgressPayload(data)));

		YupConfig.initialize(FabricLoader.getInstance().getGameDir());
		YupServerLifecycle.init(FabricLoader.getInstance().getGameDir());
		CustomPackManager.registerCustomAssets(FabricLoader.getInstance().getGameDir());

		CommandRegistrationCallback.EVENT.register((dispatcher, registryAccess, environment) -> {
			ModCommands.registerCommands(dispatcher);
		});

		ServerLifecycleEvents.SERVER_STARTING.register(YupServerLifecycle::onServerAboutToStart);
		ServerLifecycleEvents.SERVER_STARTED.register(YupServerLifecycle::onServerStarted);
		ServerLifecycleEvents.SERVER_STOPPING.register(YupServerLifecycle::onServerStopping);

		LootTableEvents.MODIFY.register((key, tableBuilder, source, registries) -> {
			for (LootPool pool : LootInjector.poolsFor(key.location())) {
				tableBuilder.pool(pool);
			}
		});

	}

}
