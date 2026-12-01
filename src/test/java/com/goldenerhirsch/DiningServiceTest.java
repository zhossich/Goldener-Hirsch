package com.goldenerhirsch;

import com.goldenerhirsch.exception.InvalidBookingException;
import com.goldenerhirsch.exception.SeatConflictException;
import com.goldenerhirsch.exception.VisitNotFoundException;
import com.goldenerhirsch.model.Order;
import com.goldenerhirsch.model.OrderStatus;
import com.goldenerhirsch.model.SeatStatus;
import com.goldenerhirsch.repository.InMemoryVisitRepository;
import com.goldenerhirsch.service.*;
import com.goldenerhirsch.service.DiningService.ItemQuantity;
import com.goldenerhirsch.service.DiningService.Place;
import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.Callable;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.Executors;

import static org.junit.jupiter.api.Assertions.*;

class DiningServiceTest {
    private static final long NOW = Instant.parse("2031-04-12T08:10:00Z").toEpochMilli();
    private static final String DATE = "2031-04-13";
    private final InMemoryVisitRepository repo = new InMemoryVisitRepository();
    private final MenuCatalog menu = new MenuCatalog();
    private final DiningService service = new DiningService(repo, menu);
    private final Place place = new Place(DATE, "14:00", List.of("1-4", "1-1"), 2);

    private static String key() {
        return UUID.randomUUID().toString();
    }

    private VisitCard reserve(Place selected, String id) {
        return service.createReservation(selected, "Sample Guest", "guest@example.test", id, NOW);
    }

    private VisitCard order(String code, String id, long now) {
        return service.createOrder(code, null, List.of(new ItemQuantity("hirschruecken", 2)), "No salt", id, now);
    }

    @Test
    void adjacentSeatsWrapAroundButCannotJumpBetweenTables() {
        DiningRoom room = new DiningRoom();
        assertTrue(room.isValidAdjacentBlock(List.of("1-4", "1-1")));
        assertTrue(room.isValidAdjacentBlock(List.of("1-1", "1-4", "1-3")));
        assertFalse(room.isValidAdjacentBlock(List.of("1-1", "1-3")));
        assertFalse(room.isValidAdjacentBlock(List.of("1-1", "2-1")));
        assertFalse(room.isValidAdjacentBlock(List.of("1-1", "1-1")));
        assertFalse(room.isValidAdjacentBlock(List.of("5-1")));
    }

    @Test
    void slotUsesRestaurantTimeAndSixtyDayLimit() {
        assertTrue(ServiceTime.isValidSlot("2031-04-12", "13:00", NOW));
        assertFalse(ServiceTime.isValidSlot("2031-04-12", "12:30", NOW));
        assertTrue(ServiceTime.isValidSlot("2031-06-11", "21:00", NOW));
        assertFalse(ServiceTime.isValidSlot("2031-06-12", "12:00", NOW));
        assertFalse(ServiceTime.isValidSlot("2031-04-31", "12:00", NOW));
        assertFalse(ServiceTime.isValidSlot(DATE, "12:60", NOW));
        assertFalse(ServiceTime.isValidSlot(DATE, "12:15", NOW));
        assertFalse(ServiceTime.isValidSlot(DATE, "21:30", NOW));
        assertEquals("22:30", ServiceTime.untilTime("21:00"));
    }

    @Test
    void reservationGetsReferenceAndCanBeLookedUp() {
        var visit = reserve(place, key()).visit();
        assertTrue(visit.getCode().matches("GH-(?:[A-Z2-9]{4}-){3}[A-Z2-9]{4}"));
        assertEquals(2, visit.getPartySize());
        assertEquals(place.seats(), service.getVisit(visit.getCode(), NOW).visit().getSeatIds());
        assertEquals(9, service.getAvailability(DATE, "14:00", NOW).size());
    }

    @Test
    void badEmailTimeAndGroupAreRejectedBeforeSaving() {
        assertThrows(InvalidBookingException.class,
                () -> service.createReservation(place, "Guest", "bad@", key(), NOW));
        assertThrows(InvalidBookingException.class,
                () -> reserve(new Place(DATE, "12:60", place.seats(), 2), key()));
        assertThrows(InvalidBookingException.class,
                () -> reserve(new Place(DATE, "14:00", List.of("1-1", "1-3"), 2), key()));
        assertThrows(InvalidBookingException.class,
                () -> reserve(new Place(DATE, "14:00", place.seats(), 3), key()));
        assertTrue(repo.findAll().isEmpty());
    }

    @Test
    void overlappingSittingsConflictInBothDirectionsButBoundaryIsFree() {
        reserve(place, key());
        for (String time : List.of("13:00", "13:30", "14:00", "14:30", "15:00")) {
            assertThrows(SeatConflictException.class, () -> reserve(new Place(DATE, time, place.seats(), 2), key()));
        }
        assertDoesNotThrow(() -> reserve(new Place(DATE, "15:30", place.seats(), 2), key()));
        assertDoesNotThrow(() -> reserve(new Place("2031-04-14", "14:00", place.seats(), 2), key()));
    }

    @Test
    void simultaneousReservationsAllowExactlyOneParty() throws Exception {
        CountDownLatch start = new CountDownLatch(1);
        Callable<Boolean> book = () -> {
            start.await();
            try {
                reserve(place, key());
                return true;
            } catch (SeatConflictException ex) {
                return false;
            }
        };
        try (var pool = Executors.newFixedThreadPool(2)) {
            var first = pool.submit(book);
            var second = pool.submit(book);
            start.countDown();
            assertNotEquals(first.get(), second.get());
        }
        assertEquals(1, repo.findAll().size());
    }

    @Test
    void repeatedReservationReturnsSameVisitAndChangedRequestConflicts() {
        String id = key();
        var first = reserve(place, id);
        assertEquals(first.visit().getCode(), reserve(place, id).visit().getCode());
        assertThrows(SeatConflictException.class, () -> service.createReservation(place,
                "Another Guest", "guest@example.test", id, NOW));
        assertEquals(1, repo.findAll().size());
    }

    @Test
    void occupiedAndReservedDependOnActualArrival() {
        reserve(place, key());
        assertEquals(SeatStatus.RESERVED, service.getAvailability(DATE, "14:00", NOW).get("1-4"));
        long start = ServiceTime.serviceStartEpochMs(DATE, "14:00");
        assertEquals(SeatStatus.OCCUPIED, service.getAvailability(DATE, "14:00", start).get("1-4"));
        assertEquals(SeatStatus.AVAILABLE, service.getAvailability(DATE, "15:30", start).get("1-4"));
    }

    @Test
    void orderUsesMenuPriceAndKeepsOneOrderOnRetry() {
        String code = reserve(place, key()).visit().getCode();
        String id = key();
        Order order = order(code, id, NOW).visit().getOrders().getFirst();
        assertEquals(10_400, order.totalCents()); // 2 × 5200 цент.
        assertEquals(1, order(code, id, NOW).visit().getOrders().size());
        assertThrows(SeatConflictException.class, () -> service.createOrder(code, null,
                List.of(new ItemQuantity("espresso", 1)), "", id, NOW));
    }

    @Test
    void statusesChangeExactlyAtTwentyAndSeventySeconds() {
        String code = reserve(place, key()).visit().getCode();
        var preOrder = order(code, key(), NOW);
        Order order = preOrder.visit().getOrders().getFirst();
        long start = ServiceTime.serviceStartEpochMs(DATE, "14:00");
        assertEquals(OrderStatus.SCHEDULED, preOrder.statusOf(order));
        assertEquals(OrderStatus.RECEIVED, service.getVisit(code, start + 19_999).statusOf(order));
        assertEquals(OrderStatus.PREPARING, service.getVisit(code, start + 20_000).statusOf(order));
        assertEquals(OrderStatus.PREPARING, service.getVisit(code, start + 69_999).statusOf(order));
        assertEquals(OrderStatus.READY, service.getVisit(code, start + 70_000).statusOf(order));
        // Кешірек берілген екінші тапсырыс өз таймерін бастайды.
        var later = order(code, key(), start + 80_000);
        assertEquals(OrderStatus.RECEIVED, later.statusOf(later.visit().getOrders().getLast()));
    }

    @Test
    void expiredOrMissingVisitRejectsANewOrder() {
        assertThrows(VisitNotFoundException.class, () -> service.getVisit("GH-UNKNOWN", NOW));
        String code = reserve(place, key()).visit().getCode();
        long end = ServiceTime.serviceStartEpochMs(DATE, "15:30");
        assertTrue(service.getVisit(code, end).expired());
        assertThrows(InvalidBookingException.class, () -> order(code, key(), end));
    }

    @Test
    void failedWalkInDoesNotReserveAnyChair() {
        for (var items : List.of(List.of(new ItemQuantity("unknown", 1)),
                List.of(new ItemQuantity("espresso", 13)),
                List.of(new ItemQuantity("espresso", 2), new ItemQuantity("espresso", 1)))) {
            assertThrows(InvalidBookingException.class, () -> service.createOrder(null, place, items, "", key(), NOW));
        }
        assertThrows(InvalidBookingException.class, () -> service.createOrder(null, place,
                List.of(new ItemQuantity("espresso", 1)), "x".repeat(401), key(), NOW));
        assertTrue(repo.findAll().isEmpty());
        assertEquals(SeatStatus.AVAILABLE, service.getAvailability(DATE, "14:00", NOW).get("1-1"));
    }

    @Test
    void walkInOrderCreatesBothVisitAndOrderOnlyOnce() {
        String id = key();
        var items = List.of(new ItemQuantity("espresso", 3));
        var first = service.createOrder(null, place, items, "", id, NOW);
        var again = service.createOrder(null, place, items, "", id, NOW);
        assertEquals("walk-in", first.visit().getKind());
        assertEquals(first.visit().getCode(), again.visit().getCode());
        assertEquals(1, again.visit().getOrders().size());
        assertThrows(SeatConflictException.class, () -> reserve(place, key()));
    }

    @Test
    void statsCountPortionsAcrossOrdersAndMenuFiltersCategory() {
        String code = reserve(place, key()).visit().getCode();
        service.createOrder(code, null, List.of(new ItemQuantity("espresso", 3)), "", key(), NOW);
        service.createOrder(code, null, List.of(new ItemQuantity("espresso", 1),
                new ItemQuantity("earl-grey", 2)), "", key(), NOW);
        DiningStatistics stats = new DiningStatistics();
        assertEquals(3_800, stats.totalCents(repo.findAll()));
        assertEquals(List.of(new DiningStatistics.DishSales("espresso", 4),
                new DiningStatistics.DishSales("earl-grey", 2)), stats.popularDishes(repo.findAll()));
        assertEquals(24, menu.getAllDishes().size());
        assertEquals(3, menu.findByCategory("Suppen").size());
        assertTrue(menu.findByCategory("Missing").isEmpty());
    }
}
