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
        if (Boolean.getBoolean("nloptimizer.keepRegistrateStartupDebug")) return;
        if (LogManager.getLogger(REGISTRATE) instanceof Logger logger) {
            logger.addFilter(new AbstractFilter() {
                @Override
                public Result filter(LogEvent event) {
                    if (!startupFinished && REGISTRATE.equals(event.getLoggerName()) && event.getLevel() == Level.DEBUG
                            && event.getMarker() != null && "REGISTRATE.REGISTER".equals(event.getMarker().getName())) {
                        return Result.DENY;
                    }
                    return Result.NEUTRAL;
                }
            });
        }
    }

    static void finish() {
        startupFinished = true;
    }
}
