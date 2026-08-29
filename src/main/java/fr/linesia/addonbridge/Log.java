package fr.linesia.addonbridge;

import org.powernukkitx.plugin.PluginLogger;

public final class Log {

    public enum Level {
        QUIET,
        NORMAL,
        VERBOSE;

        public static Level parse(String raw) {
            if (raw == null) {
                return NORMAL;
            }
            return switch (raw.trim().toLowerCase(java.util.Locale.ROOT)) {
                case "quiet", "silent" -> QUIET;
                case "verbose", "debug" -> VERBOSE;
                default -> NORMAL;
            };
        }
    }

    private final PluginLogger delegate;
    private final Level level;

    public Log(PluginLogger delegate, Level level) {
        this.delegate = delegate;
        this.level = level;
    }

    public void info(String message) {
        if (level != Level.QUIET) {
            delegate.info(message);
        }
    }

    public void detail(String message) {
        if (level == Level.VERBOSE) {
            delegate.info(message);
        }
    }

    public void warn(String message) {
        delegate.warning(message);
    }

    public void warn(String message, Throwable error) {
        if (level == Level.VERBOSE) {
            delegate.warning(message + ": " + describe(error), error);
        } else {
            delegate.warning(message + ": " + describe(error));
        }
    }

    public void error(String message, Throwable error) {
        if (level == Level.VERBOSE) {
            delegate.error(message + ": " + describe(error), error);
        } else {
            delegate.error(message + ": " + describe(error));
        }
    }

    private static String describe(Throwable error) {
        String message = error.getMessage();
        return error.getClass().getSimpleName() + (message == null ? "" : ": " + message);
    }
}
