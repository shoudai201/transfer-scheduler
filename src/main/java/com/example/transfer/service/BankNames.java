package com.example.transfer.service;

import com.example.transfer.domain.Bank;
import com.example.transfer.domain.Branch;
import com.example.transfer.repository.BankRepository;

import java.util.HashMap;
import java.util.Map;

/** 1 回の処理の中で銀行名・支店名を引くための小さなキャッシュ（予約の表示用）。 */
final class BankNames {

    private final BankRepository repository;
    private final Map<String, String> bankNames = new HashMap<>();
    private final Map<String, String> branchNames = new HashMap<>();

    BankNames(BankRepository repository) {
        this.repository = repository;
    }

    String bankName(String bankCode) {
        return bankNames.computeIfAbsent(bankCode,
                c -> repository.find(c).map(Bank::getBankName).orElse("（不明な銀行）"));
    }

    String branchName(String bankCode, String branchCode) {
        return branchNames.computeIfAbsent(bankCode + "-" + branchCode,
                k -> repository.findBranch(bankCode, branchCode).map(Branch::getBranchName).orElse("（不明な支店）"));
    }
}
