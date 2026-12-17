package net.yurgsy.yup.item;

import net.yurgsy.yup.config.JsonConfigFile;
import net.yurgsy.yup.config.LineListFormat;
import net.yurgsy.yup.plush.ModelFlag;

import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.EnumSet;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

/**
 * Flags to ignore when working out a variant's rarity and loot weight, from
 * {@code ignored_rarity_flags.json} (hidden by default).
 *
 * <p>Use case: the noice Eiscue comes from shearing a regular Eiscue, so it should share its rarity
 * even though the {@code noice} flag would normally add a weight penalty.
 *
 * <p>Each entry is either:
 * <ul>
 *   <li><b>per plush</b>: {@code "id flag [flag ...]"}; the flags are ignored for that plush only
 *       ({@code "eiscue noice"});</li>
 *   <li><b>blanket</b>: {@code "flag"}, a single flag ignored for every plush ({@code "noice"}).</li>
 * </ul>
 * A plush's ignored set is the union of the blanket flags and its own. Pack overrides add to the
 * rules; they can't remove one.
 */
public final class PlushRarityIgnoredFlags {

	/** The loaded rules: per-plush flags (lower-case id → flags) and blanket flags. Immutable. */
	public record Rules(Map<String, Set<ModelFlag>> byPlush, Set<ModelFlag> global) {}

	public static final Format FORMAT = new Format();

	public static final JsonConfigFile<Rules> FILE = new JsonConfigFile<>("ignored_rarity_flags.json", FORMAT);

	private PlushRarityIgnoredFlags() {}

	/** Points the file at the server's config folder and loads it. Call during server startup. */
	public static void initialize(Path serverDir) {
		FILE.initialize(serverDir);
	}

	public static void reload() {
		FILE.reload();
	}

	/**
	 * The flags to ignore for {@code plush}: the blanket flags plus its own. Answers from the server's
	 * {@link ServerOverrides} snapshot when one is active.
	 */
	public static Set<ModelFlag> getIgnoredFlags(String plush) {
		ServerOverrides.Remote remote = ServerOverrides.current();
		Rules rules = remote != null ? remote.ignoredFlags() : FILE.get();

		Set<ModelFlag> specific = rules.byPlush().get(plush.toLowerCase(Locale.ROOT));
		if (specific == null || specific.isEmpty()) return rules.global();
		if (rules.global().isEmpty()) return specific;

		Set<ModelFlag> union = EnumSet.copyOf(rules.global());
		union.addAll(specific);
		return Collections.unmodifiableSet(union);
	}

	/** The local entries as config lines, sorted; the server exports these to clients. */
	public static List<String> exportLines() {
		return FORMAT.export(FILE.get());
	}

	/** The {@code ignored_rarity_flags.json} format. */
	public static final class Format extends LineListFormat<Rules, Format.Builder> {

		static final class Builder {
			final Map<String, Set<ModelFlag>> byPlush = new HashMap<>();
			final Set<ModelFlag> global = EnumSet.noneOf(ModelFlag.class);
		}

		@Override
		protected Builder newBuilder() {
			return new Builder();
		}

		@Override
		protected void parseLine(Builder builder, String line) throws EntryException {
			String[] tokens = tokens(line);
			if (tokens.length == 1) {
				ModelFlag flag = ModelFlag.fromTagName(tokens[0]);
				if (flag == null) {
					throw new EntryException("a one-word entry must be a flag to ignore for every plush (flags: "
							+ ModelFlag.allTagNames() + ")");
				}
				builder.global.add(flag);
				return;
			}
			Set<ModelFlag> flags = flags(tokens, 1, tokens.length);
			builder.byPlush.computeIfAbsent(id(tokens[0]), k -> EnumSet.noneOf(ModelFlag.class)).addAll(flags);
		}

		@Override
		protected Rules build(Builder builder) {
			return freeze(builder.byPlush, builder.global);
		}

		@Override
		public Rules merge(Rules base, Rules override) {
			Map<String, Set<ModelFlag>> byPlush = new HashMap<>();
			for (Rules rules : List.of(base, override)) {
				for (Map.Entry<String, Set<ModelFlag>> e : rules.byPlush().entrySet()) {
					byPlush.computeIfAbsent(e.getKey(), k -> EnumSet.noneOf(ModelFlag.class)).addAll(e.getValue());
				}
			}
			Set<ModelFlag> global = EnumSet.noneOf(ModelFlag.class);
			global.addAll(base.global());
			global.addAll(override.global());
			return freeze(byPlush, global);
		}

		@Override
		public List<String> export(Rules value) {
			List<String> lines = new ArrayList<>();
			for (ModelFlag flag : value.global()) lines.add(flag.getTagName());
			for (Map.Entry<String, Set<ModelFlag>> e : value.byPlush().entrySet()) {
				StringBuilder sb = new StringBuilder(e.getKey());
				List<ModelFlag> sorted = new ArrayList<>(e.getValue());
				sorted.sort(Comparator.comparingInt(ModelFlag::getSortOrder));
				for (ModelFlag flag : sorted) sb.append(' ').append(flag.getTagName());
				lines.add(sb.toString());
			}
			Collections.sort(lines);
			return lines;
		}

		@Override
		public String describe(Rules value) {
			return value.byPlush().size() + " plush rule(s), " + value.global().size() + " blanket flag(s)";
		}

		private static Rules freeze(Map<String, Set<ModelFlag>> byPlush, Set<ModelFlag> global) {
			Map<String, Set<ModelFlag>> frozen = new HashMap<>();
			for (Map.Entry<String, Set<ModelFlag>> e : byPlush.entrySet()) {
				frozen.put(e.getKey(), Collections.unmodifiableSet(EnumSet.copyOf(e.getValue())));
			}
			Set<ModelFlag> frozenGlobal = global.isEmpty()
					? Collections.emptySet()
					: Collections.unmodifiableSet(EnumSet.copyOf(global));
			return new Rules(Map.copyOf(frozen), frozenGlobal);
		}
	}
}
