package net.yurgsy.yup.command;

import com.mojang.brigadier.CommandDispatcher;
import net.yurgsy.yup.item.loot.LootGroupConfig;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;

/** {@code /yup reload_loot_groups}: reloads the config files (all of them, so every cache stays consistent). */
public class ReloadLootGroupsCMD {
	public static void register(CommandDispatcher<CommandSourceStack> dispatcher) {
		dispatcher.register(
				Commands.literal("yup")
						.then(Commands.literal("reload_loot_groups")
								.requires(src -> src.hasPermission(2))
								.executes(ctx -> {
									int result = ConfigReloads.reloadAndReport(ctx.getSource(), "loot groups");
									ConfigReloads.hint(ctx.getSource(), LootGroupConfig.getGroups().size() + " loot group(s) loaded.");
									return result;
								})
						)
		);
	}
}
