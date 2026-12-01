package com.goldenerhirsch.web;

import com.goldenerhirsch.exception.InvalidBookingException;
import com.goldenerhirsch.model.Order;
import com.goldenerhirsch.model.OrderItem;
import com.goldenerhirsch.model.SeatStatus;
import com.goldenerhirsch.model.Visit;
import com.goldenerhirsch.service.DiningService.ItemQuantity;
import com.goldenerhirsch.service.DiningService.Place;
import com.goldenerhirsch.service.ServiceTime;
import com.goldenerhirsch.service.VisitCard;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

// JSON атаулары React-тегі src/types.ts файлына сәйкес келеді.
final class ApiData {
    static String text(Map<?, ?> object, String key) {
        if (object.get(key) instanceof String value) {
            return value;
        }
        throw invalid(key);
    }

    private static int number(Map<?, ?> object, String key) {
        if (object.get(key) instanceof BigDecimal value) {
            try {
                return value.intValueExact();
            } catch (ArithmeticException ex) {
                throw invalid(key);
            }
        }
        throw invalid(key);
    }

    private static List<?> list(Map<?, ?> object, String key) {
        if (object.get(key) instanceof List<?> value) {
            return value;
        }
        throw invalid(key);
    }

    private static InvalidBookingException invalid(String key) {
        return new InvalidBookingException("Invalid or missing field: " + key);
    }

    static Place place(Map<?, ?> body) {
        List<String> seats = new ArrayList<>();
        for (Object value : list(body, "seats")) {
            if (!(value instanceof String id)) {
                throw invalid("seats");
            }
            seats.add(id);
        }
        return new Place(text(body, "date"), text(body, "time"), seats, number(body, "party"));
    }

    static List<ItemQuantity> items(Map<?, ?> body) {
        List<ItemQuantity> result = new ArrayList<>();
        for (Object value : list(body, "items")) {
            if (!(value instanceof Map<?, ?> item)) {
                throw invalid("items");
            }
            result.add(new ItemQuantity(text(item, "id"), number(item, "quantity")));
        }
        return result;
    }

    static Map<String, Object> availability(String date, String time, Map<String, SeatStatus> status) {
        Map<String, String> seats = new LinkedHashMap<>();
        status.forEach((id, state) -> seats.put(id, state.name().toLowerCase(Locale.ROOT)));
        return Map.of("date", date, "time", time, "seats", seats, "demo", true);
    }

    static Map<String, Object> visit(VisitCard card) {
        Visit v = card.visit();
        Map<String, Object> result = new LinkedHashMap<>();
        result.put("code", v.getCode());
        result.put("name", v.getGuestName());
        result.put("date", v.getServiceDate());
        result.put("time", v.getArrivalTime());
        result.put("until", ServiceTime.untilTime(v.getArrivalTime()));
        result.put("seats", v.getSeatIds());
        result.put("party", v.getPartySize());
        result.put("table", v.getTableId());
        result.put("kind", v.getKind());
        result.put("expired", card.expired());
        result.put("demo", true);
        List<Map<String, Object>> orders = new ArrayList<>();
        // Ең соңғы тапсырыс экранда бірінші көрсетіледі.
        for (Order order : v.getOrders().reversed()) {
            List<Map<String, Object>> items = new ArrayList<>();
            for (OrderItem item : order.items()) {
                items.add(Map.of("id", item.dishId(), "name", item.dishName(),
                        "quantity", item.quantity(), "price", item.unitPriceCents()));
            }
            orders.add(Map.of("code", order.code(), "items", items, "instructions", order.instructions(),
                    "total", order.totalCents(), "createdAt", order.createdAtEpochMs(),
                    "status", card.statusOf(order).label()));
        }
        result.put("orders", orders);
        return result;
    }
}
