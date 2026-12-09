package com.example.transfer.service;

import com.example.transfer.domain.Bank;
import com.example.transfer.domain.Branch;
import com.example.transfer.repository.BankRepository;
import jakarta.ejb.Stateless;
import jakarta.inject.Inject;

import java.util.List;
import java.util.Optional;

/** 銀行・支店マスタの照会。 */
@Stateless
public class BankQueryService {

    public static final int MAX_BANKS = 100;

    @Inject
    BankRepository bankRepository;

    public BankQueryService() {
    }

    public BankQueryService(BankRepository bankRepository) {
        this.bankRepository = bankRepository;
    }

    /** 銀行名・カナ・コードの部分一致。q が空なら全件（最大 100 件）。 */
    public List<Bank> searchBanks(String q) {
        return bankRepository.search(q == null || q.isBlank() ? null : q.strip(), MAX_BANKS);
    }

    public List<Branch> findBranches(String bankCode) {
        return bankRepository.findBranches(bankCode);
    }

    public Optional<Bank> findBank(String bankCode) {
        return bankRepository.find(bankCode);
    }

    public Optional<Branch> findBranch(String bankCode, String branchCode) {
        return bankRepository.findBranch(bankCode, branchCode);
    }
}
