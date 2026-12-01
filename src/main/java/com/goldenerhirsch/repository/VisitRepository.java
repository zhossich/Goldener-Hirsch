package com.goldenerhirsch.repository;

import com.goldenerhirsch.model.Visit;

import java.util.List;
import java.util.Optional;

// Сервис осы төрт әдісті шақырады. Сақтау тәсілін Main таңдайды.
public interface VisitRepository {
    void save(Visit visit);
    Optional<Visit> findByCode(String code);
    List<Visit> findByDate(String serviceDate);
    List<Visit> findAll();
}
