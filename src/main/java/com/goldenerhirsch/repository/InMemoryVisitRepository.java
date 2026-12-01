package com.goldenerhirsch.repository;

import com.goldenerhirsch.model.Visit;

import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

public class InMemoryVisitRepository implements VisitRepository {
    private Map<String, Visit> byCode = new LinkedHashMap<>();

    public InMemoryVisitRepository() {
    }

    protected InMemoryVisitRepository(Collection<Visit> initial) {
        for (Visit visit : initial) {
            byCode.put(visit.getCode(), visit.copy());
        }
    }

    @Override
    public synchronized void save(Visit visit) {
        Map<String, Visit> next = new LinkedHashMap<>(byCode);
        next.put(visit.getCode(), visit.copy());
        // Файлдық нұсқада жазу осы жерде аяқталады. Қате шықса, бұрынғы byCode сақталады.
        persist(next.values());
        byCode = next;
    }

    protected void persist(Collection<Visit> visits) {
        // Жедел жадыға сақтау үшін сыртқы файл қажет емес.
    }

    @Override
    public synchronized Optional<Visit> findByCode(String code) {
        return Optional.ofNullable(byCode.get(code)).map(Visit::copy);
    }

    @Override
    public synchronized List<Visit> findByDate(String date) {
        return byCode.values().stream()
                .filter(visit -> visit.getServiceDate().equals(date))
                .map(Visit::copy)
                .toList();
    }

    @Override
    public synchronized List<Visit> findAll() {
        return byCode.values().stream().map(Visit::copy).toList();
    }
}
