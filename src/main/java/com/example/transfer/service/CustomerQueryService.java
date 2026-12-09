package com.example.transfer.service;

import com.example.transfer.common.BusinessException;
import com.example.transfer.common.MessageId;
import com.example.transfer.domain.Account;
import com.example.transfer.domain.Customer;
import com.example.transfer.domain.TransactionHistory;
import com.example.transfer.repository.AccountRepository;
import com.example.transfer.repository.CustomerRepository;
import com.example.transfer.repository.TransactionHistoryRepository;
import jakarta.ejb.Stateless;
import jakarta.inject.Inject;

import java.util.List;

/** 顧客・口座の照会（SC03・SC04）。 */
@Stateless
public class CustomerQueryService {

    public static final int MAX_CUSTOMERS = 100;
    public static final int RECENT_TRANSACTIONS = 30;

    public record SearchResult(List<Customer> customers, boolean tooMany) {
    }

    public record AccountDetail(Account account, String customerName, List<TransactionHistory> recentTransactions) {
    }

    @Inject
    CustomerRepository customerRepository;
    @Inject
    AccountRepository accountRepository;
    @Inject
    TransactionHistoryRepository transactionRepository;

    public CustomerQueryService() {
    }

    /** テスト用。 */
    public CustomerQueryService(CustomerRepository customerRepository, AccountRepository accountRepository,
                                TransactionHistoryRepository transactionRepository) {
        this.customerRepository = customerRepository;
        this.accountRepository = accountRepository;
        this.transactionRepository = transactionRepository;
    }

    /**
     * 氏名カナ（部分一致）・口座番号（完全一致）・店番で検索する。いずれか 1 つ以上必須。最大 100 件。
     */
    public SearchResult search(String nameKana, String accountNumber, String branchCode) {
        String kana = blankToNull(nameKana);
        String number = blankToNull(accountNumber);
        String branch = blankToNull(branchCode);
        if (kana == null && number == null && branch == null) {
            throw new BusinessException(MessageId.SEARCH_CONDITION_REQUIRED);
        }
        List<Customer> found = customerRepository.search(kana, number, branch, MAX_CUSTOMERS + 1);
        boolean tooMany = found.size() > MAX_CUSTOMERS;
        return new SearchResult(tooMany ? found.subList(0, MAX_CUSTOMERS) : found, tooMany);
    }

    public AccountDetail accountDetail(long accountId) {
        Account account = accountRepository.findWithCustomer(accountId)
                .orElseThrow(() -> new BusinessException(MessageId.ACCOUNT_NOT_FOUND));
        return new AccountDetail(account, account.getCustomer().getName(),
                transactionRepository.findRecent(accountId, RECENT_TRANSACTIONS));
    }

    /** 振込元口座の表示用（SC05）。 */
    public Account findAccount(long accountId) {
        return accountRepository.findWithCustomer(accountId)
                .orElseThrow(() -> new BusinessException(MessageId.ACCOUNT_NOT_FOUND));
    }

    private static String blankToNull(String s) {
        return s == null || s.isBlank() ? null : s.strip();
    }
}
