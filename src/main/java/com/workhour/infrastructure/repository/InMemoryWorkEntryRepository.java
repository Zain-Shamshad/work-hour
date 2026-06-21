package com.workhour.infrastructure.repository;

import com.workhour.application.repository.WorkEntryRepository;
import com.workhour.domain.model.WorkEntry;

import java.time.LocalDate;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ConcurrentMap;

public final class InMemoryWorkEntryRepository implements WorkEntryRepository {

    private final ConcurrentMap<UUID, WorkEntry> entries = new ConcurrentHashMap<>();

    @Override
    public Optional<WorkEntry> findById(UUID id) {
        return Optional.ofNullable(entries.get(id));
    }

    @Override
    public Optional<WorkEntry> findByWorkDate(LocalDate workDate) {
        return entries.values()
                .stream()
                .filter(entry -> entry.workDate().equals(workDate))
                .findFirst();
    }

    @Override
    public List<WorkEntry> findBetween(LocalDate startDate, LocalDate endDate) {
        return entries.values()
                .stream()
                .filter(entry -> !entry.workDate().isBefore(startDate))
                .filter(entry -> !entry.workDate().isAfter(endDate))
                .sorted(Comparator.comparing(WorkEntry::workDate))
                .toList();
    }

    @Override
    public void save(WorkEntry workEntry) {
        entries.put(workEntry.id(), workEntry);
    }
}
