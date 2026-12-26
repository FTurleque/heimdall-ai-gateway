package io.heimdall.client;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ArrayNode;
import com.fasterxml.jackson.databind.node.JsonNodeFactory;
import com.fasterxml.jackson.databind.node.ObjectNode;
import java.net.URI;
import java.net.http.HttpRequest;
import java.time.Duration;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;
import java.util.function.Consumer;
import java.util.regex.Pattern;

/**
 * Calls the HEIMDALL gateway on behalf of one application.
 *
 * <p>Each call sends one request and never repeats it. It returns a complete result, or throws a {@link HeimdallException}
 * whose kind tells what became of the request. A caller that is interrupted gets an {@link InterruptedException}, and the
 * connection closes, which makes the gateway stop the work. The client keeps no connection, holds nothing to close, and may
 * be shared between threads; a replaced token takes a new client.
 */
public final class HeimdallClient {

    private static final String SUMMARIES = "/v1/summaries";
    private static final String VECTORS = "/v1/vectors";
    private static final String GENERATIONS = "/v1/generations";
    private static final String METRICS = "/v1/metrics";
    private static final String READY = "/health/ready";
    private static final String JSON = "application/json";
    private static final String EVENTS = "text/event-stream";
    private static final int OK = 200;
    private static final int UNAVAILABLE = 503;
    /** Longest reading of the operation states by the gateway, set by the contract. */
    private static final Duration STATES_DEADLINE = Duration.ofSeconds(3);

    private final URI address;
    private final String authorization;
    private final Duration deadline;
    private final Map<String, Duration> usageDeadlines;
    private final Duration margin;
    private final Duration connectTimeout;
    private final int maxAnswerBytes;
    private final ObjectMapper json = new ObjectMapper();

    private HeimdallClient(Builder settings) {
        this.address = GatewayAddress.checked(settings.address, settings.allowedHosts);
        this.authorization = "Bearer " + settings.token;
        this.deadline = settings.deadline;
        this.usageDeadlines = Map.copyOf(settings.usageDeadlines);
        this.margin = settings.margin;
        this.connectTimeout = settings.connectTimeout;
        this.maxAnswerBytes = settings.maxAnswerBytes;
    }

    /**
     * Starts the settings of a client.
     *
     * @param token token the operator gave to the application, without {@code Bearer}
     * @throws IllegalArgumentException for a token that a header cannot carry; the message leaves it out
     */
    public static Builder builder(String token) {
        return new Builder(token);
    }

    /** Summary in text. */
    public TextAnswer summarize(String text) throws InterruptedException {
        return text(SUMMARIES, summaryBody(text), deadline, "summary");
    }

    /**
     * Summary as an object.
     *
     * @param responseSchema JSON schema of the object, within the subset of the contract
     */
    public StructuredAnswer summarize(String text, JsonNode responseSchema) throws InterruptedException {
        return structured(SUMMARIES, summaryBody(text), responseSchema, deadline);
    }

    /**
     * Vectors of a batch of texts.
     *
     * @param expected space of the index they are meant for, or {@link ExpectedSpace#firstReading()}
     * @throws SpaceMismatch when the gateway answers in another space
     */
    public Vectors embed(List<String> texts, ExpectedSpace expected) throws InterruptedException {
        Objects.requireNonNull(expected, "expected");
        ObjectNode body = JsonNodeFactory.instance.objectNode();
        ArrayNode batch = body.putArray("texts");
        texts.forEach(text -> batch.add(Objects.requireNonNull(text, "text")));
        try (Exchange exchange = post(VECTORS, body, JSON, deadline)) {
            return success(exchange).vectors(exchange.whole(), batch.size(), expected);
        }
    }

    /** Output in text of a generation. */
    public TextAnswer generate(GenerationRequest request) throws InterruptedException {
        return text(GENERATIONS, request.body(), deadlineOf(request), "text");
    }

    /**
     * Output of a generation as an object.
     *
     * @param responseSchema JSON schema of the object, within the subset of the contract
     */
    public StructuredAnswer generate(GenerationRequest request, JsonNode responseSchema) throws InterruptedException {
        return structured(GENERATIONS, request.body(), responseSchema, deadlineOf(request));
    }

    /**
     * Generation whose output comes piece by piece.
     *
     * <p>Fragments may be shown as they come. Only the returned answer is an output: any exception means that the fragments
     * received form none. An exception of {@code onFragment} closes the connection and reaches the caller.
     *
     * @param onFragment receives each fragment in order, on the calling thread; its own time counts in the deadline
     * @return the whole output, once the gateway said that it is complete
     * @throws HeimdallRefusal before the first fragment, or when the final event of the stream is an error
     * @throws UnknownOutcome when the stream ends without a final event
     */
    public TextAnswer stream(GenerationRequest request, Consumer<String> onFragment) throws InterruptedException {
        Objects.requireNonNull(onFragment, "onFragment");
        try (Exchange exchange = post(GENERATIONS, request.body(), EVENTS, deadlineOf(request))) {
            AnswerReader reader = success(exchange);
            if (!exchange.header("Content-Type").orElse("").toLowerCase(Locale.ROOT).startsWith(EVENTS)) {
                throw reader.unexpected();
            }
            StringBuilder output = new StringBuilder();
            EventReader events = new EventReader(exchange::next);
            for (EventReader.Event event = events.next(); event != null; event = events.next()) {
                switch (event.name()) {
                    case "fragment" -> {
                        String fragment = reader.fragment(event.data());
                        output.append(fragment);
                        onFragment.accept(fragment);
                    }
                    case "done" -> {
                        UUID requestId = reader.done(event.data());
                        return new TextAnswer(requestId, output.toString(),
                                AnswerReader.profile(exchange.header(AnswerReader.PROFILE)));
                    }
                    case "error" -> throw reader.failure(event.data());
                    default -> {
                        // An event this contract does not hold says nothing of the output.
                    }
                }
            }
            throw new UnknownOutcome(UnknownOutcome.UNFINISHED);
        }
    }

    /** State of each operation, read without the token and without any inference. */
    public OperationStates readiness() throws InterruptedException {
        try (Exchange exchange = get(request(READY, JSON), STATES_DEADLINE)) {
            // The status speaks of the summary alone: the body is the same for both.
            AnswerReader reader = exchange.status() == UNAVAILABLE ? reader(exchange) : success(exchange);
            return reader.states(exchange.whole());
        }
    }

    /** Usage counters, for a token that holds the {@code metrics} right. */
    public Metrics metrics() throws InterruptedException {
        try (Exchange exchange = get(authorized(METRICS, JSON), deadline)) {
            return success(exchange).metrics(exchange.whole());
        }
    }

    private static ObjectNode summaryBody(String text) {
        return JsonNodeFactory.instance.objectNode().put("text", Objects.requireNonNull(text, "text"));
    }

    private TextAnswer text(String path, ObjectNode body, Duration allowed, String property) throws InterruptedException {
        try (Exchange exchange = post(path, body, JSON, allowed)) {
            return success(exchange).text(exchange.whole(), property, exchange.header(AnswerReader.PROFILE));
        }
    }

    private StructuredAnswer structured(String path, ObjectNode body, JsonNode schema, Duration allowed)
            throws InterruptedException {
        body.set("responseSchema", Objects.requireNonNull(schema, "responseSchema"));
        try (Exchange exchange = post(path, body, JSON, allowed)) {
            return success(exchange).structured(exchange.whole(), exchange.header(AnswerReader.PROFILE));
        }
    }

    /** Reader of an answer that holds a result. Any other status ends here. */
    private AnswerReader success(Exchange exchange) throws InterruptedException {
        AnswerReader reader = reader(exchange);
        if (exchange.status() != OK) {
            throw reader.failure(exchange.whole(), exchange.header(AnswerReader.RETRY_AFTER));
        }
        return reader;
    }

    private AnswerReader reader(Exchange exchange) {
        return new AnswerReader(json, exchange.status());
    }

    private Duration deadlineOf(GenerationRequest request) {
        return usageDeadlines.getOrDefault(request.usage(), deadline);
    }

    private Exchange get(HttpRequest.Builder request, Duration allowed) throws InterruptedException {
        return open(request, "GET", HttpRequest.BodyPublishers.noBody(), allowed);
    }

    private Exchange post(String path, ObjectNode body, String accept, Duration allowed) throws InterruptedException {
        byte[] bytes;
        try {
            bytes = json.writeValueAsBytes(body);
        } catch (JsonProcessingException e) {
            // The cause is left out: its message may quote the request.
            throw new IllegalArgumentException("The response schema holds a value that is not JSON");
        }
        return open(authorized(path, accept).header("Content-Type", JSON), "POST", HttpRequest.BodyPublishers.ofByteArray(bytes),
                allowed);
    }

    /** @param allowed deadline of the gateway, to which the margin adds */
    private Exchange open(HttpRequest.Builder request, String method, HttpRequest.BodyPublisher body, Duration allowed)
            throws InterruptedException {
        return Exchange.open(request, method, body, connectTimeout, allowed.plus(margin), maxAnswerBytes);
    }

    private HttpRequest.Builder request(String path, String accept) {
        return HttpRequest.newBuilder(address.resolve(path)).header("Accept", accept);
    }

    private HttpRequest.Builder authorized(String path, String accept) {
        return request(path, accept).header("Authorization", authorization);
    }

    /**
     * Settings of a client. A deadline is the one the operator set in the gateway: the client waits for it and for the
     * margin, so that it never leaves a request the gateway still serves.
     */
    public static final class Builder {

        /** Characters a header carries without encoding. */
        private static final Pattern TOKEN = Pattern.compile("[\\x21-\\x7E]+");
        private static final Duration LONGEST = Duration.ofDays(1);

        private final String token;
        private final Set<String> allowedHosts = new HashSet<>();
        private final Map<String, Duration> usageDeadlines = new HashMap<>();
        private URI address = GatewayAddress.LOCAL;
        private Duration deadline = Duration.ofSeconds(30);
        private Duration margin = Duration.ofSeconds(10);
        private Duration connectTimeout = Duration.ofSeconds(2);
        /** Holds 32 vectors of 4,096 components written in full. */
        private int maxAnswerBytes = 4 * 1024 * 1024;

        private Builder(String token) {
            if (token == null || !TOKEN.matcher(token).matches()) {
                throw new IllegalArgumentException("The token is empty or holds a space, a line end or a character out of ASCII");
            }
            this.token = token;
        }

        /** Address of the gateway, {@code http://127.0.0.1:8085} by default. */
        public Builder address(URI address) {
            this.address = Objects.requireNonNull(address, "address");
            return this;
        }

        /**
         * Accepts a gateway out of loopback, by the name of its host. The token and the texts then leave the machine or the
         * container, in clear over {@code http}: name only a host of an internal network.
         */
        public Builder allowHost(String host) {
            allowedHosts.add(host.toLowerCase(Locale.ROOT));
            return this;
        }

        /** Deadline of the gateway for summaries, vectors and any usage without its own; 30 s by default. */
        public Builder deadline(Duration deadline) {
            this.deadline = positive(deadline);
            return this;
        }

        /** Deadline of the gateway for one usage of generation. */
        public Builder usageDeadline(String usage, Duration deadline) {
            usageDeadlines.put(Objects.requireNonNull(usage, "usage"), positive(deadline));
            return this;
        }

        /** Time left to the connection and the answer beyond the deadline of the gateway; 10 s by default. */
        public Builder margin(Duration margin) {
            this.margin = positive(margin);
            return this;
        }

        /** Longest wait for a connection; 2 s by default. */
        public Builder connectTimeout(Duration connectTimeout) {
            this.connectTimeout = positive(connectTimeout);
            return this;
        }

        /** Largest answer read, in bytes; 4 MiB by default. */
        public Builder maxAnswerBytes(int maxAnswerBytes) {
            if (maxAnswerBytes < 1) {
                throw new IllegalArgumentException("The largest answer holds at least one byte");
            }
            this.maxAnswerBytes = maxAnswerBytes;
            return this;
        }

        /** @throws IllegalArgumentException for an address that is not plain, or whose host is neither loopback nor allowed */
        public HeimdallClient build() {
            return new HeimdallClient(this);
        }

        private static Duration positive(Duration duration) {
            if (!duration.isPositive() || duration.compareTo(LONGEST) > 0) {
                throw new IllegalArgumentException("A duration is above zero and at most one day");
            }
            return duration;
        }
    }
}
