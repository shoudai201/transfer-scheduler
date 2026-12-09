package com.example.transfer.repository;

import com.example.transfer.domain.BatchRunHistory;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.persistence.EntityManager;

import java.util.List;
import java.util.Optional;

@ApplicationScoped
public class BatchRunHistoryRepository extends JpaRepository {

    protected BatchRunHistoryRepository() {
    }

    public BatchRunHistoryRepository(EntityManager em) {
        super(em);
    }

    public void persist(BatchRunHistory history) {
        em.persist(history);
    }

    public Optional<BatchRunHistory> find(long runId) {
        return Optional.ofNullable(em.find(BatchRunHistory.class, runId));
    }

    public List<BatchRunHistory> findRecent(int maxResults) {
        return em.createQuery("select h from BatchRunHistory h order by h.startedAt desc, h.runId desc",
                        BatchRunHistory.class)
                .setMaxResults(maxResults)
                .getResultList();
    }
}
