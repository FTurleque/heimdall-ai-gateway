package io.heimdall.client;

import static org.junit.jupiter.api.Assertions.assertAll;
import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assertions.fail;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ArrayNode;
import com.fasterxml.jackson.databind.node.ObjectNode;
import com.fasterxml.jackson.dataformat.yaml.YAMLFactory;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Path;
import java.time.OffsetDateTime;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.EnumSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.OptionalInt;
import java.util.Set;
import java.util.TreeMap;
import java.util.TreeSet;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.Timeout;

/**
 * REL-03-S1: the client reads every example of answer and of refusal of the contract, by every operation that can receive
 * it. An example the client does not support fails here, and so does an operation that no example reaches.
 */
@Timeout(120)
class ContractExamplesTest {

    private static final Path API = Path.of("..", "..", "docs", "api");
    private static final ObjectMapper JSON = new ObjectMapper();
    private static final String REQUEST_ID = "7c1d36d9-089b-469d-836c-443cb22a8cdc";
    private static final JsonNode SCHEMA = JSON.createObjectNode().put("type", "object");
    /** What an application sends: no answer holds them. */
    private static final Set<String> REQUESTS = Set.of("Input", "VectorInput", "GenerationInput");
    /** Status of each code, as the responses of the contract describe them. */
    private static final Map<ErrorCode, Integer> STATUS = Map.ofEntries(Map.entry(ErrorCode.INVALID_INPUT, 400),
            Map.entry(ErrorCode.UNAUTHENTICATED, 401), Map.entry(ErrorCode.FORBIDDEN, 403), Map.entry(ErrorCode.TOO_LARGE, 413),
            Map.entry(ErrorCode.UNSUPPORTED_MEDIA, 415), Map.entry(ErrorCode.CONTEXT_LIMIT, 422),
            Map.entry(ErrorCode.QUOTA_EXHAUSTED, 429), Map.entry(ErrorCode.BUSY, 429), Map.entry(ErrorCode.BAD_RESPONSE, 502),
            Map.entry(ErrorCode.UNAVAILABLE, 503), Map.entry(ErrorCode.TIMEOUT, 504));

    private final Map<String, Integer> read = new TreeMap<>();

    /** One operation of the contract, called with a request that fits the answer to come. */
    private interface Call {
        Object on(HeimdallClient client) throws InterruptedException;
    }

    private static final Call SUMMARIZE = client -> client.summarize("Texte synthétique.");
    private static final Call GENERATE = client -> client.generate(GenerationRequest.ofText("fiche-synthetique", "Bonjour."));
    private static final Call STREAM = client -> client.stream(GenerationRequest.ofText("fiche-synthetique", "Bonjour."), fragment -> { });
    private static final Call METRICS = HeimdallClient::metrics;
    private static final Call EMBED = client -> client.embed(List.of("Texte synthétique."), ExpectedSpace.firstReading());
    /** Calls whose answer may be a refusal, by operation of the contract. */
    private static final Map<String, Call> CALLS = Map.of("summarize", SUMMARIZE, "generate", GENERATE, "embed", EMBED, "metrics", METRICS);

    @Test
    void REL_03_S1_readsEveryExampleOfAnswerAndOfRefusal() throws IOException, InterruptedException {
        int served = 0;
        for (JsonNode example : JSON.readTree(API.resolve("exemples.json").toFile()).get("cases")) {
            String schema = example.get("schema").textValue();
            if (example.get("valid").booleanValue() && !REQUESTS.contains(schema)) {
                readExample(example.get("name").textValue(), schema, example.get("value"));
                served++;
            }
        }
        for (Inline example : inlineExamples()) {
            readInline(example);
            served++;
        }
        assertTrue(served > 0);
        assertEquals(operationsWithResultOrRefusal(), read.keySet(), "examples read by operation: " + read);
        assertTrue(read.values().stream().allMatch(count -> count >= 1), read.toString());
        // Published in the surefire report: the proof of REL-03-S1 is a count.
        System.out.println("Contract examples: " + served + " served, read by operation " + read);
    }

    /** The other examples are answers the contract forbids: none crashes the client nor reaches the application as text. */
    @Test
    void readsOrRefusesWithoutACrashWhatTheContractForbids() throws IOException, InterruptedException {
        int served = 0;
        Map<String, Call> calls = Map.of("Result", SUMMARIZE, "GenerationResult", GENERATE, "VectorResult", EMBED, "Failure", SUMMARIZE,
                "VectorFailure", EMBED, "OperationStates", HeimdallClient::readiness);
        for (JsonNode example : JSON.readTree(API.resolve("exemples.json").toFile()).get("cases")) {
            Call call = calls.get(example.get("schema").textValue());
            if (example.get("valid").booleanValue() || call == null) {
                continue;
            }
            served++;
            int status = example.get("schema").textValue().endsWith("Failure") ? 503 : 200;
            try (TrialGateway gateway = new TrialGateway().then(TrialGateway.json(status, example.get("value").toString()))) {
                call.on(gateway.client().build());
            } catch (HeimdallException refused) {
                example.get("value").findValuesAsText("excerpt").forEach(text -> assertFalse(refused.getMessage().contains(text)));
            }
        }
        assertTrue(served > 10, "examples served: " + served);
    }

    @Test
    void knowsExactlyTheCodesOfTheContract() {
        List<String> codes = new ArrayList<>();
        contract().at("/components/schemas/ErrorCode/enum").forEach(code -> codes.add(code.textValue()));
        assertEquals(codes, Arrays.stream(ErrorCode.values()).map(Enum::name).toList());
        assertEquals(EnumSet.allOf(ErrorCode.class), STATUS.keySet());
    }

    /** Serves one example the way the gateway would, and checks what the client makes of it. */
    private void readExample(String name, String schema, JsonNode value) throws IOException, InterruptedException {
        switch (schema) {
            case "Result" -> readOutput(name, "summarize", value, "summary");
            case "GenerationResult" -> readOutput(name, "generate", value, "text");
            case "VectorResult" -> readVectors(value);
            case "VectorSignature" -> readVectors(vectorResult(value));
            case "OperationStates" -> readStates(200, value);
            case "Metrics" -> readMetrics(value);
            case "RequestCount" -> readMetrics(metricsWith("requests", value));
            case "AdmittedLoad" -> readMetrics(metricsWith("admitted", value));
            case "GenerationFragment" -> readStream(List.of(value.get("text").textValue()), REQUEST_ID);
            case "GenerationDone" -> readStream(List.of("Texte."), value.get("requestId").textValue());
            case "ProfileName" -> readProfile(value.textValue());
            case "Failure" -> readFailure(value);
            case "VectorFailure" -> readRefusal("embed", EMBED, value);
            default -> fail("No operation of the client reads the example « " + name + " », of schema " + schema);
        }
    }

    private void readOutput(String name, String operation, JsonNode value, String property) throws IOException, InterruptedException {
        boolean summary = "summarize".equals(operation);
        GenerationRequest request = GenerationRequest.ofText("fiche-synthetique", "Bonjour.");
        try (TrialGateway gateway = new TrialGateway().then(TrialGateway.json(200, value.toString()))) {
            HeimdallClient client = gateway.client().build();
            if (value.has("output")) {
                StructuredAnswer answer = summary ? client.summarize("Bonjour.", SCHEMA) : client.generate(request, SCHEMA);
                assertEquals(value.get("output"), answer.output(), name);
                assertEquals(value.get("requestId").textValue(), answer.requestId().toString());
            } else {
                TextAnswer answer = summary ? client.summarize("Bonjour.") : client.generate(request);
                assertEquals(value.get(property).textValue(), answer.text(), name);
                assertEquals(value.get("requestId").textValue(), answer.requestId().toString());
            }
        }
        count(operation);
    }

    private void readVectors(JsonNode value) throws IOException, InterruptedException {
        JsonNode expected = value.get("vectors");
        try (TrialGateway gateway = new TrialGateway().then(TrialGateway.json(200, value.toString()))) {
            Vectors vectors = gateway.client().build().embed(Collections.nCopies(expected.size(), "Texte."), ExpectedSpace.firstReading());
            assertEquals(expected.size(), vectors.size());
            for (int i = 0; i < expected.size(); i++) {
                assertArrayEquals(JSON.convertValue(expected.get(i), double[].class), vectors.get(i));
            }
            assertEquals(value.get("signature"), JSON.valueToTree(vectors.signature()));
            assertEquals(value.get("requestId").textValue(), vectors.requestId().toString());
        }
        count("embed");
    }

    private void readStates(int status, JsonNode value) throws IOException, InterruptedException {
        try (TrialGateway gateway = new TrialGateway().then(TrialGateway.json(status, value.toString()))) {
            OperationStates states = gateway.client().build().readiness();
            assertEquals(List.of("ready".equals(value.get("summary").textValue()), "ready".equals(value.get("vectors").textValue()),
                    "ready".equals(value.get("generation").textValue())), List.of(states.summary(), states.vectors(), states.generation()));
        }
        count("ready");
    }

    private void readMetrics(JsonNode value) throws IOException, InterruptedException {
        try (TrialGateway gateway = new TrialGateway().then(TrialGateway.json(200, value.toString()))) {
            Metrics metrics = gateway.client().build().metrics();
            assertEquals(OffsetDateTime.parse(value.get("since").textValue()).toInstant(), metrics.since());
            // Compared as text: the counters are read as long, the tree holds int.
            assertEquals(value.get("requests").toString(), JSON.writeValueAsString(metrics.requests()));
            assertEquals(value.get("admitted").toString(), JSON.writeValueAsString(metrics.admitted()));
        }
        count("metrics");
    }

    private void readStream(List<String> fragments, String requestId) throws IOException, InterruptedException {
        List<String> chunks = new ArrayList<>();
        for (String fragment : fragments) {
            chunks.add(event("fragment", JSON.createObjectNode().put("text", fragment).toString()));
        }
        chunks.add(event("done", JSON.createObjectNode().put("requestId", requestId).toString()));
        readStream(chunks.toArray(String[]::new), fragments, requestId);
    }

    private void readStream(String[] chunks, List<String> fragments, String requestId) throws IOException, InterruptedException {
        List<String> received = new ArrayList<>();
        try (TrialGateway gateway = new TrialGateway().then(TrialGateway.events(chunks))) {
            TextAnswer answer = gateway.client().build().stream(GenerationRequest.ofText("approfondir", "Bonjour."), received::add);
            assertEquals(fragments, received);
            assertEquals(String.join("", fragments), answer.text());
            assertEquals(requestId, answer.requestId().toString());
        }
        count("generate (stream)");
    }

    private void readProfile(String profile) throws IOException, InterruptedException {
        String header = AnswerReader.PROFILE + ": " + profile;
        String body = JSON.createObjectNode().put("requestId", REQUEST_ID).put("summary", "Texte.").put("text", "Texte.").toString();
        for (Call call : List.of(SUMMARIZE, GENERATE)) {
            try (TrialGateway gateway = new TrialGateway().then(TrialGateway.json(200, body, header))) {
                assertEquals(Optional.of(profile), ((TextAnswer) call.on(gateway.client().build())).profile());
            }
        }
        count("summarize");
        count("generate");
    }

    /** A failure without a position can end any operation with a token, and an open stream. */
    private void readFailure(JsonNode value) throws IOException, InterruptedException {
        Map<String, Call> calls = new LinkedHashMap<>(Map.of("summarize", SUMMARIZE, "generate", GENERATE, "generate (stream)", STREAM,
                "metrics", METRICS));
        for (Map.Entry<String, Call> call : calls.entrySet()) {
            readRefusal(call.getKey(), call.getValue(), value);
        }
        try (TrialGateway gateway = new TrialGateway().then(
                TrialGateway.events(event("fragment", "{\"text\":\"Texte.\"}"), event("error", value.toString())))) {
            check(value, assertThrows(HeimdallRefusal.class, () -> STREAM.on(gateway.client().build())));
            assertEquals(1, gateway.requests().size());
        }
        count("generate (stream)");
    }

    private void readRefusal(String operation, Call call, JsonNode value) throws IOException {
        int status = STATUS.get(ErrorCode.valueOf(value.get("code").textValue()));
        try (TrialGateway gateway = new TrialGateway().then(TrialGateway.json(status, value.toString()))) {
            check(value, assertThrows(HeimdallRefusal.class, () -> call.on(gateway.client().build())));
            assertEquals(1, gateway.requests().size());
        }
        count(operation);
    }

    private static void check(JsonNode value, HeimdallRefusal refusal) {
        assertAll(() -> assertEquals(value.get("code").textValue(), refusal.code().name()),
                () -> assertEquals(value.get("requestId").textValue(), refusal.requestId().orElseThrow().toString()),
                () -> assertEquals(value.has("textIndex") ? OptionalInt.of(value.get("textIndex").intValue()) : OptionalInt.empty(),
                        refusal.textIndex()));
    }

    private void count(String operation) {
        read.merge(operation, 1, Integer::sum);
    }

    /** Example written in the contract itself, next to the answer it illustrates. */
    private record Inline(String operation, int status, String type, JsonNode value) {
    }

    private static List<Inline> inlineExamples() {
        List<Inline> examples = new ArrayList<>();
        for (JsonNode path : contract().get("paths")) {
            for (JsonNode operation : path) {
                operation.get("responses").properties().forEach(response -> response.getValue().path("content").properties()
                        .stream().filter(content -> content.getValue().has("example"))
                        .forEach(content -> examples.add(new Inline(operation.get("operationId").textValue(),
                                Integer.parseInt(response.getKey()), content.getKey(), content.getValue().get("example")))));
            }
        }
        assertFalse(examples.isEmpty());
        return examples;
    }

    private void readInline(Inline example) throws IOException, InterruptedException {
        JsonNode value = example.value();
        if ("text/event-stream".equals(example.type())) {
            // YAML drops the blank line that ends the last event.
            readStream((value.textValue().stripTrailing() + "\n\n").split("(?<=\n\n)"), List.of("La bibliothèque ouvre ", "samedi."), REQUEST_ID);
        } else if (value.has("code")) {
            assertEquals(STATUS.get(ErrorCode.valueOf(value.get("code").textValue())), example.status());
            Call call = CALLS.get(example.operation());
            assertNotNull(call, "No operation of the client reads the refusal of " + example.operation());
            readRefusal(example.operation(), call, value);
        } else {
            switch (example.operation()) {
                case "summarize" -> readOutput("contract", "summarize", value, "summary");
                case "generate" -> readOutput("contract", "generate", value, "text");
                case "embed" -> readVectors(value);
                case "metrics" -> readMetrics(value);
                case "ready" -> readStates(example.status(), value);
                default -> fail("No operation of the client reads the example of " + example.operation());
            }
        }
    }

    /** Operations of the contract that answer with a body. Generation counts twice: whole, and as events. */
    private static Set<String> operationsWithResultOrRefusal() {
        Set<String> operations = new TreeSet<>();
        for (JsonNode path : contract().get("paths")) {
            for (JsonNode operation : path) {
                for (JsonNode response : operation.get("responses")) {
                    response.path("content").fieldNames().forEachRemaining(type -> operations.add(
                            operation.get("operationId").textValue() + ("text/event-stream".equals(type) ? " (stream)" : "")));
                }
            }
        }
        return operations;
    }

    private static JsonNode contract() {
        return Contract.TREE;
    }

    /** Read once: it is the longest step of these tests. */
    private static final class Contract {

        private static final JsonNode TREE = read();

        private static JsonNode read() {
            try {
                return new ObjectMapper(new YAMLFactory()).readTree(API.resolve("heimdall.yaml").toFile());
            } catch (IOException e) {
                throw new UncheckedIOException(e);
            }
        }
    }

    private static String event(String name, String data) {
        return "event: " + name + "\ndata: " + data + "\n\n";
    }

    private static ObjectNode vectorResult(JsonNode signature) {
        ObjectNode result = JSON.createObjectNode().put("requestId", REQUEST_ID);
        result.set("signature", signature);
        ArrayNode vector = result.putArray("vectors").addArray();
        for (int i = 0; i < signature.get("dimension").intValue(); i++) {
            vector.add(0.5);
        }
        return result;
    }

    private static ObjectNode metricsWith(String property, JsonNode entry) {
        ObjectNode metrics = JSON.createObjectNode().put("since", "2027-01-04T08:00:00Z");
        metrics.putArray("requests");
        metrics.putArray("admitted");
        metrics.withArray(property).add(entry);
        return metrics;
    }
}
