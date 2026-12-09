package com.example.furikomi.repository;

import com.example.furikomi.domain.TransactionHistory;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.persistence.EntityManager;

import java.time.OffsetDateTime;
import java.util.List;

@ApplicationScoped
public class TransactionHistoryRepository extends JpaRepository {

    protected TransactionHistoryRepository() {
    }

    public TransactionHistoryRepository(EntityManager em) {
        super(em);
    }

    public void persist(TransactionHistory history) {
        em.persist(history);
    }

    /** 直近の取引（新しい順）。 */
    public List<TransactionHistory> findRecent(long accountId, int maxResults) {
        return em.createQuery("""
                        select t from TransactionHistory t where t.account.accountId = :aid
                         order by t.transactedAt desc, t.transactionId desc""", TransactionHistory.class)
                .setParameter("aid", accountId)
                .setMaxResults(maxResults)
                .getResultList();
    }

    /** 期間内の取引（古い順）。from 以上 to 未満。 */
    public List<TransactionHistory> findByPeriod(long accountId, OffsetDateTime from, OffsetDateTime toExclusive) {
        return em.createQuery("""
                        select t from TransactionHistory t where t.account.accountId = :aid
                         and t.transactedAt >= :from and t.transactedAt < :to
                         order by t.transactedAt, t.transactionId""", TransactionHistory.class)
                .setParameter("aid", accountId)
                .setParameter("from", from)
                .setParameter("to", toExclusive)
                .getResultList();
    }

    public List<TransactionHistory> findByReservation(long reservationId) {
        return em.createQuery("""
                        select t from TransactionHistory t where t.reservationId = :rid order by t.transactionId""",
                        TransactionHistory.class)
                .setParameter("rid", reservationId)
                .getResultList();
    }
}
