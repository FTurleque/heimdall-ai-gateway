package io.heimdall.client;

import java.io.BufferedInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.InetAddress;
import java.net.ServerSocket;
import java.net.Socket;
import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.util.ArrayDeque;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Queue;
import java.util.concurrent.ConcurrentLinkedQueue;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.CountDownLatch;

/**
 * Gateway that serves prepared answers over raw connections, which it can break at any byte. It keeps every request it
 * received, on whatever connection. A request without a prepared answer closes its connection.
 */
final class TrialGateway implements AutoCloseable {

    /** What the gateway does with one request. The connection stays open for another one when it returns true. */
    @FunctionalInterface
    interface Answer {
        boolean write(OutputStream out) throws IOException, InterruptedException;
    }

    /** Header names in lower case. */
    record Received(String method, String path, Map<String, String> headers, String body) {
    }

    /** Closes the connection without a byte. */
    static final Answer DROP = out -> false;

    private final ServerSocket server;
    private final Queue<Answer> answers = new ConcurrentLinkedQueue<>();
    private final List<Received> requests = new CopyOnWriteArrayList<>();
    private final List<Socket> connections = new CopyOnWriteArrayList<>();
    private final CountDownLatch left = new CountDownLatch(1);
    private final CountDownLatch arrived = new CountDownLatch(1);

    TrialGateway() throws IOException {
        server = new ServerSocket(0, 50, InetAddress.getLoopbackAddress());
        Thread.ofVirtual().start(this::accept);
    }

    URI address() {
        return URI.create("http://127.0.0.1:" + server.getLocalPort());
    }

    HeimdallClient.Builder client() {
        return HeimdallClient.builder("jeton-fictif-essai-jeton-fictif-essai").address(address());
    }

    TrialGateway then(Answer answer) {
        answers.add(answer);
        return this;
    }

    List<Received> requests() {
        return List.copyOf(requests);
    }

    /** Waits for the first request, without a limit of its own: the test has one. */
    void awaitRequest() throws InterruptedException {
        arrived.await();
    }

    /** Waits until a client closed the connection of an answer that {@link #silence} holds. */
    void awaitDeparture() throws InterruptedException {
        left.await();
    }

    /** Writes the given start of an answer, then nothing until the client leaves. */
    Answer silence(String start) {
        return out -> {
            out.write(start.getBytes(StandardCharsets.UTF_8));
            out.flush();
            Socket connection = connections.getLast();
            try {
                while (connection.getInputStream().read() >= 0) {
                    // The client has nothing more to say.
                }
            } catch (IOException reset) {
                // A reset is a departure too.
            }
            left.countDown();
            return false;
        };
    }

    static Answer json(int status, String body, String... headers) {
        return whole(status, "application/json", body, headers);
    }

    /** Complete answer that keeps the connection open, as the gateway does. */
    static Answer whole(int status, String type, String body, String... headers) {
        byte[] bytes = body.getBytes(StandardCharsets.UTF_8);
        return out -> {
            out.write((head(status, type, headers) + "Content-Length: " + bytes.length + "\r\n\r\n").getBytes(StandardCharsets.UTF_8));
            out.write(bytes);
            out.flush();
            return true;
        };
    }

    /** Exact bytes, then a closed connection. */
    static Answer raw(String text) {
        return out -> {
            out.write(text.getBytes(StandardCharsets.UTF_8));
            out.flush();
            return false;
        };
    }

    /** Events in one chunk each, then the regular end of the answer. */
    static Answer events(String... chunks) {
        return out -> {
            out.write(chunked(chunks).getBytes(StandardCharsets.UTF_8));
            out.write("0\r\n\r\n".getBytes(StandardCharsets.UTF_8));
            out.flush();
            return true;
        };
    }

    /** Start of a stream, whose end is left out. */
    static String chunked(String... chunks) {
        StringBuilder text = new StringBuilder(head(200, "text/event-stream;charset=UTF-8")).append("Transfer-Encoding: chunked\r\n\r\n");
        for (String chunk : chunks) {
            text.append(Integer.toHexString(chunk.getBytes(StandardCharsets.UTF_8).length)).append("\r\n").append(chunk).append("\r\n");
        }
        return text.toString();
    }

    static String head(int status, String type, String... headers) {
        StringBuilder head = new StringBuilder("HTTP/1.1 " + status + " Essai\r\nContent-Type: " + type + "\r\n");
        for (String header : headers) {
            head.append(header).append("\r\n");
        }
        return head.toString();
    }

    /** Refuses any further connection, and keeps those that are open. */
    void stopListening() throws IOException {
        server.close();
    }

    @Override
    public void close() throws IOException {
        server.close();
        for (Socket connection : connections) {
            connection.close();
        }
    }

    private void accept() {
        while (!server.isClosed()) {
            try {
                Socket connection = server.accept();
                connection.setTcpNoDelay(true);
                connections.add(connection);
                Thread.ofVirtual().start(() -> serve(connection));
            } catch (IOException closed) {
                // The loop ends with the server.
            }
        }
    }

    private void serve(Socket connection) {
        try (connection) {
            InputStream in = new BufferedInputStream(connection.getInputStream());
            boolean open = true;
            while (open) {
                Received request = read(in);
                if (request == null) {
                    return;
                }
                requests.add(request);
                arrived.countDown();
                Answer answer = answers.poll();
                open = answer != null && answer.write(connection.getOutputStream());
            }
        } catch (IOException left) {
            // The client closed the connection, or the test ended.
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
    }

    private static Received read(InputStream in) throws IOException {
        Queue<String> lines = new ArrayDeque<>();
        for (String line = line(in); line != null && !line.isEmpty(); line = line(in)) {
            lines.add(line);
        }
        if (lines.isEmpty()) {
            return null;
        }
        String[] start = lines.remove().split(" ");
        Map<String, String> headers = new LinkedHashMap<>();
        lines.forEach(line -> headers.put(line.substring(0, line.indexOf(':')).toLowerCase(Locale.ROOT),
                line.substring(line.indexOf(':') + 1).trim()));
        byte[] body = in.readNBytes(Integer.parseInt(headers.getOrDefault("content-length", "0")));
        return new Received(start[0], start[1], headers, new String(body, StandardCharsets.UTF_8));
    }

    private static String line(InputStream in) throws IOException {
        StringBuilder line = new StringBuilder();
        for (int read = in.read(); read >= 0; read = in.read()) {
            if (read == '\n') {
                return line.toString().stripTrailing();
            }
            line.append((char) read);
        }
        return null;
    }
}
