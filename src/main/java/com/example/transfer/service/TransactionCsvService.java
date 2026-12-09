package com.example.transfer.service;

import com.example.transfer.common.AuditAction;
import com.example.transfer.common.AuditLogger;
import com.example.transfer.common.BusinessException;
import com.example.transfer.common.Masking;
import com.example.transfer.common.MessageId;
import com.example.transfer.common.Operator;
import com.example.transfer.common.SystemClock;
import com.example.transfer.domain.Account;
import com.example.transfer.domain.AccountType;
import com.example.transfer.repository.AccountRepository;
import com.example.transfer.repository.TransactionHistoryRepository;
import jakarta.ejb.Stateless;
import jakarta.inject.Inject;

import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.time.temporal.ChronoUnit;

/** 取引明細 CSV 出力（SC11、SPEC 7章）。 */
@Stateless
public class TransactionCsvService {

    public static final int MAX_PERIOD_DAYS = 93;
    private static final DateTimeFormatter YYYYMMDD = DateTimeFormatter.BASIC_ISO_DATE;

    public record CsvFile(String fileName, byte[] content) {
    }

    @Inject
    AccountRepository accountRepository;
    @Inject
    TransactionHistoryRepository transactionRepository;
    @Inject
    AuditLogger auditLogger;

    public TransactionCsvService() {
    }

    /** テスト用。 */
    public TransactionCsvService(AccountRepository accountRepository, TransactionHistoryRepository transactionRepository,
                                 AuditLogger auditLogger) {
        this.accountRepository = accountRepository;
        this.transactionRepository = transactionRepository;
        this.auditLogger = auditLogger;
    }

    /**
     * 口座（店番・科目・口座番号）と期間（開始日〜終了日、両端を含む最大 93 日）で取引明細を CSV にする。
     */
    public CsvFile export(String branchCode, AccountType type, String accountNumber, LocalDate from, LocalDate to,
                          Operator operator) {
        if (from == null || to == null || from.isAfter(to)) {
            throw BusinessException.ofField("from", MessageId.CSV_PERIOD_INVALID);
        }
        if (ChronoUnit.DAYS.between(from, to) + 1 > MAX_PERIOD_DAYS) {
            throw BusinessException.ofField("to", MessageId.CSV_PERIOD_TOO_LONG, MAX_PERIOD_DAYS);
        }
        if (branchCode == null || type == null || accountNumber == null) {
            throw BusinessException.ofField("accountNumber", MessageId.ACCOUNT_NOT_FOUND);
        }
        Account account = accountRepository.findByNumber(branchCode.strip(), type, accountNumber.strip())
                .orElseThrow(() -> BusinessException.ofField("accountNumber", MessageId.ACCOUNT_NOT_FOUND));

        String csv = TransactionCsvFormatter.format(transactionRepository.findByPeriod(account.getAccountId(),
                from.atStartOfDay(SystemClock.ZONE).toOffsetDateTime(),
                to.plusDays(1).atStartOfDay(SystemClock.ZONE).toOffsetDateTime()));
        String fileName = "torihiki_" + account.getAccountNumber() + "_" + from.format(YYYYMMDD) + "_"
                + to.format(YYYYMMDD) + ".csv";

        auditLogger.record(operator.userId(), AuditAction.CSV_EXPORT, "ACC-" + account.getAccountId(),
                AuditLogger.detail("account", Masking.accountNumber(account.getAccountNumber()),
                        "from", from.toString(), "to", to.toString()));
        return new CsvFile(fileName, TransactionCsvFormatter.encode(csv));
    }
}
