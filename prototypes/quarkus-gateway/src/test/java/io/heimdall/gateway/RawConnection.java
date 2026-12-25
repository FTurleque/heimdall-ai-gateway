package io.heimdall.gateway;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.net.Socket;
import java.net.SocketException;
import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.function.IntSupplier;

/** Connection whose bytes a test writes itself: an HTTP client would send a whole and well-formed request. */
final class RawConnection implements AutoCloseable {

    private final Socket socket;
    private final String host;

    RawConnection(URI server) throws IOException {
        this.socket = new Socket(server.getHost(), server.getPort());
        this.host = server.getHost() + ":" + server.getPort();
    }

    /**
     * Sends a request and closes its connection once the engine works for it: the client leaves during the inference,
     * however long the server takes to start it. The time limit of the test bounds the wait.
     *
     * @param engineCalls calls the engine received
     */
    static void leaveDuringInference(URI server, String path, String token, String body, IntSupplier engineCalls)
            throws IOException, InterruptedException {
        int before = engineCalls.getAsInt();
        try (RawConnection client = new RawConnection(server)) {
            client.head(path, token, String.valueOf(body.getBytes(StandardCharsets.UTF_8).length)).write(body);
            while (engineCalls.getAsInt() == before) {
                Thread.sleep(5);
            }
        }
    }

    /** Sends the head of a POST that announces {@code contentLength}; {@code token} may be null. */
    RawConnection head(String path, String token, String contentLength) throws IOException {
        String authorization = token == null ? "" : "Authorization: Bearer " + token + "\r\n";
        return write("POST " + path + " HTTP/1.1\r\nHost: " + host + "\r\nContent-Type: application/json\r\n" + authorization
                + "Content-Length: " + contentLength + "\r\n\r\n");
    }

    RawConnection write(String content) throws IOException {
        socket.getOutputStream().write(content.getBytes(StandardCharsets.UTF_8));
        socket.getOutputStream().flush();
        return this;
    }

    /** Sends {@code chunk} until the server closes the connection or {@code atMost} bytes are gone; returns the bytes sent. */
    long flood(byte[] chunk, long atMost) {
        long sent = 0;
        try {
            while (sent < atMost) {
                socket.getOutputStream().write(chunk);
                sent += chunk.length;
            }
        } catch (IOException closed) {
            // The caller compares the bytes sent with its own bound.
        }
        return sent;
    }

    /**
     * Everything the server sends until it closes the connection.
     *
     * @throws java.net.SocketTimeoutException when the server sends nothing and keeps the connection open for {@code patience}
     */
    String readUntilClosed(Duration patience) throws IOException {
        socket.setSoTimeout((int) patience.toMillis());
        ByteArrayOutputStream received = new ByteArrayOutputStream();
        try {
            for (int next = socket.getInputStream().read(); next >= 0; next = socket.getInputStream().read()) {
                received.write(next);
            }
        } catch (SocketException reset) {
            // A reset closes the connection as well.
        }
        return received.toString(StandardCharsets.UTF_8);
    }

    /** First answer of the server, up to {@code end}. */
    String readUntil(String end, Duration patience) throws IOException {
        socket.setSoTimeout((int) patience.toMillis());
        ByteArrayOutputStream received = new ByteArrayOutputStream();
        int next = socket.getInputStream().read();
        while (next >= 0) {
            received.write(next);
            if (received.toString(StandardCharsets.UTF_8).endsWith(end)) {
                break;
            }
            next = socket.getInputStream().read();
        }
        return received.toString(StandardCharsets.UTF_8);
    }

    @Override
    public void close() throws IOException {
        socket.close();
    }
}
