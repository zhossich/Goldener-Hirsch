package com.goldenerhirsch.service;

import com.goldenerhirsch.model.Order;
import com.goldenerhirsch.model.OrderStatus;
import com.goldenerhirsch.model.Visit;

// Есептеу сәтін параметрмен береміз. Сол броньды тестте әртүрлі уақытта тексере аламыз.
public record VisitCard(Visit visit, long now) {
    private long start() {
        return ServiceTime.serviceStartEpochMs(visit.getServiceDate(), visit.getArrivalTime());
    }

    public boolean expired() {
        return now >= start() + ServiceTime.SITTING_MINUTES * 60_000L;
    }

    public OrderStatus statusOf(Order order) {
        long start = start();
        if (now < start) {
            return OrderStatus.SCHEDULED;
        }
        // 14:00 броньға 14:15-те тапсырыс берілсе, асүй таймері 14:15-тен басталады.
        long elapsed = now - Math.max(start, order.createdAtEpochMs());
        if (elapsed < 20_000) {
            return OrderStatus.RECEIVED;
        }
        if (elapsed < 70_000) {
            return OrderStatus.PREPARING;
        }
        return OrderStatus.READY;
    }
}
