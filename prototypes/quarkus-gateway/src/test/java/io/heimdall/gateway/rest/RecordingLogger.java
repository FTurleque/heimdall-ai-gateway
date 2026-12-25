package io.heimdall.gateway.rest;

import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;
import org.jboss.logging.Logger;

/** Keeps every formatted line, for tests without a server. */
final class RecordingLogger extends Logger {

    private static final long serialVersionUID = 1L;

    private final transient List<String> lines = new CopyOnWriteArrayList<>();

    RecordingLogger() {
        super("test");
    }

    List<String> lines() {
        return lines;
    }

    @Override
    public boolean isEnabled(Level level) {
        return true;
    }

    @Override
    protected void doLog(Level level, String loggerClassName, Object message, Object[] parameters, Throwable thrown) {
        lines.add(String.valueOf(message));
    }

    @Override
    protected void doLogf(Level level, String loggerClassName, String format, Object[] parameters, Throwable thrown) {
        lines.add(String.format(format, parameters));
    }
}
