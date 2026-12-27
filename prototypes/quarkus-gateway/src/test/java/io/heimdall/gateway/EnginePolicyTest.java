package io.heimdall.gateway;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.fasterxml.jackson.databind.ObjectMapper;
import io.heimdall.gateway.application.ModelKeeper;
import io.heimdall.gateway.domain.AdmissionGate;
import io.heimdall.gateway.domain.Answer;
import io.heimdall.gateway.domain.GatewayFailure;
import io.heimdall.gateway.domain.InferencePort;
import io.heimdall.gateway.domain.ModelLoad;
import io.heimdall.gateway.domain.ModelLoading;
import io.heimdall.gateway.domain.ModelProfile;
import io.heimdall.gateway.domain.OutputSchema;
import io.heimdall.gateway.ollama.OllamaAdapter;
import java.net.URI;
import java.time.Duration;
import java.util.Optional;
import java.util.Set;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicReference;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.Timeout;

/** Destination policy at start-up, and the loading of the model. */
@Timeout(10)
class EnginePolicyTest {

    private static OllamaAdapter adapter(String url, String model, String template, String... allowedHosts) {
        return new OllamaAdapter(new OllamaAdapter.Settings(URI.create(url), Set.of(allowedHosts), ModelProfile.base(model, 8192, 400),
                Optional.of("instruction"), template, 42, Duration.ofMinutes(5)), new ObjectMapper(), TestProfiles.NO_COUNTS);
    }

    @Test
    void acceptsLoopbackAndTheHostsTheOperatorNames() {
        for (String url : new String[] {"http://127.0.0.1:11434", "http://localhost:11434", "http://[::1]:11434",
                "http://127.1.2.3"}) {
            assertDoesNotThrow(() -> adapter(url, "local:7b", "{text}"), url);
        }
        assertDoesNotThrow(() -> adapter("http://ollama:11434", "local:7b", "{text}", "ollama"));
    }

    @Test
    void refusesToStartTowardsAnotherDestination() {
        for (String url : new String[] {"http://ollama:11434", "http://192.168.1.10:11434", "https://api.example.invalid",
                "http://127.0.0.1.example.invalid", "ftp://127.0.0.1", "http://user@127.0.0.1", "http://127.0.0.1?a=b",
                "http://127.0.0.1#a", "//127.0.0.1:11434"}) {
            assertThrows(IllegalStateException.class, () -> adapter(url, "local:7b", "{text}", "autre"), url);
        }
        for (String model : new String[] {"gpt-oss:120b-cloud", "kimi:cloud", "Kimi:CLOUD"}) {
            assertThrows(IllegalStateException.class, () -> adapter("http://127.0.0.1:11434", model, "{text}"), model);
        }
    }

    @Test
    void refusesATemplateThatDoesNotHoldTheTextOnce() {
        for (String template : new String[] {"sans texte", "{text} puis {text}"}) {
            assertThrows(IllegalStateException.class, () -> adapter("http://127.0.0.1:11434", "local:7b", template), template);
        }
    }

    @Test
    void anUnreachableEngineIsNeitherReadyNorLoaded() {
        OllamaAdapter adapter = adapter("http://127.0.0.1:1", "local:7b", "{text}");
        assertFalse(adapter.reachable(Duration.ofSeconds(1)));
        assertFalse(adapter.ready(Duration.ofSeconds(1)));
        assertThrows(GatewayFailure.class, () -> adapter.modelLoad().run(Duration.ofSeconds(3)));
        assertThrows(GatewayFailure.class, () -> adapter.summarize("a", null, Duration.ofSeconds(3), TestLoads.NONE));
    }

    @Test
    void theKeeperRetriesUntilTheModelLoadsThenStops() throws InterruptedException {
        AtomicInteger loads = new AtomicInteger();
        AtomicReference<Thread> worker = new AtomicReference<>();
        CountDownLatch recovered = new CountDownLatch(3);
        InferencePort engine = new InferencePort() {
            @Override
            public Answer summarize(String text, OutputSchema schema, Duration remaining, ModelLoading loading) {
                return new Answer.Text("warm-up");
            }

            @Override
            public boolean reachable(Duration remaining) {
                return true;
            }

            @Override
            public boolean ready(Duration remaining) {
                return false;
            }

            @Override
            public ModelLoad modelLoad() {
                return TestLoads.running(() -> {
                    worker.set(Thread.currentThread());
                    recovered.countDown();
                    if (loads.incrementAndGet() < 3) {
                        throw new GatewayFailure(GatewayFailure.Code.UNAVAILABLE);
                    }
                });
            }
        };
        try (ModelKeeper keeper = new ModelKeeper(engine, new AdmissionGate(1), Duration.ofMillis(5), Duration.ofSeconds(1), () -> false)) {
            keeper.start();
            assertTrue(recovered.await(5, TimeUnit.SECONDS));
        }
        assertFalse(worker.get().isAlive(), "close() returned before the keeper ended");
    }
}
