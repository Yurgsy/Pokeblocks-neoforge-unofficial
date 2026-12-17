package net.yurgsy.yup.config;

/**
 * How one JSON config file under {@code config/yup/} is parsed and layered. Implementations are
 * stateless and produce immutable values, so a loaded value can be published to other threads as is.
 *
 * @param <T> the parsed value (an immutable map or record)
 */
public interface JsonConfigFormat<T> {

	/** The value of a file with no entries. */
	T empty();

	/**
	 * Parses one document: the base file, or one resource pack's override of it. Entries that can't be
	 * used are reported to {@code problems} and skipped; the rest still load.
	 *
	 * @throws FormatException when the document as a whole is unusable (not JSON, or the wrong shape)
	 */
	T parse(String json, ConfigProblems problems) throws FormatException;

	/** {@code override} layered on top of {@code base}: what a pack's entries replace or add. */
	T merge(T base, T override);

	/** A short summary for the load log line, e.g. {@code "12 entries"}. */
	String describe(T value);

	/**
	 * A JSON parser error as a short reason, e.g. {@code "it is not valid JSON (Unterminated array at line 3
	 * column 5)"}: the exception class name and Gson's {@code path $...} tail are dropped.
	 */
	static String invalidJson(Throwable e) {
		String message = e.getMessage() == null ? e.getClass().getSimpleName() : e.getMessage();
		message = message.replaceFirst("^[\\w.$]+(Exception|Error): ", "").replaceFirst(" path \\$.*$", "");
		return "it is not valid JSON (" + message + ")";
	}

	/** The document as a whole can't be used; the message says why, in terms an admin can act on. */
	final class FormatException extends Exception {
		public FormatException(String message) {
			super(message);
		}

		public FormatException(String message, Throwable cause) {
			super(message, cause);
		}
	}
}
