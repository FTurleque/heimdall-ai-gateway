package io.heimdall.gateway;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertThrows;

import com.fasterxml.jackson.databind.ObjectMapper;
import io.heimdall.gateway.ollama.OllamaEmbeddings;
import java.net.URI;
import java.util.Set;
import org.junit.jupiter.api.Test;

/** Destination policy of the vector adapter at start-up. */
class EmbeddingEnginePolicyTest {

    private static OllamaEmbeddings adapter(String url, String model, String... allowedHosts) {
        return new OllamaEmbeddings(new OllamaEmbeddings.Settings(URI.create(url), Set.of(allowedHosts), model), new ObjectMapper());
    }

    @Test
    void acceptsLoopbackAndTheHostsTheOperatorNames() {
        assertDoesNotThrow(() -> adapter("http://127.0.0.1:11434", "embed:latest"));
        assertDoesNotThrow(() -> adapter("http://localhost:11434", "embed:latest"));
        assertDoesNotThrow(() -> adapter("http://ollama:11434", "embed:latest", "ollama"));
    }

    @Test
    void refusesToStartTowardsAnotherDestinationOrACloudModel() {
        for (String url : new String[] {"http://ollama:11434", "http://192.168.1.10:11434", "https://api.example.invalid",
                "http://user@127.0.0.1", "ftp://127.0.0.1"}) {
            assertThrows(IllegalStateException.class, () -> adapter(url, "embed:latest"), url);
        }
        assertThrows(IllegalStateException.class, () -> adapter("http://127.0.0.1:11434", "embed:cloud"));
    }
}
