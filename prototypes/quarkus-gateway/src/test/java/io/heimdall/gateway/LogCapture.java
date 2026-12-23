package io.heimdall.gateway;

import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.logging.Handler;
import java.util.logging.LogRecord;
import java.util.logging.Logger;

/** Keeps the lines that one logger category writes, until it is closed. */
final class LogCapture extends Handler implements AutoCloseable {

    private final List<String> lines = new CopyOnWriteArrayList<>();
    private final Logger root = Logger.getLogger("");
    private final String category;

    LogCapture(String category) {
        this.category = category;
        root.addHandler(this);
    }

    List<String> lines() {
        return lines;
    }

    @Override
    public void publish(LogRecord logRecord) {
        if (category.equals(logRecord.getLoggerName())) {
            lines.add(logRecord.getMessage());
        }
    }

    @Override
    public void flush() {
        // Lines are kept in memory.
    }

    @Override
    public void close() {
        root.removeHandler(this);
    }
}
