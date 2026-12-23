package io.heimdall.gateway;

import static org.junit.jupiter.api.Assertions.assertEquals;

import io.quarkus.test.common.QuarkusTestResource;
import io.quarkus.test.common.http.TestHTTPResource;
import io.quarkus.test.junit.QuarkusTest;
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.net.Socket;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import org.junit.jupiter.api.Timeout;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

/** The gateway answers to the loopback names and to the name of the Docker Desktop host, and to no other. */
@QuarkusTest
@QuarkusTestResource(FakeEngine.class)
@Timeout(30)
class HostValidationTest {

    @TestHTTPResource("/health/live")
    URL liveness;

    @ParameterizedTest
    @CsvSource({
        "127.0.0.1, 200",
        "localhost, 200",
        "host.docker.internal, 200",
        "example.test, 400",
        "host.docker.internal.example.test, 400",
        "192.168.1.4, 400"
    })
    void acceptsOnlyTheDeclaredHostNames(String host, int status) throws IOException {
        assertEquals(status, statusFor(host + ":" + liveness.getPort()));
    }

    /** Raw request: an HTTP client may rewrite the Host header. */
    private int statusFor(String host) throws IOException {
        try (Socket socket = new Socket("127.0.0.1", liveness.getPort())) {
            String request = "GET " + liveness.getPath() + " HTTP/1.1\r\nHost: " + host + "\r\nConnection: close\r\n\r\n";
            socket.getOutputStream().write(request.getBytes(StandardCharsets.US_ASCII));
            BufferedReader reader = new BufferedReader(new InputStreamReader(socket.getInputStream(), StandardCharsets.US_ASCII));
            return Integer.parseInt(reader.readLine().split(" ")[1]);
        }
    }
}
