// SPDX-License-Identifier: MIT OR LGPL-2.1-or-later OR GPL-2.0-or-later
package earth.exponential.client;

import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.io.UncheckedIOException;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * A mock of the content API on the JDK's own HTTP server (module jdk.httpserver): no test dependency besides
 * JUnit. Each answer is registered for a path and query; every request is recorded.
 */
final class MockServer implements AutoCloseable {

    /** A recorded request. */
    static final class Recorded {
        final String method;
        final String pathAndQuery;
        final Map<String, String> headers;
        final String body;

        Recorded(String method, String pathAndQuery, Map<String, String> headers, String body) {
            this.method = method;
            this.pathAndQuery = pathAndQuery;
            this.headers = headers;
            this.body = body;
        }

        String header(String name) {
            for (Map.Entry<String, String> e : headers.entrySet()) {
                if (e.getKey().equalsIgnoreCase(name)) {
                    return e.getValue();
                }
            }
            return null;
        }
    }

    private static final class Answer {
        final int status;
        final String contentType;
        final byte[] body;
        final Map<String, String> headers;

        Answer(int status, String contentType, byte[] body, Map<String, String> headers) {
            this.status = status;
            this.contentType = contentType;
            this.body = body;
            this.headers = headers;
        }
    }

    private final HttpServer server;
    private final Map<String, Answer> answers = Collections.synchronizedMap(new LinkedHashMap<>());
    final List<Recorded> requests = Collections.synchronizedList(new ArrayList<>());

    MockServer() throws IOException {
        server = HttpServer.create(new InetSocketAddress(InetAddress.getLoopbackAddress(), 0), 0);
        server.createContext("/", this::handle);
        server.start();
    }

    /** The API root of the mock. */
    String baseUrl() {
        return "http://127.0.0.1:" + server.getAddress().getPort() + "/api/content/v1";
    }

    MockServer answer(String pathAndQuery, int status, String contentType, String body, Map<String, String> headers) {
        answers.put(pathAndQuery, new Answer(status, contentType,
                body == null ? new byte[0] : body.getBytes(StandardCharsets.UTF_8), headers));
        return this;
    }

    MockServer json(String pathAndQuery, String fixture, Map<String, String> headers) {
        return answer(pathAndQuery, 200, "application/json", fixture(fixture), headers);
    }

    MockServer json(String pathAndQuery, String fixture) {
        return json(pathAndQuery, fixture, Map.of());
    }

    static String fixture(String name) {
        try (InputStream in = MockServer.class.getResourceAsStream("/fixtures/" + name)) {
            if (in == null) {
                throw new IllegalArgumentException("no fixture " + name);
            }
            return new String(in.readAllBytes(), StandardCharsets.UTF_8);
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    private void handle(HttpExchange exchange) throws IOException {
        String uri = exchange.getRequestURI().getRawPath();
        String query = exchange.getRequestURI().getRawQuery();
        String key = uri.replaceFirst("^/api/content/v1", "") + (query == null ? "" : "?" + query);
        Map<String, String> headers = new LinkedHashMap<>();
        exchange.getRequestHeaders().forEach((k, v) -> headers.put(k, String.join(",", v)));
        String body;
        try (InputStream in = exchange.getRequestBody()) {
            body = new String(in.readAllBytes(), StandardCharsets.UTF_8);
        }
        requests.add(new Recorded(exchange.getRequestMethod(), key, headers, body));
        Answer answer = answers.get(key);
        if (answer == null) {
            answer = new Answer(404, "application/problem+json", ("{\"type\":\"about:blank\",\"title\":\"Not found\","
                    + "\"status\":404,\"code\":\"not_found\",\"detail\":\"no mock for " + key + "\"}")
                    .getBytes(StandardCharsets.UTF_8), Map.of());
        }
        if (answer.contentType != null) {
            exchange.getResponseHeaders().set("Content-Type", answer.contentType);
        }
        answer.headers.forEach((k, v) -> exchange.getResponseHeaders().set(k, v));
        boolean empty = answer.body.length == 0 || answer.status == 304;
        exchange.sendResponseHeaders(answer.status, empty ? -1 : answer.body.length);
        if (!empty) {
            try (OutputStream out = exchange.getResponseBody()) {
                out.write(answer.body);
            }
        }
        exchange.close();
    }

    @Override
    public void close() {
        server.stop(0);
    }
}
