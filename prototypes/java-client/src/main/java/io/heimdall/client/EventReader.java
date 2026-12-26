package io.heimdall.client;

import java.io.ByteArrayOutputStream;
import java.nio.charset.StandardCharsets;

/** Reads the events of a {@code text/event-stream} answer. An event the stream cuts before its blank line does not count. */
final class EventReader {

    /** Bytes of the answer, in pieces of any size, then {@code null}. */
    @FunctionalInterface
    interface Source {
        byte[] next() throws InterruptedException;
    }

    /** @param data lines of the {@code data} field, joined by a line feed */
    record Event(String name, String data) {
    }

    private final Source source;
    private final ByteArrayOutputStream line = new ByteArrayOutputStream();
    private byte[] chunk = new byte[0];
    private int position;
    private String name = "";
    private StringBuilder data;

    EventReader(Source source) {
        this.source = source;
    }

    /** Next event, or {@code null} once the answer is complete. */
    Event next() throws InterruptedException {
        while (true) {
            while (position < chunk.length) {
                byte read = chunk[position++];
                if (read != '\n') {
                    line.write(read);
                    continue;
                }
                Event event = accept(line.toString(StandardCharsets.UTF_8));
                line.reset();
                if (event != null) {
                    return event;
                }
            }
            byte[] more = source.next();
            if (more == null) {
                return null;
            }
            chunk = more;
            position = 0;
        }
    }

    /** Takes one line in; a blank one ends the event. Comments and fields the contract does not use are ignored. */
    private Event accept(String received) {
        String text = received.endsWith("\r") ? received.substring(0, received.length() - 1) : received;
        if (text.isEmpty()) {
            Event event = data == null ? null : new Event(name, data.toString());
            name = "";
            data = null;
            return event;
        }
        int colon = text.indexOf(':');
        String field = colon < 0 ? text : text.substring(0, colon);
        String value = colon < 0 ? "" : text.substring(colon + 1);
        if (value.startsWith(" ")) {
            value = value.substring(1);
        }
        if ("event".equals(field)) {
            name = value;
        } else if ("data".equals(field)) {
            data = data == null ? new StringBuilder(value) : data.append('\n').append(value);
        }
        return null;
    }
}
