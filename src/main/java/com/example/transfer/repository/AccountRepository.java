package com.example.transfer.repository;

import com.example.transfer.domain.Account;
import com.example.transfer.domain.AccountType;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.persistence.EntityManager;

import java.util.List;
import java.util.Optional;

@ApplicationScoped
public class AccountRepository extends JpaRepository {

    protected AccountRepository() {
    }

    public AccountRepository(EntityManager em) {
        super(em);
    }

    public Optional<Account> find(long accountId) {
        return Optional.ofNullable(em.find(Account.class, accountId));
    }

    /** 顧客も合わせて読む。 */
    public Optional<Account> findWithCustomer(long accountId) {
        return em.createQuery("select a from Account a join fetch a.customer where a.accountId = :id", Account.class)
                .setParameter("id", accountId)
                .getResultStream().findFirst();
    }

    public Optional<Account> findByNumber(String branchCode, AccountType type, String accountNumber) {
        return em.createQuery("""
                        select a from Account a join fetch a.customer
                         where a.branchCode = :branch and a.accountType = :type and a.accountNumber = :number""",
                        Account.class)
                .setParameter("branch", branchCode)
                .setParameter("type", type)
                .setParameter("number", accountNumber)
                .getResultStream().findFirst();
    }

    public List<Account> findByCustomer(long customerId) {
        return em.createQuery("""
                        select a from Account a where a.customer.customerId = :cid
                         order by a.branchCode, a.accountType, a.accountNumber""", Account.class)
                .setParameter("cid", customerId)
                .getResultList();
    }
}
