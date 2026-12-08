package com.goldenerhirsch.web;

import com.goldenerhirsch.model.Visit;
import com.goldenerhirsch.repository.VisitRepository;
import com.goldenerhirsch.service.ServiceTime;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

public final class EmailService implements AutoCloseable {
    private static final URI RESEND = URI.create("https://api.resend.com/emails");
    private static final String CONFIRMATION_RECEIPT = "email/confirmation";

    private final VisitRepository repository;
    private final String key;
    private final String from;
    private final URI endpoint;
    private final HttpClient client;
    private final Set<String> sending = ConcurrentHashMap.newKeySet();

    public static EmailService fromEnvironment(VisitRepository repository) {
        return new EmailService(repository, System.getenv("RESEND_API_KEY"),
                System.getenv("RESEND_FROM_EMAIL"), RESEND);
    }

    EmailService(VisitRepository repository, String key, String from, URI endpoint) {
        this.repository = repository;
        this.key = key;
        this.from = from;
        this.endpoint = endpoint;
        client = key == null || key.isBlank() || from == null || from.isBlank()
                ? null : HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(3)).build();
    }

    boolean configured() {
        return client != null;
    }

    String status(Visit visit) {
        if (hasConfirmationReceipt(visit)) {
            return "accepted";
        }
        if (!configured()) {
            return "disabled";
        }
        return sending.contains(visit.getCode()) ? "sending" : "unavailable";
    }

    void confirm(Visit visit) {
        String code = visit.getCode();
        if (!configured() || hasConfirmationReceipt(visit) || !sending.add(code)) {
            return;
        }
        try {
            // Another completed request may have saved the receipt since this visit was read.
            if (hasConfirmationReceipt(repository.findByCode(code).orElseThrow())) {
                return;
            }
            var message = Map.of("from", from.strip(), "to", List.of(visit.getEmail()),
                    "subject", "Goldener Hirsch | Reservation " + code, "text", confirmationText(visit));
            var request = HttpRequest.newBuilder(endpoint)
                    .timeout(Duration.ofSeconds(6))
                    .header("Authorization", "Bearer " + key.strip())
                    .header("Content-Type", "application/json")
                    .header("Idempotency-Key", "reservation-confirmation/" + code)
                    .POST(HttpRequest.BodyPublishers.ofString(Json.write(message)))
                    .build();
            var response = client.send(request, HttpResponse.BodyHandlers.ofString());
            if (response.statusCode() < 200 || response.statusCode() >= 300) {
                System.err.println("Reservation email rejected by Resend (HTTP " + response.statusCode() + ").");
                return;
            }
            if (!(Json.readObject(response.body()).get("id") instanceof String id) || id.isBlank()) {
                System.err.println("Resend returned no email receipt.");
                return;
            }
            synchronized (repository) {
                // Read the latest visit so recording the receipt also preserves any orders.
                Visit saved = repository.findByCode(code).orElseThrow();
                saved.rememberRequest(CONFIRMATION_RECEIPT, List.of(id));
                repository.save(saved);
            }
        } catch (IOException | UncheckedIOException | IllegalArgumentException ex) {
            System.err.println("The reservation email could not be confirmed.");
        } catch (InterruptedException ex) {
            Thread.currentThread().interrupt();
        } finally {
            sending.remove(code);
        }
    }

    private static boolean hasConfirmationReceipt(Visit visit) {
        return visit.getRequests().containsKey(CONFIRMATION_RECEIPT);
    }

    private static String confirmationText(Visit visit) {
        var seatNumbers = visit.getSeatIds().stream().map(seat -> seat.substring(seat.indexOf('-') + 1)).toList();
        return """
                Hello %s,

                Your reservation at Goldener Hirsch is confirmed.

                Reservation reference: %s
                Date: %s
                Time: %s–%s (UTC%s)
                Guests: %d
                Table: %d
                Seats: %s

                Please show your reference when you arrive.

                Goldener Hirsch
                """.formatted(visit.getGuestName(), visit.getCode(), visit.getServiceDate(), visit.getArrivalTime(),
                ServiceTime.untilTime(visit.getArrivalTime()), ServiceTime.RESTAURANT_OFFSET, visit.getPartySize(),
                visit.getTableId(), String.join(", ", seatNumbers));
    }

    @Override
    public void close() {
        if (configured()) {
            client.shutdownNow();
        }
    }
}
