package com.goldenerhirsch.web;

import com.goldenerhirsch.repository.InMemoryVisitRepository;
import com.goldenerhirsch.service.DiningService;
import com.goldenerhirsch.service.MenuCatalog;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

class DiningHttpTest {
    private final HttpClient client = HttpClient.newHttpClient();
    private DiningServer server;
    private String base;

    @BeforeEach
    void start() throws Exception {
        var service = new DiningService(new InMemoryVisitRepository(), new MenuCatalog());
        Clock clock = Clock.fixed(Instant.parse("2031-04-12T08:10:00Z"), ZoneOffset.UTC);
        server = new DiningServer(service, clock, 0);
        base = "http://127.0.0.1:" + server.port();
    }

    @AfterEach
    void stop() {
        server.close();
        client.close();
    }

    private HttpResponse<String> get(String path) throws Exception {
        return client.send(HttpRequest.newBuilder(URI.create(base + path)).GET().build(),
                HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8));
    }

    private HttpResponse<String> post(String path, String body) throws Exception {
        var request = HttpRequest.newBuilder(URI.create(base + path))
                .header("Content-Type", "application/json")
                .POST(HttpRequest.BodyPublishers.ofString(body)).build();
        return client.send(request, HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8));
    }

    private Map<String, Object> booking() {
        return new LinkedHashMap<>(Map.of("date", "2031-04-13", "time", "14:00",
                "seats", List.of("1-4", "1-1"), "party", 2, "name", "Айша",
                "email", "a@example.test", "requestId", UUID.randomUUID().toString()));
    }

    @Test
    void browserUsesAllFourEndpointsAndCannotChooseThePrice() throws Exception {
        var room = get("/api/availability?date=2031-04-13&time=14%3A00");
        assertEquals(200, room.statusCode());
        Map<?, ?> seats = (Map<?, ?>) Json.readObject(room.body()).get("seats");
        assertEquals(9, seats.size());
        assertEquals("available", seats.get("1-1"));
        var reservation = post("/api/reservations", Json.write(booking()));
        assertEquals(201, reservation.statusCode());
        var visit = Json.readObject(reservation.body());
        String code = (String) visit.get("code");
        assertEquals("15:30", visit.get("until"));
        assertEquals("Айша", visit.get("name"));
        assertFalse(visit.containsKey("email"));
        var order = post("/api/orders", Json.write(Map.of("visitCode", code, "requestId", UUID.randomUUID().toString(),
                "instructions", "", "items", List.of(Map.of("id", "hirschruecken", "quantity", 2, "price", 1)))));
        assertEquals(201, order.statusCode());
        var read = get("/api/visits/" + code);
        assertEquals(200, read.statusCode());
        Map<?, ?> first = (Map<?, ?>) ((List<?>) Json.readObject(read.body()).get("orders")).getFirst();
        assertEquals("Scheduled", first.get("status"));
        assertEquals("10400", first.get("total").toString()); // Клиент 1 жіберді, сервер 5200 × 2 есептеді.
    }

    @Test
    void errorsExposeTheExpectedHttpCodesAndMessage() throws Exception {
        assertEquals(400, post("/api/reservations", "{bad").statusCode());
        var invalid = booking();
        invalid.put("party", 1.5);
        assertEquals(400, post("/api/reservations", Json.write(invalid)).statusCode());
        assertEquals(404, get("/api/visits/GH-UNKNOWN").statusCode());
        assertEquals(201, post("/api/reservations", Json.write(booking())).statusCode());
        var conflict = post("/api/reservations", Json.write(booking()));
        assertEquals(409, conflict.statusCode());
        assertInstanceOf(String.class, Json.readObject(conflict.body()).get("message"));
    }

    @Test
    void websiteAndAudioAreServedByTheSameJavaProcess() throws Exception {
        var page = get("/");
        assertEquals(200, page.statusCode());
        assertTrue(page.body().contains("Goldener Hirsch"));
        assertEquals(200, get("/app.js").statusCode());
        var request = HttpRequest.newBuilder(URI.create(base + "/audio/room.ogg"))
                .header("Range", "bytes=0-9").GET().build();
        var clip = client.send(request, HttpResponse.BodyHandlers.ofByteArray());
        assertEquals(206, clip.statusCode());
        assertEquals(10, clip.body().length);
    }
}
