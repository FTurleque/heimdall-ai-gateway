package io.heimdall.gateway.ollama;

import io.heimdall.gateway.domain.ChatMessage;
import io.heimdall.gateway.domain.OutputSchema;
import io.heimdall.gateway.domain.RuntimeRule;
import java.time.Duration;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Body of the {@code /api/chat} call that serves a request, whatever its operation. Its fields always come in one order.
 *
 * @param keepAlive time the engine keeps the model after the call
 * @param seed seed sent with the options, to a runtime that takes them
 */
record ChatBody(Duration keepAlive, int seed) {

    /** @param schema schema the answer must follow, or {@code null} for a plain text */
    Map<String, Object> of(String model, RuntimeRule runtime, List<ChatMessage> messages, OutputSchema schema, boolean stream) {
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("model", model);
        body.put("stream", stream);
        body.put("keep_alive", keepAlive.toSeconds());
        body.put("messages", messages.stream().map(ChatBody::entry).toList());
        if (runtime.sendsOptions()) {
            Map<String, Object> options = new LinkedHashMap<>();
            options.put("temperature", 0);
            options.put("seed", seed);
            options.put("num_ctx", runtime.contextTokens());
            options.put("num_predict", runtime.outputTokens());
            body.put("options", options);
        }
        if (schema != null) {
            body.put("format", schema.definition());
        }
        return body;
    }

    private static Map<String, Object> entry(ChatMessage message) {
        Map<String, Object> entry = new LinkedHashMap<>();
        entry.put("role", message.role());
        entry.put("content", message.content());
        return entry;
    }
}
