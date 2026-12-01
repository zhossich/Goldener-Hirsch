package com.goldenerhirsch;

import com.goldenerhirsch.exception.SeatConflictException;
import com.goldenerhirsch.model.Visit;
import com.goldenerhirsch.repository.FileVisitRepository;
import com.goldenerhirsch.repository.InMemoryVisitRepository;
import com.goldenerhirsch.service.DiningService;
import com.goldenerhirsch.service.MenuCatalog;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Instant;
import java.util.Collection;
import java.util.List;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

class FileVisitRepositoryTest {
    @TempDir Path folder;
    private static final long NOW = Instant.parse("2031-04-12T08:10:00Z").toEpochMilli();
    private final DiningService.Place place = new DiningService.Place("2031-04-13", "14:00", List.of("1-1"), 1);

    @Test
    void restartPreservesTextPricesSeatsAndRequestIds() throws IOException {
        Path file = folder.resolve("data/visits.csv");
        String reserveId = UUID.randomUUID().toString();
        String orderId = UUID.randomUUID().toString();
        String guest = "Әлия, \"А\"";
        String note = "Тұзсыз,\n\"Bitte\"";
        var items = List.of(new DiningService.ItemQuantity("espresso", 2));
        String code;
        try (var repository = new FileVisitRepository(file)) {
            DiningService service = new DiningService(repository, new MenuCatalog());
            code = service.createReservation(place, guest, "a@example.test", reserveId, NOW).visit().getCode();
            service.createOrder(code, null, items, note, orderId, NOW);
        }
        // Жаңа объект файлдан оқиды. Бір операция қайталанса да, дерек екі рет жазылмайды.
        try (var reopened = new FileVisitRepository(file)) {
            DiningService service = new DiningService(reopened, new MenuCatalog());
            Visit visit = service.createReservation(place, guest, "a@example.test", reserveId, NOW).visit();
            assertEquals(code, visit.getCode());
            assertEquals(guest, visit.getGuestName());
            assertEquals(place.seats(), visit.getSeatIds());
            var orders = service.createOrder(code, null, items, note, orderId, NOW).visit().getOrders();
            assertEquals(1, orders.size());
            assertEquals(note, orders.getFirst().instructions());
            assertEquals(1200, orders.getFirst().totalCents());
            assertThrows(SeatConflictException.class, () -> service.createReservation(place,
                    guest, "a@example.test", UUID.randomUUID().toString(), NOW));
        }
    }

    @Test
    void secondWriterIsRejectedAndCorruptCsvIsReported() throws IOException {
        Path file = folder.resolve("visits.csv");
        try (var first = new FileVisitRepository(file)) {
            assertThrows(IOException.class, () -> new FileVisitRepository(file));
        }
        Files.writeString(file, "GOLDENER_HIRSCH,1\n\"unfinished");
        assertThrows(IOException.class, () -> new FileVisitRepository(file));
        assertTrue(Files.readString(file).contains("unfinished"));
    }

    @Test
    void failedWriteDoesNotPublishAnOrderOrItsRequestId() {
        class FailingRepository extends InMemoryVisitRepository {
            boolean fail;
            @Override protected void persist(Collection<Visit> visits) {
                if (fail) throw new UncheckedIOException(new IOException("Test write failure"));
            }
        }
        var repo = new FailingRepository();
        DiningService service = new DiningService(repo, new MenuCatalog());
        String code = service.createReservation(place, "Test Guest", "a@example.test",
                UUID.randomUUID().toString(), NOW).visit().getCode();
        String key = UUID.randomUUID().toString();
        var items = List.of(new DiningService.ItemQuantity("espresso", 1));
        repo.fail = true;
        assertThrows(UncheckedIOException.class, () -> service.createOrder(code, null, items, "", key, NOW));
        assertTrue(service.getVisit(code, NOW).visit().getOrders().isEmpty());
        repo.fail = false;
        assertEquals(1, service.createOrder(code, null, items, "", key, NOW).visit().getOrders().size());
    }
}
