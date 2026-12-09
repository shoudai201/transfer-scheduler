package com.example.transfer.repository;

import com.example.transfer.domain.TransferReservation;
import com.example.transfer.domain.TransferStatus;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.persistence.EntityManager;
import jakarta.persistence.LockModeType;
import jakarta.persistence.TypedQuery;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

@ApplicationScoped
public class TransferReservationRepository extends JpaRepository {

    /** 一覧・検索の条件。null の項目は条件にしない。 */
    public record Criteria(Collection<TransferStatus> statuses, LocalDate scheduledFrom, LocalDate scheduledTo,
                           String fromAccountNumber, String createdBy) {

        public static Criteria empty() {
            return new Criteria(null, null, null, null, null);
        }
    }

    protected TransferReservationRepository() {
    }

    public TransferReservationRepository(EntityManager em) {
        super(em);
    }

    public void persist(TransferReservation reservation) {
        em.persist(reservation);
    }

    public Optional<TransferReservation> find(long id) {
        Optional<TransferReservation> found = em.createQuery("""
                        select r from TransferReservation r join fetch r.fromAccount
                         where r.reservationId = :id""", TransferReservation.class)
                .setParameter("id", id)
                .getResultStream().findFirst();
        // 振込元口座の顧客も読んでおく（JPA 準拠モードでは fetch join に別名を付けられないため）
        found.ifPresent(r -> r.getFromAccount().getCustomer().getName());
        return found;
    }

    /** 実行時の読み直し。楽観ロックの version 検査を確実に行う。 */
    public Optional<TransferReservation> findForUpdate(long id) {
        return Optional.ofNullable(em.find(TransferReservation.class, id, LockModeType.OPTIMISTIC));
    }

    public List<TransferReservation> search(Criteria c, int offset, int limit) {
        Map<String, Object> params = new HashMap<>();
        String where = where(c, params);
        TypedQuery<TransferReservation> q = em.createQuery(
                "select r from TransferReservation r join fetch r.fromAccount where 1 = 1" + where
                        + " order by r.scheduledDate, r.reservationId", TransferReservation.class);
        params.forEach(q::setParameter);
        return q.setFirstResult(offset).setMaxResults(limit).getResultList();
    }

    public long count(Criteria c) {
        Map<String, Object> params = new HashMap<>();
        String where = where(c, params);
        TypedQuery<Long> q = em.createQuery(
                "select count(r) from TransferReservation r where 1 = 1" + where, Long.class);
        params.forEach(q::setParameter);
        return q.getSingleResult();
    }

    private static String where(Criteria c, Map<String, Object> params) {
        List<String> conds = new ArrayList<>();
        if (c.statuses() != null && !c.statuses().isEmpty()) {
            conds.add("r.status in :statuses");
            params.put("statuses", c.statuses());
        }
        if (c.scheduledFrom() != null) {
            conds.add("r.scheduledDate >= :from");
            params.put("from", c.scheduledFrom());
        }
        if (c.scheduledTo() != null) {
            conds.add("r.scheduledDate <= :to");
            params.put("to", c.scheduledTo());
        }
        if (c.fromAccountNumber() != null) {
            conds.add("r.fromAccount.accountNumber = :number");
            params.put("number", c.fromAccountNumber());
        }
        if (c.createdBy() != null) {
            conds.add("r.createdBy = :createdBy");
            params.put("createdBy", c.createdBy());
        }
        return conds.isEmpty() ? "" : " and " + String.join(" and ", conds);
    }

    /** 承認待ち一覧（実行予定日・予約ID の昇順）。 */
    public List<TransferReservation> findPendingApproval() {
        return em.createQuery("""
                        select r from TransferReservation r join fetch r.fromAccount
                         where r.status = :status order by r.scheduledDate, r.reservationId""",
                        TransferReservation.class)
                .setParameter("status", TransferStatus.PENDING_APPROVAL)
                .getResultList();
    }

    /** 口座の未実行予約（承認待ち・承認済）。 */
    public List<TransferReservation> findUnexecutedByAccount(long accountId) {
        return em.createQuery("""
                        select r from TransferReservation r
                         where r.fromAccount.accountId = :aid and r.status in :statuses
                         order by r.scheduledDate, r.reservationId""", TransferReservation.class)
                .setParameter("aid", accountId)
                .setParameter("statuses", List.of(TransferStatus.PENDING_APPROVAL, TransferStatus.APPROVED))
                .getResultList();
    }

    /** 実行予定日が処理日以前の承認待ち（承認期限切れの対象）。 */
    public List<TransferReservation> findExpiredPending(LocalDate processDate) {
        return em.createQuery("""
                        select r from TransferReservation r
                         where r.status = :status and r.scheduledDate <= :date order by r.reservationId""",
                        TransferReservation.class)
                .setParameter("status", TransferStatus.PENDING_APPROVAL)
                .setParameter("date", processDate)
                .getResultList();
    }

    /** 処理日に実行する承認済予約の ID（予約ID の昇順。SPEC 5.6）。 */
    public List<Long> findExecutableIds(LocalDate processDate) {
        return em.createQuery("""
                        select r.reservationId from TransferReservation r
                         where r.status = :status and r.scheduledDate = :date order by r.reservationId""", Long.class)
                .setParameter("status", TransferStatus.APPROVED)
                .setParameter("date", processDate)
                .getResultList();
    }
}
