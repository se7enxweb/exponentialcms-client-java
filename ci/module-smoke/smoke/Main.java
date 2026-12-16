// SPDX-License-Identifier: MIT OR LGPL-2.1-or-later OR GPL-2.0-or-later
package smoke;

import com.sun.net.httpserver.HttpServer;
import earth.exponential.client.ExponentialClient;
import earth.exponential.client.error.NotFoundException;
import earth.exponential.client.model.Content;
import java.io.OutputStream;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.nio.file.Files;
import java.nio.file.Path;

/** Reads a content and a problem through the module path: Jackson must reach the value types of the module. */
public final class Main {

    private Main() {
    }

    public static void main(String[] args) throws Exception {
        byte[] content = Files.readAllBytes(Path.of(args[0], "content.json"));
        byte[] problem = Files.readAllBytes(Path.of(args[0], "not-found.json"));
        HttpServer server = HttpServer.create(new InetSocketAddress(InetAddress.getLoopbackAddress(), 0), 0);
        server.createContext("/", exchange -> {
            boolean found = exchange.getRequestURI().getPath().endsWith("/content/57");
            byte[] body = found ? content : problem;
            exchange.getResponseHeaders().set("Content-Type", found ? "application/json" : "application/problem+json");
            exchange.sendResponseHeaders(found ? 200 : 404, body.length);
            try (OutputStream out = exchange.getResponseBody()) {
                out.write(body);
            }
        });
        server.start();
        try {
            ExponentialClient client = ExponentialClient.create(
                    "http://127.0.0.1:" + server.getAddress().getPort() + "/api/content/v1");
            Content about = client.content(57);
            if (!"About us".equals(about.name()) || about.location() == null || about.published() == null) {
                throw new AssertionError("content not read: " + about);
            }
            try {
                client.content(999);
                throw new AssertionError("no NotFoundException");
            } catch (NotFoundException e) {
                if (!"req-4711".equals(e.requestId())) {
                    throw new AssertionError("problem not read: " + e.problem());
                }
            }
            System.out.println("PASS the module " + ExponentialClient.class.getModule().getName()
                    + " on the module path, schema " + ExponentialClient.schemaHash() + ", "
                    + about.name());
        } finally {
            server.stop(0);
        }
    }
}
