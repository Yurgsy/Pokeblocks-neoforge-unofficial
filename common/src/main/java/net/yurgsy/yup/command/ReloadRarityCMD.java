package net.yurgsy.yup.command;

import com.mojang.brigadier.CommandDispatcher;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;

/** {@code /yup reload_rarity}: reloads the config files (all of them, so every cache stays consistent). */
public class ReloadRarityCMD {
	public static void register(CommandDispatcher<CommandSourceStack> dispatcher) {
		dispatcher.register(
				Commands.literal("yup")
						.then(Commands.literal("reload_rarity")
								.requires(src -> src.hasPermission(2))
								.executes(ctx -> ConfigReloads.reloadAndReport(ctx.getSource(),
										"plush rarities, ignored flags and acquisition divisors"))
						)
		);
	}
}
