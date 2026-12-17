package net.yurgsy.yup.command;

import com.mojang.brigadier.CommandDispatcher;
import net.yurgsy.yup.config.ConfigSync;
import net.yurgsy.yup.item.RarityWeightConfig;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.network.chat.Component;

/**
 * {@code /yup reload_weights} reloads the config files; {@code /yup recreate_weights} first resets
 * {@code rarity_weights.json} to the bundled default (backing up the current file).
 */
public class ReloadWeightsCMD {

	public static void register(CommandDispatcher<CommandSourceStack> dispatcher) {
		dispatcher.register(
				Commands.literal("yup")
						.then(Commands.literal("reload_weights")
								.requires(source -> source.hasPermission(2))
								.executes(ctx -> ConfigReloads.reloadAndReport(ctx.getSource(), "rarity weights")))
						.then(Commands.literal("recreate_weights")
								.requires(source -> source.hasPermission(2))
								.executes(ctx -> recreateWeights(ctx.getSource()))
						));
	}

	private static int recreateWeights(CommandSourceStack source) {
		String file = RarityWeightConfig.FILE.fileName();
		ConfigSync.ResetResult result = ConfigSync.resetToDefault(source.getServer().getServerDirectory(), file);
		switch (result) {
			case RESET -> ConfigReloads.hint(source, file + " reset to the bundled default. The previous file is in "
					+ "config/yup/.sync/backups/.");
			case CREATED -> ConfigReloads.hint(source, file + " created from the bundled default.");
			case HIDDEN -> ConfigReloads.hint(source, file + " is hidden (hide_files), so it wasn't created; its "
					+ "bundled default applies.");
			case FAILED -> {
				source.sendFailure(Component.literal("Couldn't reset " + file + "; see the server log."));
				return 0;
			}
		}
		return ConfigReloads.reloadAndReport(source, "rarity weights");
	}
}
