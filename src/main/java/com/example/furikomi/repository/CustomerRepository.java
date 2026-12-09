package com.example.furikomi.repository;

import com.example.furikomi.domain.Customer;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.persistence.EntityManager;
import jakarta.persistence.TypedQuery;

import java.util.ArrayList;
import java.util.List;

@ApplicationScoped
public class CustomerRepository extends JpaRepository {

    protected CustomerRepository() {
    }

    public CustomerRepository(EntityManager em) {
        super(em);
    }

    /**
     * 顧客を検索する（条件は AND。null の条件は使わない）。口座も合わせて読む。
     *
     * @param nameKana      氏名カナ（部分一致）
     * @param accountNumber 口座番号（完全一致）
     * @param branchCode    店番（完全一致）
     * @param maxResults    最大件数
     */
    public List<Customer> search(String nameKana, String accountNumber, String branchCode, int maxResults) {
        StringBuilder jpql = new StringBuilder("select c.customerId from Customer c where 1 = 1");
        List<Object[]> params = new ArrayList<>();
        if (nameKana != null) {
            jpql.append(" and c.nameKana like :kana escape '\\'");
            params.add(new Object[]{"kana", likeContains(nameKana)});
        }
        if (accountNumber != null) {
            jpql.append(" and exists (select 1 from Account a where a.customer = c and a.accountNumber = :number)");
            params.add(new Object[]{"number", accountNumber});
        }
        if (branchCode != null) {
            jpql.append(" and exists (select 1 from Account a2 where a2.customer = c and a2.branchCode = :branch)");
            params.add(new Object[]{"branch", branchCode});
        }
        jpql.append(" order by c.customerId");
        TypedQuery<Long> idQuery = em.createQuery(jpql.toString(), Long.class).setMaxResults(maxResults);
        for (Object[] p : params) {
            idQuery.setParameter((String) p[0], p[1]);
        }
        List<Long> ids = idQuery.getResultList();
        if (ids.isEmpty()) {
            return List.of();
        }
        return em.createQuery("""
                        select distinct c from Customer c left join fetch c.accounts
                         where c.customerId in :ids order by c.customerId""", Customer.class)
                .setParameter("ids", ids)
                .getResultList();
    }
}
