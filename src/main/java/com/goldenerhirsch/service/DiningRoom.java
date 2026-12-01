package com.goldenerhirsch.service;

import com.goldenerhirsch.model.DiningTable;
import com.goldenerhirsch.model.Seat;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

public class DiningRoom {
    private final List<DiningTable> tables = List.of(
            table(1, "The reading table", 4),
            table(2, "The staircase alcove", 2),
            table(3, "The window table", 3));

    private static DiningTable table(int id, String name, int capacity) {
        List<Seat> seats = new ArrayList<>();
        for (int number = 1; number <= capacity; number++) {
            seats.add(new Seat(id + "-" + number, id, number));
        }
        return new DiningTable(id, name, seats);
    }

    public List<DiningTable> getTables() {
        return tables;
    }

    public boolean isValidAdjacentBlock(List<String> seatIds) {
        if (seatIds == null || seatIds.isEmpty()) {
            return false;
        }
        Set<String> selected = new HashSet<>(seatIds);
        if (selected.size() != seatIds.size()) {
            return false; // 1-1 екі рет таңдалса, бұл екі қонаққа екі бөлек орын бермейді.
        }
        for (DiningTable table : tables) {
            int count = selected.size();
            if (count > table.capacity()) {
                continue;
            }
            for (int start = 0; start < table.capacity(); start++) {
                int run = 0;
                // % соңғы орыннан кейін бірінші орынға қайтарады. Сондықтан 1-4 пен 1-1 көрші.
                while (run < count && selected.contains(table.seats().get((start + run) % table.capacity()).id())) {
                    run++;
                }
                if (run == count) {
                    return true;
                }
            }
        }
        return false;
    }
}
