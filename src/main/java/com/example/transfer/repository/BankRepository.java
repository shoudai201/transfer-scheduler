package com.example.transfer.repository;

import com.example.transfer.domain.Bank;
import com.example.transfer.domain.Branch;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.persistence.EntityManager;

import java.util.List;
import java.util.Optional;

@ApplicationScoped
public class BankRepository extends JpaRepository {

    protected BankRepository() {
    }

    public BankRepository(EntityManager em) {
        super(em);
    }

    public Optional<Bank> find(String bankCode) {
        return Optional.ofNullable(em.find(Bank.class, bankCode));
    }

    /** 銀行名・銀行名カナ・銀行コードの部分一致。q が null なら全件。 */
    public List<Bank> search(String q, int maxResults) {
        if (q == null) {
            return em.createQuery("select b from Bank b order by b.bankCode", Bank.class)
                    .setMaxResults(maxResults).getResultList();
        }
        return em.createQuery("""
                        select b from Bank b
                         where b.bankName like :q escape '\\' or b.bankNameKana like :q escape '\\'
                            or b.bankCode like :q escape '\\'
                         order by b.bankCode""", Bank.class)
                .setParameter("q", likeContains(q))
                .setMaxResults(maxResults)
                .getResultList();
    }

    public List<Branch> findBranches(String bankCode) {
        return em.createQuery("select br from Branch br where br.key.bankCode = :bank order by br.key.branchCode",
                        Branch.class)
                .setParameter("bank", bankCode)
                .getResultList();
    }

    public Optional<Branch> findBranch(String bankCode, String branchCode) {
        return Optional.ofNullable(em.find(Branch.class, new Branch.Key(bankCode, branchCode)));
    }

    public Optional<Bank> findOwnBank() {
        return em.createQuery("select b from Bank b where b.ownBank = true", Bank.class)
                .getResultStream().findFirst();
    }
}
