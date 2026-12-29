package io.heimdall.gateway.ollama;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.sun.net.httpserver.HttpServer;
import io.heimdall.gateway.TestProfiles;
import io.heimdall.gateway.domain.GatewayFailure;
import io.heimdall.gateway.domain.GatewayFailure.Code;
import io.heimdall.gateway.domain.ModelProfile;
import io.heimdall.gateway.domain.SummaryPrompt;
import java.io.IOException;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.Optional;
import java.util.Set;
import java.util.concurrent.atomic.AtomicReference;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.Timeout;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

/** Names under which the engine lists a model: a model named without a tag is listed under the default one. */
@Timeout(10)
class EngineModelsTest {

    private static final Duration ENOUGH = Duration.ofSeconds(5);

    private HttpServer server;
    /** Name of the only model the engine lists, in its store and in its memory. */
    private final AtomicReference<String> listed = new AtomicReference<>();

    @BeforeEach
    void start() throws IOException {
        server = HttpServer.create(new InetSocketAddress(InetAddress.getLoopbackAddress(), 0), 0);
        server.createContext("/", exchange -> {
            String body = switch (exchange.getRequestURI().getPath()) {
                case "/api/status" -> "{\"cloud\":{\"disabled\":true}}";
                case "/api/version" -> "{\"version\":\"0.32.0\"}";
                case "/api/show" -> "{}";
                default -> "{\"models\":[{\"name\":\"" + listed.get() + "\",\"digest\":\"" + TestProfiles.DIGEST + "\"}]}";
            };
            byte[] bytes = body.getBytes(StandardCharsets.UTF_8);
            exchange.sendResponseHeaders(200, bytes.length);
            exchange.getResponseBody().write(bytes);
            exchange.close();
        });
        server.start();
    }

    @AfterEach
    void stop() {
        server.stop(0);
    }

    @ParameterizedTest
    @CsvSource({
        "modele,modele:latest,true",
        "modele,modele,true",
        "modele:7b,modele:7b,true",
        "registre:5000/equipe/modele,registre:5000/equipe/modele:latest,true",
        "registre:5000/equipe/modele:7b,registre:5000/equipe/modele:7b,true",
        "modele,modele:7b,false",
        "modele,modele-bis:latest,false",
        "modele,mon-modele:latest,false",
        "modele,equipe/modele:latest,false",
        "modele:7b,modele:latest,false",
        "modele:7b,modele:7b:latest,false",
        "registre:5000/equipe/modele,registre:5000/equipe/modele:7b,false",
        "registre:5000/equipe/modele,registre:5001/equipe/modele:latest,false",
        "registre:5000/equipe/modele:7b,registre:5000/equipe/modele:latest,false"})
    void addsTheDefaultTagToANameWithoutOneOnly(String model, String name, boolean expected) {
        assertEquals(expected, EngineModels.names(model, name));
    }

    /** {@code /api/ps} tells whether a request has to load its model. */
    @ParameterizedTest
    @CsvSource({"local:latest,true", "local:7b,false", "local-bis:latest,false"})
    void findsTheModelInMemoryUnderTheDefaultTag(String loaded, boolean expected) throws InterruptedException {
        listed.set(loaded);
        OllamaAdapter adapter = new OllamaAdapter(new OllamaAdapter.Settings(engine(), Set.of(), ModelProfile.base("local", 8_192, 400),
                Optional.of("Consigne synthétique."), new SummaryPrompt("<article>{text}</article>"), 42, ENOUGH), new ObjectMapper(), TestProfiles.NO_COUNTS);
        assertEquals(expected, adapter.modelLoad().done(ENOUGH));
        assertTrue(adapter.ready(ENOUGH), "ready whatever the engine has in memory");
    }

    @Test
    void findsAVectorModelUnderTheDefaultTagOnly() throws InterruptedException {
        OllamaEmbeddings vectors = new OllamaEmbeddings(new OllamaEmbeddings.Settings(engine(), Set.of(), "vecteurs"), new ObjectMapper());
        listed.set("vecteurs:latest");
        assertTrue(vectors.holdsModel(ENOUGH));
        assertTrue(vectors.identity(ENOUGH).toString().contains(TestProfiles.DIGEST));
        for (String other : new String[] {"vecteurs:v2", "vecteurs-bis:latest"}) {
            listed.set(other);
            assertFalse(vectors.holdsModel(ENOUGH), other);
            assertEquals(Code.UNAVAILABLE, assertThrows(GatewayFailure.class, () -> vectors.identity(ENOUGH)).code(), other);
        }
    }

    private URI engine() {
        return URI.create("http://127.0.0.1:" + server.getAddress().getPort());
    }
}
