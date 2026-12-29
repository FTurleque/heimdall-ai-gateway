package io.heimdall.gateway.domain;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;

/** Complete and conforming result of one inference. */
public sealed interface Answer {

    /** Plain text, returned when the client gives no schema. */
    record Text(String text) implements Answer {
    }

    /** Object following the schema of the client. */
    record Structured(Map<?, ?> output) implements Answer {

        public Structured {
            // Not Map.copyOf: an answer may hold null values.
            output = Collections.unmodifiableMap(new LinkedHashMap<>(output));
        }
    }
}
