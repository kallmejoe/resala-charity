package com.resala.notification;

import com.resala.TestDb;
import com.resala.core.Db;
import com.resala.facade.ResalaFacade;
import com.resala.gui.AppController;
import com.sun.net.httpserver.HttpServer;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.sql.Connection;
import java.util.List;
import java.util.Map;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicReference;

import static org.junit.jupiter.api.Assertions.*;

class ResendEmailStrategyTest {

    @Test
    void missingOrBlankApiKeyFallsBackSilentlyAndSavesInbox() {
        Connection conn = TestDb.fresh();
        long userId = Db.insert(conn, "INSERT INTO users (username, email, password_hash, role) VALUES (?, ?, ?, 'USER')",
            "realuser", "realuser@example.com", "pw");

        EmailStrategy strategy = new EmailStrategy("   ", null, "http://127.0.0.1:1/emails");
        assertFalse(strategy.isConfigured());
        assertNull(strategy.getLastDeliveryStatus());

        Notifier notifier = new Notifier(conn, strategy);
        assertDoesNotThrow(() -> notifier.send(userId, "Welcome to Resala!"));

        assertEquals(EmailStrategy.STATUS_SKIPPED_NO_API_KEY, strategy.getLastDeliveryStatus());
        List<Message> inbox = notifier.inbox(userId);
        assertEquals(1, inbox.size());
        assertEquals("EMAIL", inbox.get(0).channel());
        assertEquals("Welcome to Resala!", inbox.get(0).text());
    }

    @Test
    void localAndInvalidAddressesAreSkippedWithoutHttpCall() throws IOException {
        AtomicInteger requests = new AtomicInteger();
        HttpServer server = startServer(200, "{\"id\":\"msg_1\"}", (method, path, auth, ct, body) -> requests.incrementAndGet());
        try {
            String url = "http://127.0.0.1:" + server.getAddress().getPort() + "/emails";
            EmailStrategy strategy = new EmailStrategy("re_test_123", "Resala <noreply@resala.org>", url);
            assertTrue(strategy.isConfigured());

            for (String addr : List.of("user@resala.local", "admin@demo.example", "not-an-email", "   ")) {
                strategy.send(addr, "Should be skipped");
                assertEquals(EmailStrategy.STATUS_SKIPPED_LOCAL_ADDRESS, strategy.getLastDeliveryStatus());
            }
            assertEquals(0, requests.get(), "No HTTP requests should be sent for local/invalid addresses");
        } finally {
            server.stop(0);
        }
    }

    @Test
    void realApiKeyAndValidEmailPostsEscapedJsonWithBearerAuth() throws IOException {
        AtomicReference<String> methodRef = new AtomicReference<>();
        AtomicReference<String> pathRef = new AtomicReference<>();
        AtomicReference<String> authRef = new AtomicReference<>();
        AtomicReference<String> contentTypeRef = new AtomicReference<>();
        AtomicReference<String> bodyRef = new AtomicReference<>();

        HttpServer server = startServer(200, "{\"id\":\"email_123\"}", (method, path, auth, ct, body) -> {
            methodRef.set(method);
            pathRef.set(path);
            authRef.set(auth);
            contentTypeRef.set(ct);
            bodyRef.set(body);
        });

        try {
            String url = "http://127.0.0.1:" + server.getAddress().getPort() + "/emails";
            EmailStrategy strategy = new EmailStrategy("re_secret_key", "Resala Charity <onboarding@resend.dev>", url);
            assertTrue(strategy.isConfigured());

            String msg = "Line 1 \"quoted\" \\ backslash\nLine 2\tTabbed\u0007";
            strategy.post("donor@example.com", msg); // the HTTP part of send(), without the background thread

            assertEquals(EmailStrategy.STATUS_SENT, strategy.getLastDeliveryStatus());
            assertEquals("POST", methodRef.get());
            assertEquals("/emails", pathRef.get());
            assertEquals("Bearer re_secret_key", authRef.get());
            assertEquals("application/json", contentTypeRef.get());

            String body = bodyRef.get();
            assertNotNull(body);
            assertTrue(body.contains("\"from\":\"Resala Charity <onboarding@resend.dev>\""));
            assertTrue(body.contains("\"to\":[\"donor@example.com\"]"));
            assertTrue(body.contains("\"subject\":\"Resala Charity Notification\""));
            assertTrue(body.contains("\\\"quoted\\\""));
            assertTrue(body.contains("\\\\ backslash"));
            assertTrue(body.contains("\\nLine 2\\tTabbed\\u0007"));
        } finally {
            server.stop(0);
        }
    }

    @Test
    void httpErrorsFailSilentlyAndStillSaveInboxMessage() throws Exception {
        for (int status : List.of(422, 500)) {
            HttpServer server = startServer(status, "{\"message\":\"error\"}", (m, p, a, c, b) -> {});
            try {
                Connection conn = TestDb.fresh();
                long userId = Db.insert(conn, "INSERT INTO users (username, email, password_hash, role) VALUES (?, ?, ?, 'USER')",
                    "donor" + status, "donor" + status + "@example.com", "pw");
                String url = "http://127.0.0.1:" + server.getAddress().getPort() + "/emails";
                EmailStrategy strategy = new EmailStrategy("re_test_key", null, url);
                Notifier notifier = new Notifier(conn, strategy);

                assertDoesNotThrow(() -> notifier.send(userId, "Receipt attached"));
                waitWhileSending(strategy); // send() posts on a background thread
                assertNotNull(strategy.getLastDeliveryStatus());
                assertTrue(strategy.getLastDeliveryStatus().startsWith("FAILED: HTTP " + status),
                    "Unexpected status: " + strategy.getLastDeliveryStatus());

                List<Message> inbox = notifier.inbox(userId);
                assertEquals(1, inbox.size());
                assertEquals("Receipt attached", inbox.get(0).text());
            } finally {
                server.stop(0);
            }
        }
    }

    @Test
    void facadeAndControllerExposeEmailConfigurationAndLastStatus() {
        ResalaFacade facade = new ResalaFacade(TestDb.fresh());
        AppController controller = new AppController(facade);

        assertEquals(facade.isEmailConfigured(), controller.handle("emailConfigured", Map.of()));
        assertNull(controller.handle("lastEmailStatus", Map.of()));

        facade.login("admin", "admin");
        long userId = facade.users().stream().filter(u -> u.getUsername().equals("user")).findFirst().orElseThrow().getId();
        facade.sendMessage(userId, "Hello");

        Object status = controller.handle("lastEmailStatus", Map.of());
        assertNotNull(status);
        if (!facade.isEmailConfigured()) {
            assertEquals(EmailStrategy.STATUS_SKIPPED_NO_API_KEY, status);
        }
    }

    private static void waitWhileSending(EmailStrategy strategy) throws InterruptedException {
        for (int i = 0; i < 100 && EmailStrategy.STATUS_SENDING.equals(strategy.getLastDeliveryStatus()); i++) {
            Thread.sleep(50);
        }
    }

    @FunctionalInterface
    private interface RequestCapture {
        void capture(String method, String path, String auth, String contentType, String body);
    }

    private static HttpServer startServer(int statusCode, String responseBody, RequestCapture capture) throws IOException {
        HttpServer server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        server.createContext("/emails", exchange -> {
            String body = new String(exchange.getRequestBody().readAllBytes(), StandardCharsets.UTF_8);
            capture.capture(
                exchange.getRequestMethod(),
                exchange.getRequestURI().getPath(),
                exchange.getRequestHeaders().getFirst("Authorization"),
                exchange.getRequestHeaders().getFirst("Content-Type"),
                body
            );
            byte[] resp = responseBody.getBytes(StandardCharsets.UTF_8);
            exchange.sendResponseHeaders(statusCode, resp.length);
            exchange.getResponseBody().write(resp);
            exchange.close();
        });
        server.start();
        return server;
    }
}
