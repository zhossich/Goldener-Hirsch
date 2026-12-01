package com.goldenerhirsch.service;

import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.ZoneOffset;
import java.time.format.DateTimeParseException;

public final class ServiceTime {

    public static final int SITTING_MINUTES = 90;
    public static final int SLOT_STEP_MINUTES = 30;
    public static final int ADVANCE_DAYS = 60;
    public static final int OPEN_MINUTE = 12 * 60;  // 12:00
    public static final int LAST_MINUTE = 21 * 60;  // 21:00
    public static final ZoneOffset RESTAURANT_OFFSET = ZoneOffset.ofHours(5);

    private ServiceTime() {
    }

    public static int toMinutes(String time) {
        String[] parts = time.split(":");
        int hours = Integer.parseInt(parts[0]);
        int mins = Integer.parseInt(parts[1]);
        return hours * 60 + mins;
    }

    public static String toClock(int totalMinutes) {
        int hours = totalMinutes / 60;
        int mins = totalMinutes % 60;
        return String.format("%02d:%02d", hours, mins);
    }

    public static String untilTime(String arrivalTime) {
        return toClock(toMinutes(arrivalTime) + SITTING_MINUTES);
    }

    public static boolean isValidSlot(String date, String time, long nowEpochMs) {
        if (date == null || time == null || !time.matches("\\d{2}:\\d{2}")) {
            return false;
        }
        int slotMinute = toMinutes(time);
        if (slotMinute < OPEN_MINUTE || slotMinute > LAST_MINUTE || slotMinute % SLOT_STEP_MINUTES != 0) {
            return false;
        }
        LocalDate parsedDate;
        try {
            parsedDate = LocalDate.parse(date);
        } catch (DateTimeParseException ex) {
            return false;
        }
        LocalDateTime localNow = Instant.ofEpochMilli(nowEpochMs).atOffset(RESTAURANT_OFFSET).toLocalDateTime();
        LocalDate today = localNow.toLocalDate();
        if (parsedDate.isBefore(today) || parsedDate.isAfter(today.plusDays(ADVANCE_DAYS))) {
            return false;
        }
        if (parsedDate.isEqual(today)) {
            int currentFloorSlot = ((localNow.getHour() * 60 + localNow.getMinute()) / SLOT_STEP_MINUTES) * SLOT_STEP_MINUTES;
            return slotMinute >= currentFloorSlot;
        }
        return true;
    }

    public static long serviceStartEpochMs(String date, String time) {
        LocalDate d = LocalDate.parse(date);
        LocalTime t = LocalTime.parse(time);
        return LocalDateTime.of(d, t).toInstant(RESTAURANT_OFFSET).toEpochMilli();
    }
}