package pl.vistula.marketplace;

import com.sun.net.httpserver.HttpServer;

import java.io.IOException;
import java.io.OutputStream;
import java.net.InetSocketAddress;
import java.net.ServerSocket;
import java.nio.charset.StandardCharsets;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/**
 * A tiny real HTTP server that plays the partner application in tests.
 * Each test chooses how it behaves: correct JSON, an error status, broken JSON or a slow answer.
 * It uses the JDK's built-in HttpServer, so no extra dependency is needed.
 */
final class FakePartner implements AutoCloseable {

    enum Mode { OK, MIXED_VALID_AND_INVALID, SERVER_ERROR, NOT_JSON, JSON_OBJECT, SLOW }

    static final String TWO_PRODUCTS = """
            [
              {"id": 1, "name": "Partner Headphones", "description": "Over-ear", "price": 199.00,
               "currency": "PLN", "category": "Electronics", "stock": 4, "extraField": "ignored"},
              {"id": "p-2", "name": "Partner Backpack", "description": null, "price": 149.5,
               "currency": "PLN", "category": "Bags", "stock": 0}
            ]
            """;

    static final String TWO_VALID_ONE_NO_NAME_ONE_NEGATIVE_PRICE = """
            [
              {"id": 1, "name": "Good One", "price": 10.00, "currency": "PLN", "category": "A", "stock": 1},
              {"id": 2, "name": "", "price": 10.00, "currency": "PLN", "category": "A", "stock": 1},
              {"id": 3, "name": "Negative", "price": -1, "currency": "PLN", "category": "A", "stock": 1},
              {"id": 4, "name": "No Category Or Stock", "price": 5}
            ]
            """;

    private final HttpServer server;
    private final ExecutorService executor = Executors.newCachedThreadPool();
    volatile Mode mode = Mode.OK;

    FakePartner() throws IOException {
        server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        server.createContext("/api/products", exchange -> {
            try {
                switch (mode) {
                    case OK -> send(exchange, 200, "application/json", TWO_PRODUCTS);
                    case MIXED_VALID_AND_INVALID ->
                            send(exchange, 200, "application/json", TWO_VALID_ONE_NO_NAME_ONE_NEGATIVE_PRICE);
                    case SERVER_ERROR -> send(exchange, 500, "application/json", "{\"error\":\"boom\"}");
                    case NOT_JSON -> send(exchange, 200, "application/json", "this is not json");
                    case JSON_OBJECT -> send(exchange, 200, "application/json", "{\"products\": []}");
                    case SLOW -> {
                        sleep(3000);
                        send(exchange, 200, "application/json", TWO_PRODUCTS);
                    }
                }
            } finally {
                exchange.close();
            }
        });
        server.setExecutor(executor);
        server.start();
    }

    String baseUrl() {
        return "http://127.0.0.1:" + server.getAddress().getPort();
    }

    /** A URL where nothing is listening: the connection is refused. */
    static String unreachableUrl() throws IOException {
        try (ServerSocket socket = new ServerSocket(0)) {
            return "http://127.0.0.1:" + socket.getLocalPort();
        }
    }

    private static void send(com.sun.net.httpserver.HttpExchange exchange, int status, String type, String body)
            throws IOException {
        byte[] bytes = body.getBytes(StandardCharsets.UTF_8);
        exchange.getResponseHeaders().set("Content-Type", type);
        exchange.sendResponseHeaders(status, bytes.length);
        try (OutputStream out = exchange.getResponseBody()) {
            out.write(bytes);
        }
    }

    private static void sleep(long ms) {
        try {
            Thread.sleep(ms);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
    }

    @Override
    public void close() {
        server.stop(0);
        executor.shutdownNow();
    }
}
