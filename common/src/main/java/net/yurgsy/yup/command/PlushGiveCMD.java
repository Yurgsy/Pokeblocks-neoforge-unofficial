package net.yurgsy.yup.command;

import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.suggestion.SuggestionProvider;
import net.yurgsy.yup.item.PlushRarity;
import net.yurgsy.yup.item.PlushRarityOverrides;
import net.yurgsy.yup.item.custom.PlushItem;
import net.yurgsy.yup.plush.ModelFlag;
import net.yurgsy.yup.plush.PlushVariant;
import net.yurgsy.yup.plush.PlushData;
import net.yurgsy.yup.registry.PlushRegistry;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.arguments.EntityArgument;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;

import java.util.*;
import java.util.concurrent.ThreadLocalRandom;

public class PlushGiveCMD {

	private static final SuggestionProvider<CommandSourceStack> SUGGEST_PLUSH = (context, builder) -> {
		for (String id : PlushRegistry.ALL_PLUSHES.keySet()) builder.suggest(id);
		return builder.buildFuture();
	};

	private static final SuggestionProvider<CommandSourceStack> SUGGEST_RARITY = (context, builder) -> {
		for (PlushRarity rarity : PlushRarity.values()) {
			if (rarity != PlushRarity.NONE) {
				builder.suggest(rarity.name().toLowerCase(Locale.ROOT));
			}
		}
		return builder.buildFuture();
	};

	private static Set<String> getAvailableFlags(CommandContext<CommandSourceStack> context) {
		try {
			String plush = StringArgumentType.getString(context, "plush").toLowerCase(Locale.ROOT);
			PlushData data = PlushRegistry.getPlushData(plush);
			if (data == null) return Collections.emptySet();

			Set<String> available = new LinkedHashSet<>();
			for (var entry : data.modelFlags().entrySet()) {
				if (Boolean.TRUE.equals(entry.getValue())) {
					available.add(entry.getKey().getTagName());
				}
			}
			return available;
		} catch (Exception e) {
			return Collections.emptySet();
		}
	}

	private static Set<String> getUsedFlags(CommandContext<CommandSourceStack> context, String... argNames) {
		Set<String> used = new HashSet<>();
		for (String name : argNames) {
			try {
				used.add(StringArgumentType.getString(context, name).toLowerCase(Locale.ROOT));
			} catch (Exception ignored) {
			}
		}
		return used;
	}

	private static SuggestionProvider<CommandSourceStack> suggestFlags(String... previousArgs) {
		return (context, builder) -> {
			Set<String> available = getAvailableFlags(context);
			Set<String> used = getUsedFlags(context, previousArgs);
			for (String flag : available) {
				if (!used.contains(flag)) {
					builder.suggest(flag);
				}
			}
			return builder.buildFuture();
		};
	}

	public static void register(CommandDispatcher<CommandSourceStack> dispatcher) {
		dispatcher.register(
				Commands.literal("yup").then(
						Commands.literal("give")
								.requires(src -> src.hasPermission(2))
								.then(Commands.argument("player", EntityArgument.player())
										// Subcommand: /yup give <player> random
										.then(Commands.literal("random")
												.executes(PlushGiveCMD::executeRandom)
										)
										// Subcommand: /yup give <player> rarity <rarity>
										.then(Commands.literal("rarity")
												.then(Commands.argument("rarity", StringArgumentType.word())
														.suggests(SUGGEST_RARITY)
														.executes(PlushGiveCMD::executeRarity)
												)
										)
										// Existing: /yup give <player> <plush> [flags...]
										.then(Commands.argument("plush", StringArgumentType.word())
												.suggests(SUGGEST_PLUSH)
												.executes(PlushGiveCMD::execute)
												.then(Commands.argument("flag1", StringArgumentType.word())
														.suggests(suggestFlags())
														.executes(ctx -> executeWithFlags(ctx, "flag1"))
														.then(Commands.argument("flag2", StringArgumentType.word())
																.suggests(suggestFlags("flag1"))
																.executes(ctx -> executeWithFlags(ctx, "flag1", "flag2"))
																.then(Commands.argument("flag3", StringArgumentType.word())
																		.suggests(suggestFlags("flag1", "flag2"))
																		.executes(ctx -> executeWithFlags(ctx, "flag1", "flag2", "flag3"))
																		.then(Commands.argument("flag4", StringArgumentType.word())
																				.suggests(suggestFlags("flag1", "flag2", "flag3"))
																				.executes(ctx -> executeWithFlags(ctx, "flag1", "flag2", "flag3", "flag4"))
																		)
																)
														)
												)
										)
								)
				));
	}

	private static int executeRandom(CommandContext<CommandSourceStack> context) {
		try {
			ServerPlayer player = EntityArgument.getPlayer(context, "player");
			CommandSourceStack source = context.getSource();

			// Collect all valid pokemon + flag combinations
			List<RarityEntry> candidates = new ArrayList<>();

			for (var entry : PlushRegistry.ALL_PLUSHES.entrySet()) {
				String name = entry.getKey();
				PlushData data = entry.getValue();

				List<ModelFlag> availableFlags = new ArrayList<>();
				for (var flagEntry : data.modelFlags().entrySet()) {
					if (Boolean.TRUE.equals(flagEntry.getValue())) {
						availableFlags.add(flagEntry.getKey());
					}
				}

				List<Set<ModelFlag>> combinations = generateFlagCombinations(availableFlags);

				for (Set<ModelFlag> flagCombo : combinations) {
					Set<ModelFlag> missing = data.getMissingRequiredFlags(flagCombo);
					if (!missing.isEmpty()) continue;

					candidates.add(new RarityEntry(name, flagCombo));
				}
			}

			if (candidates.isEmpty()) {
				source.sendFailure(Component.literal("No plushes are registered"));
				return 0;
			}

			RarityEntry chosen = candidates.get(ThreadLocalRandom.current().nextInt(candidates.size()));

			ItemStack stack = PlushItem.createPlush(new PlushVariant(chosen.plush, chosen.flags));

			if (!player.getInventory().add(stack)) {
				player.drop(stack, false);
			}

			List<String> flagNames = new ArrayList<>();
			for (ModelFlag f : chosen.flags) flagNames.add(f.getTagName());

			PlushRarity rarity = resolveRarity(chosen.plush, chosen.flags);
			source.sendSuccess(() -> Component.literal("Gave random plush ("
					+ chosen.plush + (flagNames.isEmpty() ? "" : " [" + String.join(", ", flagNames) + "]")
					+ ", " + rarity.getDisplayName()
					+ ") to " + player.getName().getString()), true);
			return 1;
		} catch (Exception e) {
			context.getSource().sendFailure(Component.literal("Failed to give random plush: " + e.getMessage()));
			return 0;
		}
	}

	private static int executeRarity(CommandContext<CommandSourceStack> context) {
		try {
			ServerPlayer player = EntityArgument.getPlayer(context, "player");
			String rarityStr = StringArgumentType.getString(context, "rarity").toUpperCase(Locale.ROOT);
			CommandSourceStack source = context.getSource();

			PlushRarity targetRarity;
			try {
				targetRarity = PlushRarity.valueOf(rarityStr);
			} catch (IllegalArgumentException e) {
				source.sendFailure(Component.literal("Unknown rarity: " + rarityStr.toLowerCase(Locale.ROOT)));
				return 0;
			}

			if (targetRarity == PlushRarity.NONE) {
				source.sendFailure(Component.literal("Cannot give a plush with rarity NONE"));
				return 0;
			}

			// Collect all pokemon + flag combinations that match the target rarity
			List<RarityEntry> candidates = new ArrayList<>();

			for (var entry : PlushRegistry.ALL_PLUSHES.entrySet()) {
				String name = entry.getKey();
				PlushData data = entry.getValue();

				// Collect all available flags for this pokemon
				List<ModelFlag> availableFlags = new ArrayList<>();
				for (var flagEntry : data.modelFlags().entrySet()) {
					if (Boolean.TRUE.equals(flagEntry.getValue())) {
						availableFlags.add(flagEntry.getKey());
					}
				}

				// Generate all valid flag combinations (power set of available flags)
				List<Set<ModelFlag>> combinations = generateFlagCombinations(availableFlags);

				for (Set<ModelFlag> flagCombo : combinations) {
					// Skip if this combo has missing required flags
					Set<ModelFlag> missing = data.getMissingRequiredFlags(flagCombo);
					if (!missing.isEmpty()) continue;

					// Determine effective rarity for this combo
					PlushRarity effectiveRarity = resolveRarity(name, flagCombo);

					if (effectiveRarity == targetRarity) {
						candidates.add(new RarityEntry(name, flagCombo));
					}
				}
			}

			if (candidates.isEmpty()) {
				source.sendFailure(Component.literal("No plushes found with rarity: " + targetRarity.getDisplayName()));
				return 0;
			}

			// Pick a random candidate
			RarityEntry chosen = candidates.get(ThreadLocalRandom.current().nextInt(candidates.size()));

			ItemStack stack = PlushItem.createPlush(new PlushVariant(chosen.plush, chosen.flags));

			if (!player.getInventory().add(stack)) {
				player.drop(stack, false);
			}

			List<String> flagNames = new ArrayList<>();
			for (ModelFlag f : chosen.flags) flagNames.add(f.getTagName());

			source.sendSuccess(() -> Component.literal("Gave random " + targetRarity.getDisplayName() + " plush ("
					+ chosen.plush + (flagNames.isEmpty() ? "" : " [" + String.join(", ", flagNames) + "]")
					+ ") to " + player.getName().getString()), true);
			return 1;
		} catch (Exception e) {
			context.getSource().sendFailure(Component.literal("Failed to give random plush: " + e.getMessage()));
			return 0;
		}
	}

	/**
	 * Determines the effective rarity for a pokemon + flag combination.
	 * Checks PlushRarityOverrides first, then falls back to highest flag rarity.
	 */
	private static PlushRarity resolveRarity(String plush, Set<ModelFlag> flags) {
		// Check for explicit override
		PlushRarity override = PlushRarityOverrides.getOverride(plush, flags);
		if (override != null) return override;

		// Fall back to highest rarity from active flags
		if (flags.isEmpty()) return PlushRarity.COMMON;
		return PlushRarity.getHighestRarity(flags);
	}

	/**
	 * Generates all subsets of the given flags, including the empty set.
	 */
	private static List<Set<ModelFlag>> generateFlagCombinations(List<ModelFlag> flags) {
		List<Set<ModelFlag>> result = new ArrayList<>();
		int n = flags.size();
		for (int mask = 0; mask < (1 << n); mask++) {
			Set<ModelFlag> combo = EnumSet.noneOf(ModelFlag.class);
			for (int i = 0; i < n; i++) {
				if ((mask & (1 << i)) != 0) {
					combo.add(flags.get(i));
				}
			}
			result.add(combo);
		}
		return result;
	}

	private record RarityEntry(String plush, Set<ModelFlag> flags) {
	}

	private static int execute(CommandContext<CommandSourceStack> context) {
		return givePlush(context, Collections.emptySet());
	}

	private static int executeWithFlags(CommandContext<CommandSourceStack> context, String... argNames) {
		Set<ModelFlag> flags = EnumSet.noneOf(ModelFlag.class);
		for (String argName : argNames) {
			String value = StringArgumentType.getString(context, argName).toLowerCase(Locale.ROOT);
			ModelFlag flag = ModelFlag.fromTagName(value);
			if (flag == null) {
				// A mistyped flag must not quietly give a different variant.
				context.getSource().sendFailure(Component.literal("Unknown flag '" + value + "'. Flags: "
						+ ModelFlag.allTagNames()));
				return 0;
			}
			flags.add(flag);
		}
		return givePlush(context, flags);
	}

	private static int givePlush(CommandContext<CommandSourceStack> context, Set<ModelFlag> activeFlags) {
		try {
			ServerPlayer player = EntityArgument.getPlayer(context, "player");
			String plush = StringArgumentType.getString(context, "plush").toLowerCase(Locale.ROOT);
			CommandSourceStack source = context.getSource();

			if (!PlushRegistry.isRegistered(plush)) {
				source.sendFailure(Component.literal("Plush '" + plush + "' is not registered"));
				return 0;
			}

			PlushData data = PlushRegistry.getPlushData(plush);

			// Check required flag combinations
			Set<ModelFlag> missing = data.getMissingRequiredFlags(activeFlags);
			if (!missing.isEmpty()) {
				List<String> missingNames = new ArrayList<>();
				for (ModelFlag f : missing) missingNames.add(f.getTagName());
				source.sendFailure(Component.literal("The flag combination for '" + plush + "' also requires: " + String.join(", ", missingNames)));
				return 0;
			}

			ItemStack stack = PlushItem.createPlush(new PlushVariant(plush, activeFlags));

			if (!player.getInventory().add(stack)) {
				player.drop(stack, false);
			}

			List<String> flagNames = new ArrayList<>();
			for (ModelFlag f : activeFlags) flagNames.add(f.getTagName());

			source.sendSuccess(() -> Component.literal("Gave " + plush + " plush to " + player.getName().getString()
					+ (flagNames.isEmpty() ? "" : " with flags: " + String.join(", ", flagNames))), true);
			return 1;
		} catch (Exception e) {
			context.getSource().sendFailure(Component.literal("Failed to give plush: " + e.getMessage()));
			return 0;
		}
	}

}