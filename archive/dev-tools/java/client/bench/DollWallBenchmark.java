package dev.mrshawn.pokeblocks.client.bench;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.mojang.blaze3d.platform.NativeImage;
import dev.mrshawn.pokeblocks.PokeblocksLog;
import dev.mrshawn.pokeblocks.block.entity.DollRenderMode;
import dev.mrshawn.pokeblocks.block.entity.custom.PokedollBlockEntity;
import dev.mrshawn.pokeblocks.client.PokeblocksClientConfig;
import dev.mrshawn.pokeblocks.client.compat.RenderProbe;
import dev.mrshawn.pokeblocks.client.renderer.chunk.DollRenderModes;
import dev.mrshawn.pokeblocks.client.renderer.chunk.StaticDollMeshes;
import dev.mrshawn.pokeblocks.item.custom.PokedollItem;
import dev.mrshawn.pokeblocks.registry.ItemGroupRegistry;
import net.minecraft.client.GraphicsStatus;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.client.gui.screens.PauseScreen;
import net.minecraft.client.server.IntegratedServer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.Registries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Difficulty;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.LevelSettings;
import net.minecraft.world.level.WorldDataConfiguration;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.levelgen.WorldOptions;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.presets.WorldPresets;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.function.Consumer;

/**
 * In-game before/after measurement for chunk-mesh dolls ({@link DollRenderMode}): the regression check
 * behind the many-dolls lag fix, and the proof that the two render paths look the same.
 * <p>
 * Dormant unless {@code pokeblocks-doll-wall-bench.json} exists in the game directory
 * ({@code tools/doll_wall_bench.py} writes it and launches a dev client). It then creates a fresh flat
 * world, places a wall of {@code width x height} dolls (the creative tab's dolls, in order) facing the
 * player, parks the camera where the whole wall is in view, and measures three phases on the same wall:
 * <ol>
 *   <li><b>on</b>: chunk-mesh dolls as configured (baked);</li>
 *   <li><b>off</b>: {@code chunk_mesh_dolls=false} forced at runtime, every doll on the live renderer;</li>
 *   <li><b>on_again</b>: back to baked, to show the toggle is symmetric.</li>
 * </ol>
 * Each phase waits for the sections to rebuild, samples the FPS counter for {@code seconds}, counts how
 * many dolls the probe saw baked vs live, and screenshots the wall with the HUD hidden. The result file
 * {@code pokeblocks-doll-wall-bench-result.json} carries the numbers plus pixel differences between the
 * phases: on vs off must be small (same geometry, same baked lighting) and on vs on_again near zero.
 * The script turns that into PASS/FAIL. Needs a machine that can open a Minecraft window.
 */
public final class DollWallBenchmark {

	private static final String CONFIG_FILE = "pokeblocks-doll-wall-bench.json";
	private static final String RESULT_FILE = "pokeblocks-doll-wall-bench-result.json";
	private static final String WORLD_NAME = "Pokeblocks Doll Wall";
	private static final long DAY = 6000L;
	/** A pixel whose channels moved by more than this (summed, 0-255 each) counts as changed. */
	private static final int CHANGED_PIXEL = 48;

	private record Phase(String name, boolean chunkMesh) {}

	private static final List<Phase> PHASES = List.of(
			new Phase("on", true), new Phase("off", false), new Phase("on_again", true));

	private static boolean checked;
	@Nullable
	private static JsonObject config;
	private static int stage;
	private static int ticks;
	private static int phaseIndex;
	private static int settleTicks;
	private static int sampleTicks;
	private static final List<Integer> fpsSamples = new ArrayList<>();
	private static final List<Long> frameNsSamples = new ArrayList<>();
	private static final List<float[]> shots = new ArrayList<>();
	private static final JsonArray phaseResults = new JsonArray();
	private static final List<String> failures = new ArrayList<>();
	private static volatile BlockPos origin;
	private static volatile int placed;
	private static volatile int notPlaced;
	private static int shotWidth, shotHeight;

	private DollWallBenchmark() {}

	public static void tick(Minecraft mc) {
		if (!checked) {
			checked = true;
			load(mc);
		}
		if (config == null) return;
		if (mc.screen instanceof PauseScreen) mc.setScreen(null);
		ticks++;
		try {
			switch (stage) {
				case 0 -> boot(mc);
				case 1 -> awaitWorld(mc);
				case 2 -> awaitWall(mc);
				case 3 -> measure(mc);
				case 4 -> squeakTest(mc);
				default -> {
					if (ticks > 40 && (!config.has("exit_when_done") || config.get("exit_when_done").getAsBoolean())) mc.stop();
				}
			}
		} catch (Exception e) {
			PokeblocksLog.LOGGER.error("[Doll wall bench] harness error in stage {}", stage, e);
			failures.add("harness error in stage " + stage + ": " + e);
			finish(mc);
		}
	}

	private static void load(Minecraft mc) {
		Path file = mc.gameDirectory.toPath().resolve(CONFIG_FILE);
		if (!Files.isRegularFile(file)) return;
		try {
			config = JsonParser.parseString(Files.readString(file)).getAsJsonObject();
			mc.options.pauseOnLostFocus = false;
			mc.options.graphicsMode().set(GraphicsStatus.FANCY);
			mc.options.renderDistance().set(intOr("render_distance", 8));
			// Uncapped frames, or both phases would read the monitor's refresh rate and the comparison says nothing.
			mc.options.enableVsync().set(false);
			mc.options.framerateLimit().set(260);
			log("armed: wall " + intOr("width", 20) + "x" + intOr("height", 8) + ", " + intOr("seconds", 10) + "s per phase");
		} catch (Exception e) {
			PokeblocksLog.LOGGER.error("[Doll wall bench] bad {}", CONFIG_FILE, e);
			config = null;
		}
	}

	private static int intOr(String key, int fallback) {
		return config != null && config.has(key) ? config.get(key).getAsInt() : fallback;
	}

	/** Once the title screen is up: size the window, make a flat creative world with frozen daylight. */
	private static void boot(Minecraft mc) {
		if (mc.getOverlay() != null || mc.level != null || mc.screen == null) {
			ticks = 0;
			return;
		}
		if (ticks < 40) return;
		mc.getWindow().setWindowed(intOr("width_px", 1600), intOr("height_px", 900));
		log("creating world '" + WORLD_NAME + "'");
		GameRules rules = new GameRules();
		rules.getRule(GameRules.RULE_DAYLIGHT).set(false, null);
		rules.getRule(GameRules.RULE_WEATHER_CYCLE).set(false, null);
		rules.getRule(GameRules.RULE_DOMOBSPAWNING).set(false, null);
		LevelSettings settings = new LevelSettings(WORLD_NAME, GameType.CREATIVE, false, Difficulty.PEACEFUL, true, rules, WorldDataConfiguration.DEFAULT);
		mc.createWorldOpenFlows().createFreshLevel(WORLD_NAME, settings, new WorldOptions(1L, false, false),
				access -> access.registryOrThrow(Registries.WORLD_PRESET).getHolderOrThrow(WorldPresets.FLAT).value().createWorldDimensions(),
				mc.screen);
		stage = 1;
		ticks = 0;
	}

	private static void awaitWorld(Minecraft mc) {
		IntegratedServer server = mc.getSingleplayerServer();
		if (mc.level == null || mc.player == null || server == null) {
			ticks = 0;
			return;
		}
		if (ticks < 60) return;
		int width = intOr("width", 20);
		int height = intOr("height", 8);
		log("in world; building a " + width + "x" + height + " doll wall");
		onServer(mc, player -> buildWall(player, width, height));
		stage = 2;
		ticks = 0;
	}

	private static void awaitWall(Minecraft mc) {
		if (origin == null) {
			if (ticks > 400) throw new IllegalStateException("the wall was never built");
			return;
		}
		// Any screen (a resource pack prompt, say) or reload overlay must be gone before timing anything.
		if (mc.screen != null || mc.getOverlay() != null) {
			acceptProceed(mc);
			if (ticks > 2400) throw new IllegalStateException("a screen or reload never went away: " + mc.screen + " / " + mc.getOverlay());
			return;
		}
		mc.options.hideGui = true;
		stage = 3;
		ticks = 0;
		phaseIndex = 0;
		startPhase(mc);
	}

	/** Singleplayer still pushes the mod's resource pack; take it the way a player would. */
	private static void acceptProceed(Minecraft mc) {
		if (mc.screen == null) return;
		for (var child : mc.screen.children()) {
			if (child instanceof net.minecraft.client.gui.components.Button button
					&& button.getMessage().getContents() instanceof net.minecraft.network.chat.contents.TranslatableContents key
					&& key.getKey().equals("gui.proceed")) {
				button.onPress();
				return;
			}
		}
	}

	// --- The wall ----------------------------------------------------------------------------------

	private static void buildWall(ServerPlayer player, int width, int height) {
		ServerLevel level = player.serverLevel();
		player.setGameMode(GameType.CREATIVE);
		player.getAbilities().flying = true;
		player.onUpdateAbilities();
		level.setDayTime(DAY);
		level.setWeatherParameters(12000, 0, false, false);

		BlockPos spawn = player.blockPosition();
		int ground = level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, spawn.getX(), spawn.getZ());
		BlockPos o = new BlockPos(spawn.getX(), ground, spawn.getZ());
		// Stand south of the wall looking north so the dolls face the camera when placed.
		// Fill the frame: at the default 70-degree vertical FOV on a 16:9 window the wall's half-width needs
		// ~0.42 blocks of distance per block of width, its half-height ~0.72 per block of height.
		double distance = Math.max(width * 0.26, height * 0.46) + 2.0;
		player.teleportTo(level, o.getX() + 0.5, o.getY() + height / 2.0 + 1.0, o.getZ() + distance, Set.of(), 180f, 0f);

		List<ItemStack> dolls = ItemGroupRegistry.allDolls();
		int count = 0, missed = 0, index = 0;
		for (int y = 0; y < height; y++) {
			for (int x = 0; x < width; x++) {
				BlockPos pos = o.offset(x - width / 2, y, -8);
				// A backing block behind every doll, so the wall is a solid thing and the dolls' light is even.
				level.setBlock(pos.north(), Blocks.SMOOTH_STONE.defaultBlockState(), 3);
				ItemStack stack = dolls.get(index++ % dolls.size());
				if (place(player, pos, stack)) count++;
				else missed++;
			}
		}
		placed = count;
		notPlaced = missed;
		origin = o;
		log("wall built at " + o + ": " + count + " dolls placed" + (missed > 0 ? ", " + missed + " failed" : ""));
	}

	/** Places {@code stack} at {@code pos} through the real item placement path (block entity data and all). */
	private static boolean place(ServerPlayer player, BlockPos pos, ItemStack stack) {
		if (!(stack.getItem() instanceof BlockItem item)) return false;
		BlockHitResult hit = new BlockHitResult(Vec3.atCenterOf(pos.below()).add(0, 0.5, 0), Direction.UP, pos.below(), false);
		return item.place(new BlockPlaceContext(player, InteractionHand.MAIN_HAND, stack.copy(), hit)).consumesAction();
	}

	// --- Phases --------------------------------------------------------------------------------------

	private static void startPhase(Minecraft mc) {
		Phase phase = PHASES.get(phaseIndex);
		PokeblocksClientConfig.setChunkMeshDolls(phase.chunkMesh());
		DollRenderModes.onResourceReload();
		settleTicks = intOr("settle_ticks", 200);
		sampleTicks = intOr("seconds", 10) * 20;
		fpsSamples.clear();
		frameNsSamples.clear();
		ticks = 0;
		log("phase '" + phase.name() + "': chunk_mesh_dolls=" + phase.chunkMesh() + ", settling " + settleTicks + " ticks");
	}

	private static void measure(Minecraft mc) {
		Phase phase = PHASES.get(phaseIndex);
		if (ticks == settleTicks) RenderProbe.reset();
		if (ticks < settleTicks) return;
		fpsSamples.add(mc.getFps());
		frameNsSamples.add(mc.getFrameTimeNs());
		if (ticks < settleTicks + sampleTicks) return;

		JsonObject result = new JsonObject();
		result.addProperty("phase", phase.name());
		result.addProperty("chunkMeshDolls", phase.chunkMesh());
		result.addProperty("fpsAverage", average(fpsSamples));
		result.addProperty("fpsMin", fpsSamples.stream().mapToInt(Integer::intValue).min().orElse(0));
		result.addProperty("frameMsAverage", frameNsSamples.stream().mapToLong(Long::longValue).average().orElse(0) / 1.0e6);
		result.addProperty("blockEntityRenders", RenderProbe.blockEntities);
		result.addProperty("bakedBlockEntityRenders", RenderProbe.bakedBlockEntities);
		int baked = 0, live = 0;
		if (mc.level != null && origin != null) {
			for (int y = 0; y < intOr("height", 8); y++) {
				for (int x = 0; x < intOr("width", 20); x++) {
					if (mc.level.getBlockEntity(origin.offset(x - intOr("width", 20) / 2, y, -8)) instanceof PokedollBlockEntity doll) {
						if (doll.renderMode() == DollRenderMode.BAKED) baked++;
						else live++;
					}
				}
			}
		}
		result.addProperty("dollsBaked", baked);
		result.addProperty("dollsLive", live);
		shots.add(screenshot(mc, "doll_wall_" + phase.name()));
		phaseResults.add(result);
		log("phase '" + phase.name() + "': " + result);

		if (phase.chunkMesh() && baked == 0) failures.add(phase.name() + ": no doll was baked although chunk-mesh dolls are on");
		if (!phase.chunkMesh() && baked > 0) failures.add(phase.name() + ": " + baked + " dolls stayed baked although chunk-mesh dolls are off");
		if (phase.chunkMesh() && RenderProbe.bakedBlockEntities == 0) failures.add(phase.name() + ": the probe never saw a baked doll");

		phaseIndex++;
		if (phaseIndex < PHASES.size()) {
			startPhase(mc);
		} else {
			log("squeak test: clicking the doll at the centre of the wall");
			stage = 4;
			ticks = 0;
			squeakStep = 0;
		}
	}

	// --- Squeak flip ---------------------------------------------------------------------------------

	private static int squeakStep;
	private static int squeakLiveAfter = -1;
	private static int squeakBakedAfter = -1;

	/**
	 * A baked doll must flip to the live renderer when squeaked (the squish is render-time) and settle back
	 * into the chunk mesh once {@link DollRenderModes#HOLD_TICKS} have passed, through the real use path.
	 */
	private static void squeakTest(Minecraft mc) {
		if (mc.level == null || origin == null) {
			finish(mc);
			return;
		}
		BlockPos pos = origin.offset(0, intOr("height", 8) / 2, -8);
		if (!(mc.level.getBlockEntity(pos) instanceof PokedollBlockEntity doll)) {
			failures.add("squeak: no doll at " + pos);
			finish(mc);
			return;
		}
		switch (squeakStep) {
			case 0 -> {
				if (doll.renderMode() != DollRenderMode.BAKED) {
					failures.add("squeak: the target doll was not baked before the click (" + doll.renderMode() + ")");
					finish(mc);
					return;
				}
				onServer(mc, player -> {
					BlockHitResult hit = new BlockHitResult(Vec3.atCenterOf(pos), Direction.SOUTH, pos, false);
					player.gameMode.useItemOn(player, player.serverLevel(), player.getMainHandItem(), InteractionHand.MAIN_HAND, hit);
				});
				squeakStep = 1;
				ticks = 0;
			}
			case 1 -> {
				if (doll.renderMode() == DollRenderMode.LIVE) {
					squeakLiveAfter = ticks;
					squeakStep = 2;
					ticks = 0;
				} else if (ticks > 20) {
					failures.add("squeak: the doll did not go live within 20 ticks of the click");
					finish(mc);
				}
			}
			case 2 -> {
				if (doll.renderMode() == DollRenderMode.BAKED) {
					squeakBakedAfter = ticks;
					log("squeak test: live after " + squeakLiveAfter + " ticks, baked again after " + squeakBakedAfter + " more");
					finish(mc);
				} else if (ticks > DollRenderModes.HOLD_TICKS + 60) {
					failures.add("squeak: the doll never went back to baked (" + ticks + " ticks)");
					finish(mc);
				}
			}
			default -> finish(mc);
		}
	}

	private static double average(List<Integer> values) {
		return values.stream().mapToInt(Integer::intValue).average().orElse(0);
	}

	/** Saves the frame as {@code screenshots/<name>.png} and keeps its pixels for the diffs. */
	private static float[] screenshot(Minecraft mc, String name) {
		try (NativeImage image = Screenshot.takeScreenshot(mc.getMainRenderTarget())) {
			shotWidth = image.getWidth();
			shotHeight = image.getHeight();
			float[] pixels = new float[shotWidth * shotHeight * 3];
			for (int y = 0; y < shotHeight; y++) {
				for (int x = 0; x < shotWidth; x++) {
					int abgr = image.getPixelRGBA(x, y);
					int i = (y * shotWidth + x) * 3;
					pixels[i] = abgr & 0xFF;
					pixels[i + 1] = (abgr >> 8) & 0xFF;
					pixels[i + 2] = (abgr >> 16) & 0xFF;
				}
			}
			Path dir = mc.gameDirectory.toPath().resolve("screenshots");
			Files.createDirectories(dir);
			image.writeToFile(dir.resolve(name + ".png"));
			return pixels;
		} catch (IOException e) {
			failures.add("screenshot " + name + " failed: " + e);
			return new float[0];
		}
	}

	private static JsonObject diff(String a, String b, float[] pa, float[] pb) {
		JsonObject out = new JsonObject();
		out.addProperty("a", a);
		out.addProperty("b", b);
		if (pa.length == 0 || pa.length != pb.length) {
			out.addProperty("error", "no comparable screenshots");
			return out;
		}
		double sum = 0;
		int changed = 0;
		int pixels = pa.length / 3;
		for (int i = 0; i < pixels; i++) {
			float d = Math.abs(pa[i * 3] - pb[i * 3]) + Math.abs(pa[i * 3 + 1] - pb[i * 3 + 1]) + Math.abs(pa[i * 3 + 2] - pb[i * 3 + 2]);
			sum += d;
			if (d > CHANGED_PIXEL) changed++;
		}
		out.addProperty("meanChannelDiff", sum / pixels / 3.0);
		out.addProperty("changedFraction", (double) changed / pixels);
		return out;
	}

	private static void finish(Minecraft mc) {
		JsonObject result = new JsonObject();
		result.addProperty("world", WORLD_NAME);
		result.addProperty("dollsPlaced", placed);
		result.addProperty("dollsNotPlaced", notPlaced);
		result.add("phases", phaseResults);
		JsonArray diffs = new JsonArray();
		if (shots.size() == 3) {
			diffs.add(diff("on", "off", shots.get(0), shots.get(1)));
			diffs.add(diff("on", "on_again", shots.get(0), shots.get(2)));
		}
		result.add("screenshotDiffs", diffs);
		result.addProperty("squeakLiveAfterTicks", squeakLiveAfter);
		result.addProperty("squeakBakedAfterTicks", squeakBakedAfter);
		result.addProperty("screenshotWidth", shotWidth);
		result.addProperty("screenshotHeight", shotHeight);
		JsonArray fails = new JsonArray();
		for (String f : failures) fails.add(f);
		result.add("failures", fails);
		result.addProperty("complete", phaseResults.size() == PHASES.size());
		Gson gson = new GsonBuilder().setPrettyPrinting().create();
		try {
			Files.writeString(mc.gameDirectory.toPath().resolve(RESULT_FILE), gson.toJson(result));
		} catch (IOException e) {
			PokeblocksLog.LOGGER.error("[Doll wall bench] could not write {}", RESULT_FILE, e);
		}
		log("done: " + (failures.isEmpty() ? "no failures" : failures));
		mc.options.hideGui = false;
		stage = 99;
		ticks = 0;
	}

	private static void onServer(Minecraft mc, Consumer<ServerPlayer> action) {
		IntegratedServer server = mc.getSingleplayerServer();
		if (server == null || mc.player == null) return;
		var id = mc.player.getUUID();
		server.execute(() -> {
			ServerPlayer player = server.getPlayerList().getPlayer(id);
			if (player != null) action.accept(player);
		});
	}

	private static void log(String message) {
		PokeblocksLog.LOGGER.info("[Doll wall bench] {}", message);
	}
}
