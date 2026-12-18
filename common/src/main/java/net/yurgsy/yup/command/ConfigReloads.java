package net.yurgsy.yup.command;

import net.yurgsy.yup.YupServerLifecycle;
import net.minecraft.ChatFormatting;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.network.chat.Component;

import java.util.List;

/** The shared reload-and-report step behind the {@code /yup reload_*} and {@code config sync} commands. */
final class ConfigReloads {

	/** Problem lines shown in chat; the rest are only in the server log. */
	private static final int MAX_PROBLEM_LINES = 10;

	private ConfigReloads() {}

	/**
	 * Reloads every JSON config file (see {@link YupServerLifecycle#reloadConfigs}) and tells the source
	 * what happened. Returns the command result: 1 when every file loaded, else 0.
	 */
	static int reloadAndReport(CommandSourceStack source, String what) {
		YupServerLifecycle.ReloadResult result = YupServerLifecycle.reloadConfigs(source.getServer());
		source.sendSuccess(() -> Component.literal("Reloaded " + what + "."), true);
		hint(source, "Loot rolls use the new values now. Changes to a loot group's loot_tables or a "
				+ "drop_chance apply after /reload.");

		int unusable = result.unusableFiles();
		if (unusable > 0) {
			source.sendFailure(Component.literal(unusable + " config file" + (unusable == 1 ? "" : "s")
					+ " couldn't be used and kept the previous values:"));
		}
		List<String> problems = result.problems();
		if (!problems.isEmpty()) {
			if (unusable == 0) {
				source.sendSuccess(() -> Component.literal(problems.size() + " problem"
						+ (problems.size() == 1 ? "" : "s") + " in the config files:")
						.withStyle(ChatFormatting.YELLOW), false);
			}
			for (String problem : problems.subList(0, Math.min(problems.size(), MAX_PROBLEM_LINES))) {
				source.sendSuccess(() -> Component.literal("- " + problem).withStyle(ChatFormatting.YELLOW), false);
			}
			int more = problems.size() - MAX_PROBLEM_LINES;
			if (more > 0) hint(source, "+" + more + " more, see the server log.");
		}
		return unusable > 0 ? 0 : 1;
	}

	/** A gray hint line, e.g. where a backup went. */
	static void hint(CommandSourceStack source, String text) {
		source.sendSuccess(() -> Component.literal(text).withStyle(ChatFormatting.GRAY), false);
	}
}
