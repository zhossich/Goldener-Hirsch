package com.goldenerhirsch.service;

import com.goldenerhirsch.model.Order;
import com.goldenerhirsch.model.OrderItem;
import com.goldenerhirsch.model.Visit;

import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

public class DiningStatistics {
    public record DishSales(String id, int quantity) {
    }

    public long totalCents(Collection<Visit> visits) {
        // Бір визитте бірнеше тапсырыс болуы мүмкін. flatMap оларды бір ағынға жинайды.
        return visits.stream()
                .flatMap(visit -> visit.getOrders().stream())
                .mapToLong(Order::totalCents)
                .sum();
    }

    public List<DishSales> popularDishes(Collection<Visit> visits) {
        Map<String, Integer> quantities = visits.stream()
                .flatMap(visit -> visit.getOrders().stream())
                .flatMap(order -> order.items().stream())
                .collect(Collectors.groupingBy(OrderItem::dishId, Collectors.summingInt(OrderItem::quantity)));
        // Бір тағам екі тапсырыста 2 және 3 рет алынса, тізімге 5 порция болып кіреді.
        return quantities.entrySet().stream()
                .sorted(Map.Entry.<String, Integer>comparingByValue().reversed()
                        .thenComparing(Map.Entry.comparingByKey()))
                .map(entry -> new DishSales(entry.getKey(), entry.getValue()))
                .toList();
    }
}
