package com.goldenerhirsch.service;

import com.goldenerhirsch.model.DiningTable;
import com.goldenerhirsch.model.Seat;
import com.goldenerhirsch.model.SeatStatus;
import com.goldenerhirsch.model.Visit;

import java.time.LocalDate;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

final class RoomAvailability {
    // Сайт үлгісіндегі төрт демо-бронь тек 2 және 3-үстелдерге қойылады.
    private static final List<String> DEMO_SEATS = List.of("2-1", "2-2", "3-1", "3-2", "3-3");
    private static final int[] DEMO_STARTS = {750, 900, 1080, 1200};

    static Map<String, SeatStatus> forSlot(DiningRoom room, List<Visit> visits, String date, String time, long now) {
        Map<String, SeatStatus> result = new LinkedHashMap<>();
        for (DiningTable table : room.getTables()) {
            for (Seat seat : table.seats()) {
                result.put(seat.id(), SeatStatus.AVAILABLE);
            }
        }
        long requested = ServiceTime.serviceStartEpochMs(date, time);
        long dayNumber = LocalDate.parse(date).toEpochDay();
        for (int i = 0; i < DEMO_STARTS.length; i++) {
            int index = Math.floorMod(dayNumber + i * 3, DEMO_SEATS.size());
            long start = ServiceTime.serviceStartEpochMs(date, ServiceTime.toClock(DEMO_STARTS[i]));
            mark(result, List.of(DEMO_SEATS.get(index)), start, requested, now);
        }
        for (Visit visit : visits) {
            long start = ServiceTime.serviceStartEpochMs(date, visit.getArrivalTime());
            mark(result, visit.getSeatIds(), start, requested, now);
        }
        return result;
    }

    private static void mark(Map<String, SeatStatus> result, List<String> ids, long start, long requested, long now) {
        long duration = ServiceTime.SITTING_MINUTES * 60_000L;
        // 14:00–15:30 пен 15:30–17:00 аралықтары түйіседі, бірақ қабаттаспайды.
        if (start >= requested + duration || requested >= start + duration) {
            return;
        }
        SeatStatus status = now >= start && now < start + duration ? SeatStatus.OCCUPIED : SeatStatus.RESERVED;
        for (String id : ids) {
            if (result.get(id) != SeatStatus.OCCUPIED) {
                result.put(id, status);
            }
        }
    }
}
