package com.mofengbaizhi.nloptimizer;

import org.apache.logging.log4j.Level;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.core.LogEvent;
import org.apache.logging.log4j.core.Logger;
import org.apache.logging.log4j.core.filter.AbstractFilter;

/** Keep normal logs while avoiding per-entry registration output during client startup. */
final class StartupLogging {
    private static final String REGISTRATE = "com.tterrag.registrate.AbstractRegistrate";
    private static volatile boolean startupFinished;

    private StartupLogging() {}

    static void install() {
        if (!Boolean.getBoolean("nloptimizer.keepRegistrateStartupDebug")) {
            filterStartupDebug(REGISTRATE, "REGISTRATE.REGISTER", null);
        }
        if (!Boolean.getBoolean("nloptimizer.keepLoaderStartupDebug")) {
            filterStartupDebug("net.minecraftforge.fml.javafmlmod.AutomaticEventSubscriber", "LOADING", null);
            filterStartupDebug("mixin", null, "Mixing ");
        }
    }

    private static void filterStartupDebug(String loggerName, String markerName, String messagePrefix) {
        if (LogManager.getLogger(loggerName) instanceof Logger logger) {
            logger.addFilter(new AbstractFilter() {
                @Override
                public Result filter(LogEvent event) {
                    if (startupFinished || event.getLevel() != Level.DEBUG || !loggerName.equals(event.getLoggerName())) {
                        return Result.NEUTRAL;
                    }
                    if (markerName != null && (event.getMarker() == null || !markerName.equals(event.getMarker().getName()))) {
                        return Result.NEUTRAL;
                    }
                    if (messagePrefix != null && (event.getMessage() == null || event.getMessage().getFormat() == null
                            || !event.getMessage().getFormat().startsWith(messagePrefix))) {
                        return Result.NEUTRAL;
                    }
                    return Result.DENY;
                }
            });
        }
    }

    static void finish() {
        startupFinished = true;
    }
}
