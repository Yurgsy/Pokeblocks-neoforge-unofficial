package dev.mrshawn.pokeblocks.client.bench;

import com.google.gson.GsonBuilder;
import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.mojang.blaze3d.platform.NativeImage;
import dev.mrshawn.pokeblocks.PokeblocksLog;
import dev.mrshawn.pokeblocks.constants.ModSettings;
import dev.mrshawn.pokeblocks.item.custom.PokedollItem;
import dev.mrshawn.pokeblocks.registry.DecorativeRegistry;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.PauseScreen;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.world.Difficulty;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.LevelSettings;
import net.minecraft.world.level.WorldDataConfiguration;
import net.minecraft.world.level.levelgen.WorldOptions;
import net.minecraft.world.level.levelgen.presets.WorldPresets;
import org.jetbrains.annotations.Nullable;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

/**
 * Measures how decoration items sit in their slot: offset from the slot centre and drawn size. Built
 * for Trello card #58 (the Luvdisc cushion); it showed every decoration within about one slot pixel of
 * centre, so that card's problem is the edge-on GUI view, not an offset.
 * <p>
 * Dormant unless {@code pokeblocks-item-centering-check.json} exists in the game directory
 * ({@code tools/item_centering_check.py} writes it and launches a dev client). It makes a fresh flat
 * world, opens a screen that draws every decoration item (plus vanilla stone and a doll as centred
 * references) through the real GUI item path, scaled up in a grid of cells over a flat magenta
 * background, and screenshots it. For each cell it finds the bounding box of the non-background
 * pixels and records how far that box's centre sits from the cell centre, in slot pixels (a slot is
 * 16). The script fails any item whose horizontal offset is over the limit.
 */
public final class ItemCenteringCheck {

	private static final String CONFIG_FILE = "pokeblocks-item-centering-check.json";
	private static final String RESULT_FILE = "pokeblocks-item-centering-check-result.json";
	private static final String WORLD_NAME = "Pokeblocks Item Centering";
	private static final int BACKGROUND = 0xFFFF00FF;
	/** Each item is drawn {@code SCALE} times its slot size, centred in a cell {@code CELL} slots wide. */
	private static final int SCALE = 4;
	private static final int CELL = 2;
	private static final int COLUMNS = 6;

	private record Entry(String id, ItemStack stack) {}

	private static boolean checked;
	@Nullable
	private static JsonObject config;
	private static int stage;
	private static int ticks;
	private static final List<Entry> entries = new ArrayList<>();
	private static final List<String> failures = new ArrayList<>();

	private ItemCenteringCheck() {}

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
				case 2 -> capture(mc);
				default -> {
					if (ticks > 40 && (!config.has("exit_when_done") || config.get("exit_when_done").getAsBoolean())) mc.stop();
				}
			}
		} catch (Exception e) {
			PokeblocksLog.LOGGER.error("[Item centering] harness error in stage {}", stage, e);
			failures.add("harness error in stage " + stage + ": " + e);
			finish(mc, new JsonArray());
		}
	}

	private static void load(Minecraft mc) {
		Path file = mc.gameDirectory.toPath().resolve(CONFIG_FILE);
		if (!Files.isRegularFile(file)) return;
		try {
			config = JsonParser.parseString(Files.readString(file)).getAsJsonObject();
			mc.options.pauseOnLostFocus = false;
			log("armed");
		} catch (Exception e) {
			PokeblocksLog.LOGGER.error("[Item centering] bad {}", CONFIG_FILE, e);
			config = null;
		}
	}

	private static void boot(Minecraft mc) {
		if (mc.getOverlay() != null || mc.level != null || mc.screen == null) {
			ticks = 0;
			return;
		}
		if (ticks < 40) return;
		mc.getWindow().setWindowed(1600, 900);
		mc.options.guiScale().set(2);
		mc.resizeDisplay();
		GameRules rules = new GameRules();
		rules.getRule(GameRules.RULE_DAYLIGHT).set(false, null);
		rules.getRule(GameRules.RULE_DOMOBSPAWNING).set(false, null);
		LevelSettings settings = new LevelSettings(WORLD_NAME, GameType.CREATIVE, false, Difficulty.PEACEFUL, true, rules, WorldDataConfiguration.DEFAULT);
		mc.createWorldOpenFlows().createFreshLevel(WORLD_NAME, settings, new WorldOptions(1L, false, false),
				access -> access.registryOrThrow(Registries.WORLD_PRESET).getHolderOrThrow(WorldPresets.FLAT).value().createWorldDimensions(),
				mc.screen);
		stage = 1;
		ticks = 0;
	}

	private static void awaitWorld(Minecraft mc) {
		if (mc.level == null || mc.player == null || mc.getSingleplayerServer() == null) {
			ticks = 0;
			return;
		}
		// The mod's resource-pack prompt or a reload has to be gone before drawing anything.
		if (mc.getOverlay() != null || (mc.screen != null && !(mc.screen instanceof GridScreen))) {
			acceptProceed(mc);
			if (ticks > 2400) throw new IllegalStateException("a screen or reload never went away: " + mc.screen);
			return;
		}
		if (ticks < 60) return;
		entries.clear();
		entries.add(new Entry("minecraft:stone", new ItemStack(Items.STONE)));
		entries.add(new Entry("pokedoll:" + ModSettings.DEFAULT_POKEMON, PokedollItem.createPokedoll(ModSettings.DEFAULT_POKEMON)));
		for (DecorativeRegistry.DecorativeEntry entry : DecorativeRegistry.ALL_ENTRIES) {
			entries.add(new Entry(entry.definition().id(), new ItemStack(entry.item().get())));
		}
		mc.setScreen(new GridScreen());
		log("drawing " + entries.size() + " items");
		stage = 2;
		ticks = 0;
	}

	private static void capture(Minecraft mc) {
		if (ticks < 40) return;
		double guiScale = mc.getWindow().getGuiScale();
		JsonArray items = new JsonArray();
		try (NativeImage image = Screenshot.takeScreenshot(mc.getMainRenderTarget())) {
			Path dir = mc.gameDirectory.toPath().resolve("screenshots");
			Files.createDirectories(dir);
			image.writeToFile(dir.resolve("item_centering.png"));
			int cellPx = (int) Math.round(16 * SCALE * CELL * guiScale);
			double slotPx = SCALE * guiScale; // framebuffer pixels per slot pixel
			for (int i = 0; i < entries.size(); i++) {
				int x0 = (i % COLUMNS) * cellPx;
				int y0 = (i / COLUMNS) * cellPx;
				int minX = Integer.MAX_VALUE, minY = Integer.MAX_VALUE, maxX = -1, maxY = -1;
				for (int y = y0; y < Math.min(y0 + cellPx, image.getHeight()); y++) {
					for (int x = x0; x < Math.min(x0 + cellPx, image.getWidth()); x++) {
						if (!isBackground(image.getPixelRGBA(x, y))) {
							minX = Math.min(minX, x);
							maxX = Math.max(maxX, x);
							minY = Math.min(minY, y);
							maxY = Math.max(maxY, y);
						}
					}
				}
				JsonObject item = new JsonObject();
				item.addProperty("id", entries.get(i).id());
				if (maxX < 0) {
					item.addProperty("empty", true);
					failures.add(entries.get(i).id() + " drew nothing");
				} else {
					double cx = x0 + cellPx / 2.0;
					double cy = y0 + cellPx / 2.0;
					item.addProperty("dx", ((minX + maxX + 1) / 2.0 - cx) / slotPx);
					item.addProperty("dy", ((minY + maxY + 1) / 2.0 - cy) / slotPx);
					item.addProperty("width", (maxX - minX + 1) / slotPx);
					item.addProperty("height", (maxY - minY + 1) / slotPx);
					item.addProperty("touchesCellEdge", minX == x0 || minY == y0 || maxX == x0 + cellPx - 1 || maxY == y0 + cellPx - 1);
				}
				items.add(item);
			}
		} catch (Exception e) {
			failures.add("screenshot failed: " + e);
		}
		finish(mc, items);
	}

	/** Magenta background; blending at the model's edges can shift it slightly, so allow a margin. */
	private static boolean isBackground(int abgr) {
		int r = abgr & 0xFF, g = (abgr >> 8) & 0xFF, b = (abgr >> 16) & 0xFF;
		return r > 235 && g < 20 && b > 235;
	}

	private static void finish(Minecraft mc, JsonArray items) {
		JsonObject result = new JsonObject();
		result.add("items", items);
		JsonArray fails = new JsonArray();
		failures.forEach(fails::add);
		result.add("failures", fails);
		try {
			Files.writeString(mc.gameDirectory.toPath().resolve(RESULT_FILE), new GsonBuilder().setPrettyPrinting().create().toJson(result));
		} catch (Exception e) {
			PokeblocksLog.LOGGER.error("[Item centering] could not write {}", RESULT_FILE, e);
		}
		log("done: " + (failures.isEmpty() ? "no failures" : failures));
		mc.setScreen(null);
		stage = 99;
		ticks = 0;
	}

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

	private static void log(String message) {
		PokeblocksLog.LOGGER.info("[Item centering] {}", message);
	}

	/** Draws every entry through the normal GUI item path, scaled up, one per cell. */
	private static final class GridScreen extends Screen {
		GridScreen() {
			super(Component.literal("Item centering"));
		}

		@Override
		public void renderBackground(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
			graphics.fill(0, 0, width, height, BACKGROUND);
		}

		@Override
		public void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
			renderBackground(graphics, mouseX, mouseY, partialTick);
			int cell = 16 * SCALE * CELL;
			for (int i = 0; i < entries.size(); i++) {
				int x = (i % COLUMNS) * cell + (cell - 16 * SCALE) / 2;
				int y = (i / COLUMNS) * cell + (cell - 16 * SCALE) / 2;
				graphics.pose().pushPose();
				graphics.pose().translate(x, y, 0);
				graphics.pose().scale(SCALE, SCALE, 1);
				graphics.renderItem(entries.get(i).stack(), 0, 0);
				graphics.pose().popPose();
			}
		}

		@Override
		public boolean isPauseScreen() {
			return false;
		}
	}
}
