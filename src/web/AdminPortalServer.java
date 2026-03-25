package web;

import com.sun.net.httpserver.Headers;
import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;
import database.TransactionDAO;
import java.io.IOException;
import java.io.OutputStream;
import java.net.InetSocketAddress;
import java.net.URLDecoder;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.YearMonth;
import java.time.format.DateTimeParseException;
import java.util.HashMap;
import java.util.Map;

public class AdminPortalServer {
    private static final int HILA_ADMIN_ID = 100001;
    private static final int DELA_CRUZ_ADMIN_ID = 100002;
    private static final int CHOA_ADMIN_ID = 100003;
    private static final int VIRAY_ADMIN_ID = 100004;

    private final TransactionDAO transactionDAO;
    private final Path indexPath;
    private final HttpServer server;

    public AdminPortalServer(int port) throws IOException {
        this.transactionDAO = new TransactionDAO();
        this.indexPath = Path.of("public", "index.html").toAbsolutePath();
        this.server = HttpServer.create(new InetSocketAddress(port), 0);
        registerRoutes();
    }

    public void start() {
        server.start();
        System.out.println("Admin portal running at http://localhost:" + server.getAddress().getPort());
    }

    private void registerRoutes() {
        server.createContext("/", this::handleIndex);
        server.createContext("/approve-restaurant", exchange -> withForm(exchange, this::approveRestaurant));
        server.createContext("/reject-restaurant", exchange -> withForm(exchange, this::rejectRestaurant));
        server.createContext("/approve-rider", exchange -> withForm(exchange, this::approveRider));
        server.createContext("/process-payout", exchange -> withForm(exchange, this::processPayout));
    }

    private void handleIndex(HttpExchange exchange) throws IOException {
        if (!"GET".equalsIgnoreCase(exchange.getRequestMethod())) {
            sendHtml(exchange, 405, resultPage("Method not allowed", "Open the dashboard in a browser with a GET request.", false));
            return;
        }

        if (!Files.exists(indexPath)) {
            sendHtml(exchange, 500, resultPage("Missing frontend", "Could not find " + indexPath + ".", false));
            return;
        }

        Headers headers = exchange.getResponseHeaders();
        headers.set("Content-Type", "text/html; charset=utf-8");
        byte[] body = Files.readString(indexPath, StandardCharsets.UTF_8).getBytes(StandardCharsets.UTF_8);
        exchange.sendResponseHeaders(200, body.length);
        try (OutputStream os = exchange.getResponseBody()) {
            os.write(body);
        }
    }

    private void approveRestaurant(HttpExchange exchange, Map<String, String> form) throws IOException {
        int applicationId = requiredInt(form, "applicationId");
        int restaurantId = requiredInt(form, "restaurantId");
        String accountNumber = requiredText(form, "accountNumber");

        boolean success = transactionDAO.approveRestaurantApplication(applicationId, HILA_ADMIN_ID, restaurantId, accountNumber);
        String message = success
            ? "Restaurant application " + applicationId + " was approved and added as restaurant " + restaurantId + "."
            : errorMessage("Restaurant approval failed.", transactionDAO.getLastError());

        sendHtml(exchange, success ? 200 : 500, resultPage("Approve Restaurant", message, success));
    }

    private void rejectRestaurant(HttpExchange exchange, Map<String, String> form) throws IOException {
        int applicationId = requiredInt(form, "applicationId");
        String reason = requiredText(form, "reason");

        boolean success = transactionDAO.rejectRestaurantApplication(applicationId, DELA_CRUZ_ADMIN_ID, reason);
        String message = success
            ? "Restaurant application " + applicationId + " was rejected and the rejection reason was saved."
            : errorMessage("Restaurant rejection failed.", transactionDAO.getLastError());

        sendHtml(exchange, success ? 200 : 500, resultPage("Reject Restaurant", message, success));
    }

    private void approveRider(HttpExchange exchange, Map<String, String> form) throws IOException {
        int onboardingId = requiredInt(form, "onboardId");
        int riderId = requiredInt(form, "riderId");
        String accountNumber = requiredText(form, "accountNumber");

        boolean success = transactionDAO.processRiderApproval(onboardingId, CHOA_ADMIN_ID, riderId, accountNumber);
        String message = success
            ? "Rider onboarding " + onboardingId + " was approved and rider " + riderId + " is now active."
            : errorMessage("Rider approval failed.", transactionDAO.getLastError());

        sendHtml(exchange, success ? 200 : 500, resultPage("Approve Rider", message, success));
    }

    private void processPayout(HttpExchange exchange, Map<String, String> form) throws IOException {
        int restaurantId = requiredInt(form, "restaurantId");
        String payoutPeriodValue = requiredText(form, "payoutPeriod");
        double commissionPercent = parseDouble(form.getOrDefault("commissionPercent", "15"), "commissionPercent");
        YearMonth payoutPeriod = parseYearMonth(payoutPeriodValue, "payoutPeriod");

        boolean success = transactionDAO.generateMonthlyPayout(restaurantId, payoutPeriod, commissionPercent, VIRAY_ADMIN_ID);
        String message = success
            ? String.format(
                "Payout %d was created for restaurant %d based on PHP %.2f in recorded sales.",
                transactionDAO.getLastGeneratedPaymentId(),
                restaurantId,
                transactionDAO.getLastAggregatedGrossSales()
            )
            : errorMessage("Payout generation failed.", transactionDAO.getLastError());

        sendHtml(exchange, success ? 200 : 500, resultPage("Process Payout", message, success));
    }

    private void withForm(HttpExchange exchange, FormHandler handler) throws IOException {
        if (!"POST".equalsIgnoreCase(exchange.getRequestMethod())) {
            sendHtml(exchange, 405, resultPage("Method not allowed", "Submit the form with a POST request.", false));
            return;
        }

        try {
            handler.handle(exchange, parseForm(exchange));
        } catch (IllegalArgumentException e) {
            sendHtml(exchange, 400, resultPage("Invalid request", e.getMessage(), false));
        } catch (Exception e) {
            e.printStackTrace();
            sendHtml(exchange, 500, resultPage("Server error", "An unexpected error occurred while processing the request.", false));
        }
    }

    private Map<String, String> parseForm(HttpExchange exchange) throws IOException {
        String body = new String(exchange.getRequestBody().readAllBytes(), StandardCharsets.UTF_8);
        Map<String, String> values = new HashMap<>();
        if (body.isBlank()) {
            return values;
        }

        for (String pair : body.split("&")) {
            String[] parts = pair.split("=", 2);
            String key = decode(parts[0]);
            String value = parts.length > 1 ? decode(parts[1]) : "";
            values.put(key, value);
        }
        return values;
    }

    private String decode(String value) {
        return URLDecoder.decode(value, StandardCharsets.UTF_8);
    }

    private int requiredInt(Map<String, String> form, String key) {
        return parseInt(requiredText(form, key), key);
    }

    private int parseInt(String value, String key) {
        try {
            return Integer.parseInt(value.trim());
        } catch (NumberFormatException e) {
            throw new IllegalArgumentException("Field '" + key + "' must be a whole number.");
        }
    }

    private double parseDouble(String value, String key) {
        try {
            return Double.parseDouble(value.trim());
        } catch (NumberFormatException e) {
            throw new IllegalArgumentException("Field '" + key + "' must be a valid number.");
        }
    }

    private YearMonth parseYearMonth(String value, String key) {
        try {
            return YearMonth.parse(value.trim());
        } catch (DateTimeParseException e) {
            throw new IllegalArgumentException("Field '" + key + "' must be in YYYY-MM format.");
        }
    }

    private String requiredText(Map<String, String> form, String key) {
        String value = form.get(key);
        if (value == null || value.trim().isEmpty()) {
            throw new IllegalArgumentException("Field '" + key + "' is required.");
        }
        return value.trim();
    }

    private String errorMessage(String fallback, String details) {
        if (details == null || details.isBlank()) {
            return fallback;
        }
        return fallback + " Reason: " + details;
    }

    private void sendHtml(HttpExchange exchange, int statusCode, String html) throws IOException {
        Headers headers = exchange.getResponseHeaders();
        headers.set("Content-Type", "text/html; charset=utf-8");
        byte[] body = html.getBytes(StandardCharsets.UTF_8);
        exchange.sendResponseHeaders(statusCode, body.length);
        try (OutputStream os = exchange.getResponseBody()) {
            os.write(body);
        }
    }

    private String resultPage(String title, String message, boolean success) {
        String color = success ? "#1b5e20" : "#b71c1c";
        String heading = escapeHtml(title);
        String details = escapeHtml(message);

        return "<!DOCTYPE html><html lang=\"en\"><head><meta charset=\"UTF-8\">"
            + "<title>" + heading + "</title>"
            + "<style>body{font-family:Segoe UI,Tahoma,sans-serif;background:#f3f6f4;padding:40px;}"
            + ".card{max-width:720px;margin:0 auto;background:white;padding:32px;border-radius:16px;"
            + "box-shadow:0 12px 30px rgba(0,0,0,.08);border-top:8px solid " + color + ";}"
            + "h1{color:" + color + ";margin-top:0;}a{display:inline-block;margin-top:20px;color:#1565c0;text-decoration:none;font-weight:700;}"
            + "p{line-height:1.6;color:#37474f;}</style></head><body><div class=\"card\">"
            + "<h1>" + heading + "</h1><p>" + details + "</p><a href=\"/\">Back to dashboard</a>"
            + "</div></body></html>";
    }

    private String escapeHtml(String value) {
        return value
            .replace("&", "&amp;")
            .replace("<", "&lt;")
            .replace(">", "&gt;")
            .replace("\"", "&quot;")
            .replace("'", "&#39;");
    }

    @FunctionalInterface
    private interface FormHandler {
        void handle(HttpExchange exchange, Map<String, String> form) throws Exception;
    }
}
