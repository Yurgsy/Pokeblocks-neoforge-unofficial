package net.yurgsy.yup.command;

import net.yurgsy.yup.registry.PlushRegistry;
import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.suggestion.SuggestionProvider;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.network.chat.Component;

import java.util.Map;
import java.util.Locale;

public class PlushInfoCMD {

	private static final SuggestionProvider<CommandSourceStack> SUGGEST_PLUSH = (context, builder) -> {
		for (String id : PlushRegistry.ALL_PLUSHES.keySet()) builder.suggest(id);
		return builder.buildFuture();
	};

	public static void register(CommandDispatcher<CommandSourceStack> dispatcher) {
		dispatcher.register(
				Commands.literal("yup")
						.then(
								Commands.literal("dollinfo")
										.then(Commands.argument("plush", StringArgumentType.word()).suggests(SUGGEST_PLUSH)
												.executes(PlushInfoCMD::execute))
						));
	}

	private static int execute(CommandContext<CommandSourceStack> context) {
		String name = StringArgumentType.getString(context, "plush");
		CommandSourceStack source = context.getSource();

		if (!PlushRegistry.isRegistered(name)) {
			source.sendFailure(Component.literal("Plush '" + name + "' is not registered"));
			return 0;
		}

		// Assuming you have a PlushData class with a modelFlags() method
		var data = PlushRegistry.getPlushData(name);
		StringBuilder sb = new StringBuilder();
		sb.append("Flags for ").append(name).append(": ");

		Map<?, ?> flags = data.modelFlags();
		for (Map.Entry<?, ?> entry : flags.entrySet()) {
			sb.append(entry.getKey().toString().toLowerCase(Locale.ROOT))
					.append("=")
					.append(entry.getValue())
					.append(" ");
		}

		source.sendSuccess(() -> Component.literal(sb.toString()), false);
		return 1;
	}
}
