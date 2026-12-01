package com.goldenerhirsch.model;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

public class Visit {
    private final String code;
    private final String guestName;
    private final String email;
    private final String serviceDate;
    private final String arrivalTime;
    private final List<String> seatIds;
    private final int tableId;
    private final String kind;
    private final long createdAtEpochMs;
    private final List<Order> orders = new ArrayList<>();
    // Бір сұрау қайта жіберілсе, оның бастапқы дерегін осы жерден салыстырамыз.
    private final Map<String, List<String>> requests = new LinkedHashMap<>();

    public Visit(String code, String guestName, String email, String serviceDate, String arrivalTime, List<String> seatIds, int tableId, String kind, long createdAtEpochMs) {
        if (code == null || code.isBlank()) {
            throw new IllegalArgumentException("Visit code must not be blank");
        }
        if (guestName == null || guestName.isBlank()) {
            throw new IllegalArgumentException("Guest name must not be blank");
        }
        this.code = code;
        this.guestName = guestName.trim();
        this.email = (email == null) ? "" : email.trim();
        this.serviceDate = serviceDate;
        this.arrivalTime = arrivalTime;
        this.seatIds = List.copyOf(seatIds);
        this.tableId = tableId;
        this.kind = kind;
        this.createdAtEpochMs = createdAtEpochMs;
    }

    public String getCode() {
        return code;
    }

    public String getGuestName() {
        return guestName;
    }

    public String getEmail() {
        return email;
    }

    public String getServiceDate() {
        return serviceDate;
    }

    public String getArrivalTime() {
        return arrivalTime;
    }

    public List<String> getSeatIds() {
        return seatIds;
    }

    public int getTableId() {
        return tableId;
    }

    public String getKind() {
        return kind;
    }

    public long getCreatedAtEpochMs() {
        return createdAtEpochMs;
    }

    public List<Order> getOrders() {
        return List.copyOf(orders);
    }

    public int getPartySize() {
        return seatIds.size();
    }

    public Map<String, List<String>> getRequests() {
        return Map.copyOf(requests);
    }

    public void rememberRequest(String key, List<String> fields) {
        requests.put(key, List.copyOf(fields));
    }

    // Тапсырысты көшірмеге қосамыз. Файлға жазу сәтсіз болса, сақталған визит өзгермейді.
    public Visit copy() {
        Visit copy = new Visit(code, guestName, email, serviceDate, arrivalTime,
                seatIds, tableId, kind, createdAtEpochMs);
        copy.orders.addAll(orders);
        copy.requests.putAll(requests);
        return copy;
    }

    public void addOrder(Order order) {
        if (order == null || !order.visitCode().equals(this.code)) {
            throw new IllegalArgumentException("Order does not belong to this visit");
        }
        orders.add(order);
    }
}
