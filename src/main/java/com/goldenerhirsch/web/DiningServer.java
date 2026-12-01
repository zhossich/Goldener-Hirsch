package com.goldenerhirsch.web;

import com.goldenerhirsch.exception.InvalidBookingException;
import com.goldenerhirsch.exception.SeatConflictException;
import com.goldenerhirsch.exception.VisitNotFoundException;
import com.goldenerhirsch.service.DiningService;
import com.goldenerhirsch.service.DiningService.Place;
import com.goldenerhirsch.service.VisitCard;
import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.net.InetSocketAddress;
import java.net.URLDecoder;
import java.nio.charset.StandardCharsets;
import java.time.Clock;
import java.util.HashMap;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

// Браузердің сұрауын қабылдайды. Бронь ережелерін DiningService тексереді.
public class DiningServer implements AutoCloseable {
    private final DiningService dining;
    private final Clock clock;
    private final HttpServer server;
    private final ExecutorService workers;

    public DiningServer(DiningService dining, Clock clock, int port) throws IOException {
        this.dining = dining;
        this.clock = clock;
        server = HttpServer.create(new InetSocketAddress("127.0.0.1", port), 0);
        workers = Executors.newFixedThreadPool(4);
        server.setExecutor(workers);
        server.createContext("/api/", this::api);
        server.createContext("/", StaticFiles::handle);
        server.start();
    }

    public int port() {
        return server.getAddress().getPort();
    }

    private void api(HttpExchange exchange) throws IOException {
        try (exchange) {
            try {
                route(exchange);
            } catch (InvalidBookingException | IllegalArgumentException ex) {
                error(exchange, 400, ex.getMessage());
            } catch (VisitNotFoundException ex) {
                error(exchange, 404, ex.getMessage());
            } catch (SeatConflictException ex) {
                error(exchange, 409, ex.getMessage());
            } catch (UncheckedIOException ex) {
                System.err.println(ex.getCause().getMessage());
                error(exchange, 503, "The reservation file could not be saved.");
            } catch (RuntimeException ex) {
                ex.printStackTrace(System.err);
                error(exchange, 500, "Dining service error.");
            }
        }
    }

    private void route(HttpExchange ex) throws IOException {
        String path = ex.getRequestURI().getPath();
        long now = clock.millis();
        if (path.equals("/api/availability")) {
            if (!method(ex, "GET")) return;
            Map<String, String> query = query(ex.getRequestURI().getRawQuery());
            String date = query.get("date");
            String time = query.get("time");
            send(ex, 200, ApiData.availability(date, time, dining.getAvailability(date, time, now)));
            return;
        }
        if (path.startsWith("/api/visits/")) {
            if (!method(ex, "GET")) return;
            String code = path.substring("/api/visits/".length());
            send(ex, 200, ApiData.visit(dining.getVisit(code, now)));
            return;
        }
        if (!path.equals("/api/reservations") && !path.equals("/api/orders")) {
            error(ex, 404, "Unknown dining endpoint.");
            return;
        }
        if (!method(ex, "POST")) return;
        String type = ex.getRequestHeaders().getFirst("Content-Type");
        if (type == null || !type.split(";", 2)[0].strip().toLowerCase(Locale.ROOT).equals("application/json")) {
            error(ex, 415, "Send application/json.");
            return;
        }
        String origin = ex.getRequestHeaders().getFirst("Origin");
        if (origin != null && !origin.equalsIgnoreCase("http://" + ex.getRequestHeaders().getFirst("Host"))) {
            error(ex, 403, "Submit from this dining room.");
            return;
        }
        byte[] bytes = ex.getRequestBody().readNBytes(12_001);
        if (bytes.length > 12_000) {
            error(ex, 413, "Submission is too large.");
            return;
        }
        Map<?, ?> body = Json.readObject(new String(bytes, StandardCharsets.UTF_8));
        String key = ApiData.text(body, "requestId");
        VisitCard card;
        if (path.equals("/api/reservations")) {
            card = dining.createReservation(ApiData.place(body), ApiData.text(body, "name"),
                    ApiData.text(body, "email"), key, now);
        } else {
            String code = body.get("visitCode") == null ? null : ApiData.text(body, "visitCode");
            Place place = code == null || code.isEmpty() ? ApiData.place(body) : null;
            card = dining.createOrder(code, place, ApiData.items(body), ApiData.text(body, "instructions"), key, now);
        }
        // Екі POST та толық визит карточкасын қайтарады. Сайт одан код пен тапсырыстарды оқиды.
        send(ex, 201, ApiData.visit(card));
    }

    private static boolean method(HttpExchange ex, String expected) throws IOException {
        if (ex.getRequestMethod().equals(expected)) return true;
        ex.getResponseHeaders().set("Allow", expected);
        error(ex, 405, "Use " + expected + " for this endpoint.");
        return false;
    }

    private static Map<String, String> query(String raw) {
        Map<String, String> result = new HashMap<>();
        if (raw == null) return result;
        for (String field : raw.split("&")) {
            String[] pair = field.split("=", 2);
            if (pair.length == 2) {
                result.put(URLDecoder.decode(pair[0], StandardCharsets.UTF_8),
                        URLDecoder.decode(pair[1], StandardCharsets.UTF_8));
            }
        }
        return result;
    }

    private static void error(HttpExchange ex, int status, String message) throws IOException {
        send(ex, status, Map.of("message", message));
    }

    private static void send(HttpExchange ex, int status, Map<String, ?> body) throws IOException {
        byte[] bytes = Json.write(body).getBytes(StandardCharsets.UTF_8);
        ex.getResponseHeaders().set("Content-Type", "application/json; charset=utf-8");
        ex.getResponseHeaders().set("Cache-Control", "private, no-store");
        ex.sendResponseHeaders(status, bytes.length);
        ex.getResponseBody().write(bytes);
    }

    @Override
    public void close() {
        server.stop(0);
        workers.shutdownNow();
    }
}
