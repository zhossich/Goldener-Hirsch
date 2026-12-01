package com.goldenerhirsch.service;

import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.ZoneOffset;
import java.time.format.DateTimeParseException;
import java.util.Locale;

public final class ServiceTime {
    public static final int SITTING_MINUTES = 90;
    public static final int SLOT_STEP_MINUTES = 30;
    public static final int ADVANCE_DAYS = 60;
    public static final int OPEN_MINUTE = 12 * 60;
    public static final int LAST_MINUTE = 21 * 60;
    public static final ZoneOffset RESTAURANT_OFFSET = ZoneOffset.ofHours(5);

    private ServiceTime() {
    }

    public static int toMinutes(String time) {
        LocalTime clock = LocalTime.parse(time);
        return clock.getHour() * 60 + clock.getMinute();
    }

    public static String toClock(int totalMinutes) {
        return String.format(Locale.ROOT, "%02d:%02d", totalMinutes / 60, totalMinutes % 60);
    }

    // Соңғы бронь 21:00-де басталса, қонақ 22:30-ға дейін отырады.
    public static String untilTime(String arrivalTime) {
        return toClock(toMinutes(arrivalTime) + SITTING_MINUTES);
    }

    public static boolean isValidSlot(String date, String time, long nowEpochMs) {
        if (date == null || time == null || !date.matches("[0-9]{4}-[0-9]{2}-[0-9]{2}")
                || !time.matches("[0-9]{2}:[0-9]{2}")) {
            return false;
        }
        LocalDate day;
        int minute;
        try {
            day = LocalDate.parse(date);
            minute = toMinutes(time);
        } catch (DateTimeParseException ex) {
            // 31 сәуір немесе 12:60 келсе, мұндай күнді не уақытты қабылдамаймыз.
            return false;
        }
        if (minute < OPEN_MINUTE || minute > LAST_MINUTE || minute % SLOT_STEP_MINUTES != 0) {
            return false;
        }
        var localNow = Instant.ofEpochMilli(nowEpochMs).atOffset(RESTAURANT_OFFSET);
        LocalDate today = localNow.toLocalDate();
        if (day.isBefore(today) || day.isAfter(today.plusDays(ADVANCE_DAYS))) {
            return false;
        }
        // Қазір 13:10 болса, ағымдағы 13:00 слоты ашық, ал 12:30 өтіп кетті.
        int nowMinutes = localNow.getHour() * 60 + localNow.getMinute();
        int currentSlot = nowMinutes - nowMinutes % SLOT_STEP_MINUTES;
        return day.isAfter(today) || minute >= currentSlot;
    }

    public static long serviceStartEpochMs(String date, String time) {
        LocalDateTime start = LocalDateTime.of(LocalDate.parse(date), LocalTime.parse(time));
        return start.toInstant(RESTAURANT_OFFSET).toEpochMilli();
    }
}
