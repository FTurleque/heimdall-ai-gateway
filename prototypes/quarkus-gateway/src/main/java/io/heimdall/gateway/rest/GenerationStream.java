package io.heimdall.gateway.rest;

import io.heimdall.gateway.application.GenerateUseCase;
import io.heimdall.gateway.application.RequestMetrics;
import io.heimdall.gateway.domain.FragmentSink;
import io.heimdall.gateway.domain.GatewayFailure;
import io.heimdall.gateway.domain.GatewayFailure.Code;
import io.heimdall.gateway.domain.GenerationRequest;
import io.smallrye.mutiny.Multi;
import io.smallrye.mutiny.operators.multi.processors.UnicastProcessor;
import io.vertx.ext.web.RoutingContext;
import jakarta.ws.rs.core.MediaType;
import jakarta.ws.rs.sse.OutboundSseEvent;
import jakarta.ws.rs.sse.Sse;
import java.time.Duration;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ExecutionException;
import java.util.function.Supplier;

/**
 * One generation sent as events. It runs on its own thread, which holds the admission slot until the output ends; the
 * request thread leaves with the events once the first fragment came, or with the refusal that preceded it.
 *
 * <p>A client that leaves stops the generation through the end of its request, as for a whole answer. The cancellation
 * of the events is no signal of a departure: with the handlers of the end of the request in place, it does not come.
 *
 * <p>Events: {@value #FRAGMENT} with a {@code text}, then one of {@value #DONE} with the {@code requestId}, or
 * {@value #ERROR} with the {@code requestId} and a {@code code}. Logs outcomes, counters and durations, never a fragment.
 */
final class GenerationStream implements FragmentSink {

    static final String FRAGMENT = "fragment";
    static final String DONE = "done";
    static final String ERROR = "error";

    private final GenerateUseCase useCase;
    private final RequestIntake.Accepted request;
    private final GenerationRequest input;
    private final RoutingContext routing;
    private final Sse sse;
    private final RequestIntake intake;
    private final Supplier<String> details;
    private final UnicastProcessor<OutboundSseEvent> events = UnicastProcessor.create();
    /** Completed by the first fragment, failed by what ends the generation before it. */
    private final CompletableFuture<Void> opened = new CompletableFuture<>();
    private final Thread worker = Thread.ofVirtual().name("generation-stream").unstarted(this::run);
    /** Written by the worker only. */
    private int fragments;
    private long firstFragmentAtNanos;

    /**
     * @param intake writes the line and the measure of the stream once it ends
     * @param details identifiers of the request written in its log line, read once it ends
     */
    GenerationStream(GenerateUseCase useCase, RequestIntake.Accepted request, GenerationRequest input, RoutingContext routing, Sse sse,
            RequestIntake intake, Supplier<String> details) {
        this.useCase = useCase;
        this.request = request;
        this.input = input;
        this.routing = routing;
        this.sse = sse;
        this.intake = intake;
        this.details = details;
    }

    /**
     * Starts the generation and waits for its first fragment.
     *
     * @return the events; the generation stops and frees its slot when the client leaves
     * @throws GatewayFailure when the generation is refused or fails before any fragment
     * @throws IllegalStateException when the generation ends before any fragment without an outcome
     * @throws InterruptedException when the client leaves before any fragment; the generation is stopped
     */
    Multi<OutboundSseEvent> open() throws InterruptedException {
        Cancellation.watch(routing, worker);
        worker.start();
        try {
            opened.get();
        } catch (InterruptedException left) {
            worker.interrupt();
            if (opened.completeExceptionally(left) || opened.isCompletedExceptionally()) {
                throw left;
            }
            // The first fragment came as the client left: the worker ends the stream and logs it.
        } catch (ExecutionException ended) {
            throw refusal(ended.getCause());
        }
        return events;
    }

    @Override
    public void accept(String fragment) {
        if (fragments == 0) {
            firstFragmentAtNanos = System.nanoTime();
        }
        fragments++;
        events.onNext(event(FRAGMENT, Map.of("text", fragment)));
        opened.complete(null);
    }

    private void run() {
        try {
            GenerateUseCase.Streamed streamed = useCase.stream(request.client(), input, request.receivedAtNanos(), this);
            // Otherwise the client left before the first fragment and the request thread already gave the outcome.
            if (!opened.isCompletedExceptionally()) {
                intake.ended(request.recognised(), details.get(), RequestMetrics.OK, RequestIntake.durations(streamed.queued(),
                        streamed.engine()) + " first_fragment_ms=" + sinceReception(firstFragmentAtNanos) + " fragments=" + fragments);
                end(DONE, null);
            }
        } catch (GatewayFailure failure) {
            if (handedOver(failure)) {
                interrupted(failure.code().name());
                end(ERROR, failure.code());
            }
        } catch (InterruptedException cancelled) {
            if (handedOver(cancelled)) {
                interrupted(RequestMetrics.CANCELLED);
                events.onComplete();
            }
        } catch (RuntimeException unexpected) {
            if (handedOver(unexpected)) {
                // The class only: the message of an exception may hold content.
                intake.log().errorf("generation stream failed: %s", unexpected.getClass().getName());
                interrupted(Code.UNAVAILABLE.name());
                end(ERROR, Code.UNAVAILABLE);
            }
        } finally {
            // Both are ignored once the generation gave its outcome. Otherwise the request thread stops waiting, and
            // an open stream closes without a final event: its client reads the output as incomplete.
            opened.completeExceptionally(new IllegalStateException("The generation ended without an outcome"));
            events.onComplete();
        }
    }

    /**
     * Tells whether the client holds the events. Otherwise the request thread answers: it reports the given end, unless
     * it already left with its own.
     */
    private boolean handedOver(Throwable end) {
        return !opened.completeExceptionally(end) && !opened.isCompletedExceptionally();
    }

    private void end(String name, Code code) {
        Map<String, Object> data = new LinkedHashMap<>();
        data.put("requestId", request.id());
        if (code != null) {
            data.put("code", code);
        }
        events.onNext(event(name, data));
        events.onComplete();
    }

    private void interrupted(String outcome) {
        intake.ended(request.recognised(), details.get(), outcome, "first_fragment_ms=" + sinceReception(firstFragmentAtNanos)
                + " total_ms=" + sinceReception(System.nanoTime()) + " fragments=" + fragments);
    }

    private long sinceReception(long nanos) {
        return Duration.ofNanos(nanos - request.receivedAtNanos()).toMillis();
    }

    private OutboundSseEvent event(String name, Map<String, Object> data) {
        return sse.newEventBuilder().name(name).mediaType(MediaType.APPLICATION_JSON_TYPE).data(Map.class, data).build();
    }

    private static RuntimeException refusal(Throwable end) throws InterruptedException {
        if (end instanceof InterruptedException) {
            throw new InterruptedException();
        }
        return end instanceof RuntimeException failure ? failure : new IllegalStateException(end);
    }
}
