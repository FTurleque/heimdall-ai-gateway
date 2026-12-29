package io.heimdall.gateway;

import static io.restassured.RestAssured.given;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import io.heimdall.gateway.application.Admitter;
import io.heimdall.gateway.application.EmbedUseCase;
import io.heimdall.gateway.application.GenerateUseCase;
import io.heimdall.gateway.application.SummarizeUseCase;
import io.heimdall.gateway.domain.ClientPolicy;
import io.heimdall.gateway.domain.EmbeddingPort;
import io.heimdall.gateway.domain.GenerationPort;
import io.heimdall.gateway.domain.GenerationRoutes;
import io.heimdall.gateway.domain.InferencePort;
import io.heimdall.gateway.domain.VectorPolicy;
import io.quarkus.test.common.QuarkusTestResource;
import io.quarkus.test.junit.QuarkusTest;
import io.quarkus.test.junit.QuarkusTestProfile;
import io.quarkus.test.junit.TestProfile;
import io.restassured.response.Response;
import jakarta.enterprise.inject.Alternative;
import jakarta.enterprise.inject.Produces;
import jakarta.inject.Singleton;
import java.io.IOException;
import java.lang.reflect.Proxy;
import java.util.Optional;
import java.util.Set;
import java.util.TreeSet;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.Timeout;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

/** Answer to an error no code of the contract describes: the server writes it, not the gateway. */
@QuarkusTest
@QuarkusTestResource(FakeEngine.class)
@TestProfile(UnexpectedErrorContractTest.BrokenEngine.class)
@Timeout(30)
class UnexpectedErrorContractTest {

    private static final String UNEXPECTED = "#/components/responses/Unexpected";

    private static final String FAULT = "Fault injected by the test";

    /** Runs the service with {@link BrokenUseCases} in place of its own use cases. */
    public static class BrokenEngine implements QuarkusTestProfile {

        @Override
        public Set<Class<?>> getEnabledAlternatives() {
            return Set.of(BrokenUseCases.class);
        }
    }

    /** The use cases of the service, on an engine whose every call throws an exception the gateway does not expect. */
    @Alternative
    @Singleton
    public static class BrokenUseCases {

        @Produces
        @Singleton
        SummarizeUseCase summarize(ClientPolicy clients, Admitter admitter) {
            return new SummarizeUseCase(clients, admitter, broken(InferencePort.class));
        }

        @Produces
        @Singleton
        EmbedUseCase embed(ClientPolicy clients, Admitter admitter) {
            VectorPolicy policy = VectorPolicy.base("vecteurs", "0.32.0", Set.of());
            return new EmbedUseCase(clients, admitter, Optional.of(new EmbedUseCase.Engine(policy, broken(EmbeddingPort.class))));
        }

        @Produces
        @Singleton
        GenerateUseCase generate(ClientPolicy clients, GenerationRoutes routes, Admitter admitter) {
            return new GenerateUseCase(clients, routes, admitter, broken(GenerationPort.class));
        }

        private static <T> T broken(Class<T> port) {
            return port.cast(Proxy.newProxyInstance(port.getClassLoader(), new Class<?>[] {port}, (proxy, method, arguments) -> {
                throw new IllegalStateException(FAULT);
            }));
        }
    }

    @Test
    void everyOperationDeclaresIt() throws IOException {
        JsonNode paths = PublishedAnswersContractTest.contract().path("paths");
        for (String operation : Set.of("/~1v1~1summaries/post", "/~1v1~1vectors/post", "/~1v1~1generations/post", "/~1v1~1metrics/get")) {
            assertEquals(UNEXPECTED, paths.at(operation + "/responses/500/$ref").asText(), operation);
        }
    }

    @ParameterizedTest
    @CsvSource(delimiter = '|', value = {
        "/v1/summaries|test-token-argos-test-token-argos|application/json|" + PublishedAnswersContractTest.SUMMARY,
        "/v1/vectors|test-token-minos-test-token-minos|application/json|" + PublishedAnswersContractTest.VECTORS,
        "/v1/generations|test-token-atlas-test-token-atlas|application/json|" + PublishedAnswersContractTest.GENERATION,
        "/v1/generations|test-token-borealis-test-token-borealis|text/event-stream|" + PublishedAnswersContractTest.GENERATION
    })
    void itsBodyIsTheOneTheContractDeclares(String path, String token, String accept, String body) throws IOException {
        Response response = PublishedAnswersContractTest.post(path, token, body, accept);
        assertEquals(500, response.statusCode(), response.asString());
        assertTrue(response.contentType().startsWith("application/json"), response.contentType());
        assertFalse(response.headers().hasHeaderWithName("Server-Timing"));
        JsonNode answer = new ObjectMapper().readTree(response.asString());
        JsonNode schema = PublishedAnswersContractTest.contract().at("/components/schemas/UnexpectedFailure");
        assertEquals(names(schema.path("properties")), names(answer), response.asString());
        answer.forEach(value -> assertTrue(value.isTextual(), response.asString()));
        // In a test, the server adds the exception and its trace; served normally, it stops at the identifier.
        assertTrue(answer.path("details").asText().startsWith("Error id "), response.asString());
        assertTrue(answer.path("stack").asText().contains(FAULT), response.asString());
    }

    @ParameterizedTest
    @CsvSource(delimiter = '|', value = {
        "client/1|*/*|application/json",
        "client/1|text/html, application/json;q=0.5|text/html",
        "client/1|application/xhtml+xml, application/json;q=0.5|text/html",
        "client/1|application/xml, application/json;q=0.5|text/html",
        "client/1|text/xml, application/json;q=0.5|text/html",
        "client/1|text/plain, application/json;q=0.5|text/plain",
        "curl/8|*/*|text/plain",
        "Wget/1|*/*|text/plain",
        "curl/8|application/json|application/json",
        "Wget/1|application/json|application/json"
    })
    void itsFormatFollowsTheRequestAsTheContractTells(String agent, String accept, String format) {
        Response response = given().auth().oauth2("test-token-argos-test-token-argos").contentType("application/json")
                .header("User-Agent", agent).accept(accept).body(PublishedAnswersContractTest.SUMMARY).post("/v1/summaries");
        assertEquals(500, response.statusCode(), response.asString());
        assertTrue(response.contentType().startsWith(format), response.contentType());
    }

    private static Set<String> names(JsonNode object) {
        Set<String> names = new TreeSet<>();
        object.fieldNames().forEachRemaining(names::add);
        return names;
    }
}
