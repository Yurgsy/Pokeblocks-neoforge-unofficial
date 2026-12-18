package net.yurgsy.yup.command;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.suggestion.SuggestionProvider;
import com.mojang.serialization.DynamicOps;
import com.mojang.serialization.JsonOps;
import net.yurgsy.yup.item.custom.PlushItem;
import net.yurgsy.yup.item.loot.DecorativeLootCandidates;
import net.yurgsy.yup.item.loot.LootGroup;
import net.yurgsy.yup.item.loot.LootGroupConfig;
import net.yurgsy.yup.item.loot.LootInjector;
import net.yurgsy.yup.item.loot.PlushLootCandidates.DecorativeCandidate;
import net.yurgsy.yup.item.loot.PlushLootCandidates.LootCandidate;
import net.yurgsy.yup.item.loot.RandomPlushFunction;
import net.yurgsy.yup.plush.ModelFlag;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.arguments.ResourceLocationArgument;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.ClickEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.HoverEvent;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.storage.loot.LootTable;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.Set;

public class IntableSearchCMD {

	private static final String RANDOM_PLUSH = "yup:random_plush";

	/**
	 * Suggests loot table IDs from the reloadable server registries, filtered by what has
	 * been typed so far. Uses a simple {@link String#contains} check on the full ID so that
	 * partial path segments work from any position — e.g. typing {@code "simple_dungeon"}
	 * matches {@code "minecraft:chests/simple_dungeon"} even though it doesn't start the ID.
	 */
	private static final SuggestionProvider<CommandSourceStack> SUGGEST_LOOT_TABLES = (context, builder) -> {
		MinecraftServer server = context.getSource().getServer();
		if (server == null) return builder.buildFuture();
		String remaining = builder.getRemaining().toLowerCase(Locale.ROOT);
		server.reloadableRegistries()
				.getKeys(Registries.LOOT_TABLE)
				.stream()
				.filter(loc -> remaining.isEmpty() || loc.toString().toLowerCase(Locale.ROOT).contains(remaining))
				.forEach(loc -> builder.suggest(loc.toString()));
		return builder.buildFuture();
	};

	public static void register(CommandDispatcher<CommandSourceStack> dispatcher) {
		dispatcher.register(
				Commands.literal("yup")
						.then(
								Commands.literal("intable")
										.requires(src -> src.hasPermission(2))
										.then(Commands.argument("loot_table", ResourceLocationArgument.id())
												.suggests(SUGGEST_LOOT_TABLES)
												.then(Commands.argument("search_string", StringArgumentType.greedyString())
														.executes(IntableSearchCMD::execute)
												)
										)
						)
		);
	}

	private static int execute(CommandContext<CommandSourceStack> context) {
		ResourceLocation tableId = ResourceLocationArgument.getId(context, "loot_table");
		String searchString = StringArgumentType.getString(context, "search_string").toLowerCase(Locale.ROOT);
		CommandSourceStack source = context.getSource();
		MinecraftServer server = source.getServer();

		if (server == null) {
			source.sendFailure(Component.literal("Server is not available"));
			return 0;
		}

		ResourceKey<LootTable> tableKey = ResourceKey.create(Registries.LOOT_TABLE, tableId);
		LootTable table = server.reloadableRegistries().getLootTable(tableKey);
		if (table == LootTable.EMPTY) {
			source.sendFailure(Component.literal("Loot table '" + tableId + "' not found"));
			return 0;
		}

		List<Component> matches = searchLootTable(table, tableId, searchString, server);

		if (matches.isEmpty()) {
			source.sendSuccess(() -> Component.literal("No items found in '" + tableId + "' containing '" + searchString + "'"), false);
			return 0;
		}

		source.sendSuccess(() -> Component.literal("§6Found " + matches.size() + " item(s) in '" + tableId + "' containing '" + searchString + "'"), false);
		for (Component match : matches) {
			source.sendSuccess(() -> match, false);
		}
		return matches.size();
	}

	/**
	 * Searches a loot table for entries whose serialized JSON contains the search string, and for
	 * plushes and decoratives that its {@code yup:random_plush} entries (the mod's injected pools and
	 * any datapack's) can roll under the current config. Returns a list of clickable chat components.
	 */
	private static List<Component> searchLootTable(LootTable table, ResourceLocation tableId, String searchString, MinecraftServer server) {
		List<Component> results = new ArrayList<>();
		Set<String> seen = new HashSet<>();
		List<RandomPlushFunction> rollers = new ArrayList<>();

		var ops = server.reloadableRegistries().get().createSerializationContext(JsonOps.INSTANCE);
		JsonElement encoded = LootTable.DIRECT_CODEC.encodeStart(ops, table).result().orElse(null);
		if (encoded != null && encoded.isJsonObject()) {
			JsonArray pools = encoded.getAsJsonObject().getAsJsonArray("pools");
			if (pools != null) {
				for (JsonElement poolEl : pools) {
					if (!poolEl.isJsonObject()) continue;
					searchEntries(poolEl.getAsJsonObject().getAsJsonArray("entries"), searchString, ops,
							results, seen, rollers);
				}
			}
		} else {
			// The table couldn't be encoded (e.g. another mod's entry has no codec): fall back to the
			// pools this mod injects, from the current config.
			if (LootInjector.matchesDefaultTables(tableId)) rollers.add(RandomPlushFunction.forPool(Optional.empty()));
			for (LootGroup group : LootGroupConfig.getGroups()) {
				if (group.matchesTable(tableId)) rollers.add(RandomPlushFunction.forPool(Optional.of(group.name())));
			}
		}

		for (RandomPlushFunction roller : rollers) {
			for (LootCandidate candidate : roller.candidates()) {
				boolean decorative = candidate instanceof DecorativeCandidate;
				StringBuilder searchable = new StringBuilder(decorative ? "yup:" : "yup:plush ").append(candidate.id());
				StringBuilder giveCommand = new StringBuilder(decorative ? "/yup decorativegive @s " : "/yup give @s ")
						.append(candidate.id());
				for (ModelFlag flag : ModelFlag.values()) {
					if (!candidate.flags().contains(flag)) continue;
					searchable.append(' ').append(flag.getTagName());
					giveCommand.append(' ').append(flag.getTagName());
				}
				if (!searchable.toString().toLowerCase(Locale.ROOT).contains(searchString)) continue;
				if (seen.add(giveCommand.toString())) {
					results.add(buildYupResult(displayName(candidate), giveCommand.toString()));
				}
			}
		}
		return results;
	}

	/**
	 * Adds the entries (and nested children) that contain the search string, and collects the
	 * {@code yup:random_plush} functions, whose rolls are listed separately.
	 */
	private static void searchEntries(JsonArray entries, String searchString, DynamicOps<JsonElement> ops,
			List<Component> results, Set<String> seen, List<RandomPlushFunction> rollers) {
		if (entries == null) return;
		for (JsonElement entryEl : entries) {
			if (!entryEl.isJsonObject()) continue;
			JsonObject entry = entryEl.getAsJsonObject();
			searchEntries(entry.getAsJsonArray("children"), searchString, ops, results, seen, rollers);

			boolean rolled = collectRandomPlush(entry.getAsJsonArray("functions"), ops, rollers);
			if (!rolled && entry.has("name") && entry.toString().toLowerCase(Locale.ROOT).contains(searchString)) {
				String name = entry.get("name").getAsString();
				if (seen.add(name)) results.add(buildVanillaResult(name));
			}
		}
	}

	/** Adds the entry's {@code yup:random_plush} functions to {@code rollers}; true if it had any. */
	private static boolean collectRandomPlush(JsonArray functions, DynamicOps<JsonElement> ops,
			List<RandomPlushFunction> rollers) {
		if (functions == null) return false;
		boolean found = false;
		for (JsonElement fn : functions) {
			if (!fn.isJsonObject() || !fn.getAsJsonObject().has("function")) continue;
			if (!RANDOM_PLUSH.equals(fn.getAsJsonObject().get("function").getAsString())) continue;
			found = true;
			RandomPlushFunction.CODEC.codec().parse(ops, fn).result().ifPresent(rollers::add);
		}
		return found;
	}

	private static String displayName(LootCandidate candidate) {
		ItemStack stack = candidate instanceof DecorativeCandidate decorative
				? DecorativeLootCandidates.createStack(decorative)
				: PlushItem.createPlush(candidate.id(), candidate.flags().toArray(ModelFlag[]::new));
		return stack.isEmpty() ? candidate.id() : stack.getHoverName().getString();
	}

	/**
	 * Builds a clickable chat component for a vanilla loot entry.
	 * Uses SUGGEST_COMMAND so the player can fill in their own name before running.
	 */
	private static Component buildVanillaResult(String itemName) {
		return Component.literal("§7- " + itemName)
				.withStyle(style -> style
						.withClickEvent(new ClickEvent(ClickEvent.Action.SUGGEST_COMMAND, "/give @s " + itemName))
						.withHoverEvent(new HoverEvent(HoverEvent.Action.SHOW_TEXT,
								Component.literal("Click to fill give command in chat")))
				);
	}

	/** Builds a clickable chat component for a YUP roll that runs its give command on click. */
	private static Component buildYupResult(String displayName, String giveCommand) {
		return Component.literal("§7- §f" + displayName).withStyle(style -> style
				.withClickEvent(new ClickEvent(ClickEvent.Action.RUN_COMMAND, giveCommand))
				.withHoverEvent(new HoverEvent(HoverEvent.Action.SHOW_TEXT,
						Component.literal("Click to give to yourself\n§7" + giveCommand)))
		);
	}
}
