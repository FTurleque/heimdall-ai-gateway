package io.heimdall.gateway;

import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import io.heimdall.gateway.application.ModelKeeper;
import io.quarkus.test.common.QuarkusTestResourceLifecycleManager;
import java.io.IOException;
import java.io.OutputStream;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Map;
import java.util.concurrent.Executors;

/**
 * Local engine whose behaviour is chosen by each test. No model is involved.
 *
 * <p>Its state lives in system properties: Quarkus loads this class in two class loaders.
 */
public class FakeEngine implements QuarkusTestResourceLifecycleManager {

    /** Declared first: the constants below use it. */
    private static final ObjectMapper JSON = new ObjectMapper();

    static final String COMPLETE = "{\"message\":{\"content\":\"Trois faits conservés.\"},\"done\":true,\"done_reason\":\"stop\"}";
    static final String LOADED = "{\"models\":[{\"name\":\"other\"},{\"name\":\"approved-model\"}]}";
    static final String CLOUD_DISABLED = "{\"cloud\":{\"disabled\":true,\"source\":\"env\"}}";

    /** States of an engine that receives no text: cloud active, state absent, unreadable, cut, or above the size read. */
    static final List<String> UNTRUSTED_STATES = List.of("{\"cloud\":{\"disabled\":false,\"source\":\"none\"}}", "{}", "not json", "",
            "{\"cloud\":{\"disabled\":true}", CLOUD_DISABLED + " ".repeat(1 << 20));

    static final String DIGEST = TestProfiles.DIGEST;
    static final String OTHER_DIGEST = "790764642607e3a30ba2b10eca18548e944e8a23073ee3f3e947efcf3c45e59f";
    static final String EMBED_MODEL = "approved-embed:latest";
    /** Model of a generation route whose runtime carries its own instruction. */
    static final String EMBEDDED_MODEL = "modele-integre";
    /** Model of a generation route that the engine does not hold. */
    static final String MISSING_MODEL = "modele-absent";
    /** Lines of a streamed answer: three fragments, then a normal stop. */
    static final String STREAMED = String.join("\n", fragment("Trois "), fragment("faits "), fragment("conservés."), end("stop"));
    static final String OVERFLOW = "{\"error\":\"the input length exceeds the context length\"}";

    private HttpServer server;
    /** State that the first warm-up meets, when a test profile chooses it. */
    private Map<String, String> first = Map.of();

    @Override
    public void init(Map<String, String> initArgs) {
        first = Map.copyOf(initArgs);
    }

    static void reset() {
        set("calls", "0");
        set("loads", "0");
        set("status", "200");
        set("answer", COMPLETE);
        set("delay", "0");
        set("loaded", LOADED);
        set("cloud", CLOUD_DISABLED);
        set("body", "");
        set("load", "");
        // The two operations that load a model count apart.
        set("vector.loads", "0");
        // "1" keeps a load back until a test sets "0". Once answered, the model is in memory.
        set("load.hold", "0");
        set("load.status", "200");
        set("show", "{}");
        // "1" keeps the descriptions of the models back until a test sets "0".
        set("show.hold", "0");
        // Description of one model, apart from the others: a generation route names its own model.
        set("show." + EMBEDDED_MODEL, "{\"system\":\"Instruction synthétique intégrée.\"}");
        set("show.missing", MISSING_MODEL);
        set("stream.answer", STREAMED);
        // Pause before each line after the first, in milliseconds.
        set("stream.delay", "0");
        // Lines sent before the engine cuts the connection; 0 sends them all.
        set("stream.break", "0");
        // "1" keeps the engine silent after its first line, until a test sets "0".
        set("stream.hold", "0");
        // Measures of the instruction of a profile, apart from the calls of requests. "1" keeps their answer back.
        set("counts", "0");
        set("count.status", "200");
        set("count.answer", counted(1_000));
        set("count.hold", "0");
        set("count.body", "");
        set("embed.calls", "0");
        set("embed.status", "200");
        set("embed.answer", "");
        set("embed.body", "");
        set("embed.limit", "1000000");
        set("embed.dimension", "4");
        set("embed.delay", "0");
        // Overflow of a batch whose texts together exceed this many characters, though none does alone; 0 sets none.
        set("embed.batch-limit", "0");
        set("embed.overflow", OVERFLOW);
        set("embed.overflow.status", "400");
        set("tags.digest", DIGEST);
        set("tags.model", EMBED_MODEL);
        set("tags.calls", "0");
        // Runtimes of the synthetic profiles: digest the engine lists for both of them.
        set("runtime.digest", DIGEST);
        // "1" keeps the list of the models, or the version, back until a test sets "0".
        set("tags.hold", "0");
        set("version.hold", "0");
        set("version.calls", "0");
        set("version", "0.32.0");
        set("version.status", "200");
        set("version.answer", "");
        // Replaces the model and the version once a vector call was answered: the engine changed under the request.
        set("next.digest", "");
        set("next.version", "");
    }

    static void set(String name, String value) {
        System.setProperty("fake-engine." + name, value);
    }

    static String get(String name) {
        return System.getProperty("fake-engine." + name);
    }

    /** Inference calls of requests received; loads, probes and the warm-up are not counted. */
    static int calls() {
        return Integer.parseInt(get("calls"));
    }

    static int loads() {
        return Integer.parseInt(get("loads"));
    }

    /** Measures of an instruction received. */
    static int counts() {
        return Integer.parseInt(get("counts"));
    }

    /** Answer to a measure; its output was cut at the bound of the runtime. */
    static String counted(int tokens) {
        return "{\"message\":{\"content\":\"Ok\"},\"done\":true,\"done_reason\":\"length\",\"prompt_eval_count\":" + tokens + "}";
    }

    /** Vector calls received, a text search included. */
    static int embedCalls() {
        return Integer.parseInt(get("embed.calls"));
    }

    @Override
    public Map<String, String> start() {
        reset();
        first.forEach(FakeEngine::set);
        try {
            server = HttpServer.create(new InetSocketAddress(InetAddress.getLoopbackAddress(), 0), 0);
        } catch (IOException e) {
            throw new IllegalStateException(e);
        }
        server.setExecutor(Executors.newVirtualThreadPerTaskExecutor());
        server.createContext("/api/status", exchange -> answer(exchange, "200", get("cloud")));
        server.createContext("/api/ps", exchange -> answer(exchange, "200", get("loaded")));
        server.createContext("/api/show", exchange -> {
            String model = JSON.readTree(read(exchange)).path("model").asText();
            if (model.equals(get("show.missing"))) {
                answer(exchange, "404", "{\"error\":\"model not found\"}");
                return;
            }
            holdBack("show.hold");
            String own = get("show." + model);
            answer(exchange, "200", own == null ? get("show") : own);
        });
        server.createContext("/api/generate", exchange -> {
            String request = read(exchange);
            set("load", request);
            increment("loads");
            load(exchange, request, "{\"done\":true,\"done_reason\":\"load\"}");
        });
        server.createContext("/api/chat", exchange -> {
            String request = read(exchange);
            // Answered at once and apart: the warm-up happens once, whatever the behaviour a test asks for.
            if (request.contains(ModelKeeper.WARM_UP_TEXT)) {
                answer(exchange, "200", COMPLETE);
                return;
            }
            if (request.contains("\"truncate\":false")) {
                increment("counts");
                set("count.body", request);
                holdBack("count.hold");
                answer(exchange, get("count.status"), get("count.answer"));
                return;
            }
            increment("calls");
            set("body", request);
            try {
                Thread.sleep(Long.parseLong(get("delay")));
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
            }
            if (request.contains("\"stream\":true") && "200".equals(get("status"))) {
                stream(exchange);
            } else {
                answer(exchange, get("status"), get("answer"));
            }
        });
        server.createContext("/api/tags", exchange -> {
            increment("tags.calls");
            holdBack("tags.hold");
            answer(exchange, "200", "{\"models\":[{\"name\":\"other\",\"digest\":\"" + OTHER_DIGEST + "\"},{\"name\":\""
                    + get("tags.model") + "\",\"model\":\"" + get("tags.model") + "\",\"digest\":\"" + get("tags.digest") + "\"}," + runtime("approved-model") + "," + runtime(EMBEDDED_MODEL) + "]}");
        });
        server.createContext("/api/version", exchange -> {
            increment("version.calls");
            holdBack("version.hold");
            answer(exchange, get("version.status"),
                get("version.answer").isEmpty() ? "{\"version\":\"" + get("version") + "\"}" : get("version.answer"));
        });
        server.createContext("/api/embed", exchange -> {
            String request = read(exchange);
            if (JSON.readTree(request).path("input").isEmpty()) {
                set("load", request);
                increment("vector.loads");
                load(exchange, request, "{\"embeddings\":[]}");
                return;
            }
            increment("embed.calls");
            set("embed.body", request);
            try {
                Thread.sleep(Long.parseLong(get("embed.delay")));
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
            }
            Reply reply = get("embed.answer").isEmpty() ? vectors(request) : new Reply(get("embed.status"), get("embed.answer"));
            if (!get("next.digest").isEmpty()) {
                set("tags.digest", get("next.digest"));
            }
            if (!get("next.version").isEmpty()) {
                set("version", get("next.version"));
            }
            answer(exchange, reply.status(), reply.body());
        });
        server.start();
        return Map.of("heimdall.engine.url", "http://127.0.0.1:" + server.getAddress().getPort());
    }

    /** Answers a load once a test lets it end, then lists the model in memory. */
    private static void load(HttpExchange exchange, String request, String done) throws IOException {
        holdBack("load.hold");
        if (!"200".equals(get("load.status"))) {
            answer(exchange, get("load.status"), "{\"error\":\"load refused\"}");
            return;
        }
        String model = JSON.readTree(request).path("model").asText();
        if (!get("loaded").contains('"' + model + '"')) {
            set("loaded", get("loaded").replace("]}", ",{\"name\":\"" + model + "\"}]}"));
        }
        answer(exchange, "200", done);
    }

    private static String runtime(String model) {
        return "{\"name\":\"" + model + ":latest\",\"model\":\"" + model + ":latest\",\"digest\":\"" + get("runtime.digest") + "\"}";
    }

    private record Reply(String status, String body) {
    }

    /** Line of a streamed answer that carries one fragment. */
    static String fragment(String content) {
        return "{\"message\":{\"role\":\"assistant\",\"content\":" + JSON.valueToTree(content) + "},\"done\":false}";
    }

    /** Last line of a streamed answer. */
    static String end(String reason) {
        return "{\"message\":{\"role\":\"assistant\",\"content\":\"\"},\"done\":true,\"done_reason\":\"" + reason + "\"}";
    }

    /**
     * Sends the lines one by one. A cut announces more bytes than it sends, so that the caller sees a broken answer;
     * it waits like any other line, so that a test can hold it until the lines already sent have been read.
     */
    private static void stream(HttpExchange exchange) throws IOException {
        String[] lines = get("stream.answer").split("\n");
        int cut = Integer.parseInt(get("stream.break"));
        exchange.sendResponseHeaders(200, cut > 0 ? 1 << 20 : 0);
        OutputStream out = exchange.getResponseBody();
        for (int index = 0; index < lines.length; index++) {
            if (cut > 0 && index == cut) {
                pauseBetweenLines();
                exchange.close();
                return;
            }
            if (index > 0) {
                pauseBetweenLines();
            }
            out.write((lines[index] + "\n").getBytes(StandardCharsets.UTF_8));
            out.flush();
        }
        out.close();
    }

    private static void pauseBetweenLines() {
        try {
            Thread.sleep(Long.parseLong(get("stream.delay")));
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
        holdBack("stream.hold");
    }

    /** Waits as long as the property is "1", within a generous bound. */
    private static void holdBack(String name) {
        long patience = System.nanoTime() + 60_000_000_000L;
        try {
            while ("1".equals(get(name)) && System.nanoTime() < patience) {
                Thread.sleep(5);
            }
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
    }

    /** One unit vector per text, unless a text exceeds the context the test sets and truncation is not asked. */
    private static Reply vectors(String request) {
        try {
            JsonNode root = JSON.readTree(request);
            boolean strict = root.path("truncate").isBoolean() && !root.path("truncate").booleanValue();
            int dimension = Integer.parseInt(get("embed.dimension"));
            int batchLimit = Integer.parseInt(get("embed.batch-limit"));
            int total = 0;
            for (JsonNode text : root.path("input")) {
                total += text.textValue().length();
            }
            if (strict && batchLimit > 0 && root.path("input").size() > 1 && total > batchLimit) {
                return new Reply(get("embed.overflow.status"), get("embed.overflow"));
            }
            StringBuilder out = new StringBuilder("{\"model\":\"" + EMBED_MODEL + "\",\"embeddings\":[");
            for (JsonNode text : root.path("input")) {
                if (strict && text.textValue().length() > Integer.parseInt(get("embed.limit"))) {
                    return new Reply(get("embed.overflow.status"), get("embed.overflow"));
                }
                out.append(out.charAt(out.length() - 1) == '[' ? "" : ",").append(unit(text.textValue(), dimension));
            }
            return new Reply("200", out.append("]}").toString());
        } catch (IOException e) {
            return new Reply("400", "{}");
        }
    }

    private static String unit(String text, int dimension) {
        double[] raw = new double[dimension];
        double squares = 0;
        for (int i = 0; i < dimension; i++) {
            raw[i] = Math.sin(text.hashCode() + i + 1.0);
            squares += raw[i] * raw[i];
        }
        StringBuilder vector = new StringBuilder("[");
        for (int i = 0; i < dimension; i++) {
            vector.append(i == 0 ? "" : ",").append(raw[i] / Math.sqrt(squares));
        }
        return vector.append("]").toString();
    }

    private static synchronized void increment(String name) {
        set(name, String.valueOf(Integer.parseInt(get(name)) + 1));
    }

    private static String read(HttpExchange exchange) throws IOException {
        return new String(exchange.getRequestBody().readAllBytes(), StandardCharsets.UTF_8);
    }

    private static void answer(HttpExchange exchange, String status, String content) throws IOException {
        byte[] body = content.getBytes(StandardCharsets.UTF_8);
        exchange.sendResponseHeaders(Integer.parseInt(status), body.length);
        try (OutputStream out = exchange.getResponseBody()) {
            out.write(body);
        }
    }

    @Override
    public void stop() {
        server.stop(0);
    }
}
