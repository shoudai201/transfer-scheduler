package com.example.transfer.repository;

import com.example.transfer.domain.AppSetting;
import com.example.transfer.domain.AppUser;
import com.example.transfer.domain.BusinessCalendarDay;
import com.example.transfer.domain.FeeCategory;
import com.example.transfer.domain.FeeMaster;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.persistence.EntityManager;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

/**
 * 小さなマスタ類（手数料・営業日カレンダー・設定値・利用者）の参照。
 */
@ApplicationScoped
public class MasterRepository extends JpaRepository {

    protected MasterRepository() {
    }

    public MasterRepository(EntityManager em) {
        super(em);
    }

    /** 基準日に有効な手数料行（区分ごとに valid_from が基準日以前で最新のもの）。 */
    public List<FeeMaster> findValidFees(FeeCategory category, LocalDate baseDate) {
        return em.createQuery("""
                        select f from FeeMaster f
                         where f.category = :cat and f.validFrom = (
                           select max(f2.validFrom) from FeeMaster f2
                            where f2.category = :cat and f2.validFrom <= :date)
                         order by f.minAmount""", FeeMaster.class)
                .setParameter("cat", category)
                .setParameter("date", baseDate)
                .getResultList();
    }

    public List<BusinessCalendarDay> findCalendar() {
        return em.createQuery("select d from BusinessCalendarDay d order by d.date", BusinessCalendarDay.class)
                .getResultList();
    }

    public Optional<String> findSetting(String key) {
        return Optional.ofNullable(em.find(AppSetting.class, key)).map(AppSetting::getValue);
    }

    public Optional<AppUser> findUser(String userId) {
        return Optional.ofNullable(em.find(AppUser.class, userId));
    }

    public List<AppUser> findUsers() {
        return em.createQuery("select u from AppUser u order by u.userId", AppUser.class).getResultList();
    }
}
