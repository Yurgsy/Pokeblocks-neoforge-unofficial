package net.yurgsy.yup.command;

import com.mojang.brigadier.CommandDispatcher;
import net.minecraft.commands.CommandSourceStack;

public class ModCommands {
    public static void registerCommands(CommandDispatcher<CommandSourceStack> dispatcher) {
        PlushInfoCMD.register(dispatcher);
		PlushGiveCMD.register(dispatcher);
		DecorativeGiveCMD.register(dispatcher);
		ResourcePackCMD.register(dispatcher);
		ReloadRarityCMD.register(dispatcher);
		ReloadWeightsCMD.register(dispatcher);
		ReloadLootGroupsCMD.register(dispatcher);
		IntableSearchCMD.register(dispatcher);
		ConfigSyncCMD.register(dispatcher);
    }
}