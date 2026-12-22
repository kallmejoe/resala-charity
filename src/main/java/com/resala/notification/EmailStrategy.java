package com.resala.notification;

import com.resala.core.ConfigManager;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.Locale;

// strategy pattern: sends real emails if there is an api key
public class EmailStrategy implements NotificationStrategy {

    public static final String DEFAULT_API_URL = "https://api.resend.com/emails";
    public static final String DEFAULT_FROM = "Resala Charity <onboarding@resend.dev>";
    public static final String DEFAULT_SUBJECT = "Resala Charity Notification";

    public static final String STATUS_SENDING = "SENDING";
    public static final String STATUS_SENT = "SENT";
    public static final String STATUS_SKIPPED_NO_API_KEY = "SKIPPED_NO_API_KEY";
    public static final String STATUS_SKIPPED_LOCAL_ADDRESS = "SKIPPED_LOCAL_ADDRESS";

    private static final Duration CONNECT_TIMEOUT = Duration.ofSeconds(5);
    private static final Duration REQUEST_TIMEOUT = Duration.ofSeconds(8);

    private final String apiKey;
    private final String fromAddress;
    private final String endpointUrl;
    private final HttpClient httpClient;
    private volatile String lastDeliveryStatus;

    public EmailStrategy() {
        this.apiKey = resolveEnvOrConfig("RESEND_API_KEY", "resend.api.key");
        String from = resolveEnvOrConfig("RESEND_FROM", "resend.from");
        this.fromAddress = from != null ? from : DEFAULT_FROM;
        String url = resolveEnvOrConfig("RESEND_API_URL", "resend.api.url");
        this.endpointUrl = url != null ? url : DEFAULT_API_URL;
        this.httpClient = HttpClient.newBuilder().connectTimeout(CONNECT_TIMEOUT).build();
    }

    public EmailStrategy(String apiKey, String fromAddress, String endpointUrl) {
        this.apiKey = blankToNull(apiKey);
        String cleanFrom = blankToNull(fromAddress);
        this.fromAddress = cleanFrom != null ? cleanFrom : DEFAULT_FROM;
        String cleanUrl = blankToNull(endpointUrl);
        this.endpointUrl = cleanUrl != null ? cleanUrl : DEFAULT_API_URL;
        this.httpClient = HttpClient.newBuilder().connectTimeout(CONNECT_TIMEOUT).build();
    }

    public static boolean hasConfiguredApiKey() {
        return resolveEnvOrConfig("RESEND_API_KEY", "resend.api.key") != null;
    }

    public boolean isConfigured() {
        return apiKey != null && !apiKey.isBlank();
    }

    public String getLastDeliveryStatus() {
        return lastDeliveryStatus;
    }

    @Override
    public void send(String to, String message) {
        if (!isConfigured()) {
            lastDeliveryStatus = STATUS_SKIPPED_NO_API_KEY;
            return;
        }
        String recipient = blankToNull(to);
        if (isLocalOrInvalidAddress(recipient)) {
            lastDeliveryStatus = STATUS_SKIPPED_LOCAL_ADDRESS;
            return;
        }
        lastDeliveryStatus = STATUS_SENDING;
        // send in the background so the screen doesn't freeze
        Thread sender = new Thread(() -> post(recipient, message));
        sender.setDaemon(true);
        sender.start();
    }

    void post(String recipient, String message) {
        String payload = buildPayload(fromAddress, recipient, DEFAULT_SUBJECT, message == null ? "" : message);
        try {
            HttpRequest request = HttpRequest.newBuilder(URI.create(endpointUrl))
                .timeout(REQUEST_TIMEOUT)
                .header("Authorization", "Bearer " + apiKey)
                .header("Content-Type", "application/json")
                .POST(HttpRequest.BodyPublishers.ofString(payload, StandardCharsets.UTF_8))
                .build();

            HttpResponse<String> response = httpClient.send(request, HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8));
            if (response.statusCode() >= 200 && response.statusCode() < 300) {
                lastDeliveryStatus = STATUS_SENT;
            } else {
                lastDeliveryStatus = "FAILED: HTTP " + response.statusCode();
                System.err.println("[EMAIL] Resend API returned HTTP " + response.statusCode() + ": " + response.body());
            }
        } catch (InterruptedException ex) {
            Thread.currentThread().interrupt();
            String reason = nonBlankOrClass(ex);
            lastDeliveryStatus = "FAILED: " + reason;
            System.err.println("[EMAIL] Resend email interrupted: " + reason);
        } catch (Exception ex) {
            String reason = nonBlankOrClass(ex);
            lastDeliveryStatus = "FAILED: " + reason;
            System.err.println("[EMAIL] Resend email failed: " + reason);
        }
    }

    @Override
    public String getName() {
        return "EMAIL";
    }

    static String buildPayload(String from, String to, String subject, String text) {
        return "{\"from\":\"" + escapeJson(from) + "\","
            + "\"to\":[\"" + escapeJson(to) + "\"],"
            + "\"subject\":\"" + escapeJson(subject) + "\","
            + "\"text\":\"" + escapeJson(text) + "\"}";
    }

    static String escapeJson(String value) {
        if (value == null) {
            return "";
        }
        StringBuilder sb = new StringBuilder(value.length() + 16);
        for (int i = 0; i < value.length(); i++) {
            char c = value.charAt(i);
            switch (c) {
                case '"':
                    sb.append("\\\"");
                    break;
                case '\\':
                    sb.append("\\\\");
                    break;
                case '\b':
                    sb.append("\\b");
                    break;
                case '\f':
                    sb.append("\\f");
                    break;
                case '\n':
                    sb.append("\\n");
                    break;
                case '\r':
                    sb.append("\\r");
                    break;
                case '\t':
                    sb.append("\\t");
                    break;
                default:
                    if (c < 0x20) {
                        sb.append(String.format("\\u%04x", (int) c));
                    } else {
                        sb.append(c);
                    }
            }
        }
        return sb.toString();
    }

    private static boolean isLocalOrInvalidAddress(String address) {
        if (address == null || !address.contains("@") || address.startsWith("@") || address.endsWith("@")) {
            return true;
        }
        String lower = address.toLowerCase(Locale.ROOT);
        return lower.endsWith(".local") || lower.endsWith(".example");
    }

    private static String resolveEnvOrConfig(String envKey, String propKey) {
        String fromEnv = blankToNull(System.getenv(envKey));
        if (fromEnv != null) {
            return fromEnv;
        }
        try {
            return blankToNull(ConfigManager.getInstance().get(propKey));
        } catch (RuntimeException ignored) {
            return null;
        }
    }

    private static String blankToNull(String value) {
        if (value == null || value.isBlank()) {
            return null;
        }
        return value.trim();
    }

    private static String nonBlankOrClass(Exception ex) {
        String msg = ex.getMessage();
        return (msg != null && !msg.isBlank()) ? msg : ex.getClass().getSimpleName();
    }
}
