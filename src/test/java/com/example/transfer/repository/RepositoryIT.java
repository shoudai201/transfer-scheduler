package com.example.transfer.repository;

import com.example.transfer.common.AuditAction;
import com.example.transfer.common.AuditLogger;
import com.example.transfer.common.BusinessCalendarService;
import com.example.transfer.common.Operator;
import com.example.transfer.common.SystemClock;
import com.example.transfer.domain.AccountStatus;
import com.example.transfer.domain.AccountType;
import com.example.transfer.domain.AuditLog;
import com.example.transfer.domain.Customer;
import com.example.transfer.domain.FeeCategory;
import com.example.transfer.domain.TransferStatus;
import com.example.transfer.service.FeeCalculator;
import com.example.transfer.service.SettingService;
import com.example.transfer.service.TransferInput;
import com.example.transfer.service.TransferInputValidator;
import com.example.transfer.service.TransferRegistrationService;
import com.example.transfer.testsupport.PostgresTestSupport;
import com.example.transfer.testsupport.TestData;
import jakarta.persistence.EntityManager;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.time.Clock;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;

/** repository のクエリと、初期データ（V2__seed.sql）を使った登録処理の結合テスト。 */
class RepositoryIT {

    private EntityManager em;

    @BeforeEach
    void open() {
        em = PostgresTestSupport.emf().createEntityManager();
    }

    @AfterEach
    void close() {
        em.close();
    }

    @Test
    void 営業日カレンダーは2026から2028年分() {
        BusinessCalendarService calendar = new BusinessCalendarService(new MasterRepository(em));
        assertThat(new MasterRepository(em).findCalendar()).hasSize(365 + 365 + 366);
        assertThat(calendar.isBusinessDay(LocalDate.of(2026, 12, 30))).isTrue();
        assertThat(calendar.isBusinessDay(LocalDate.of(2026, 12, 31))).isFalse();
        assertThat(calendar.isBusinessDay(LocalDate.of(2027, 1, 11))).isFalse(); // 成人の日
        assertThat(calendar.nextBusinessDay(LocalDate.of(2026, 12, 30))).isEqualTo(LocalDate.of(2027, 1, 4));
    }

    @Test
    void 手数料マスタの初期値() {
        FeeCalculator fee = new FeeCalculator(new MasterRepository(em));
        LocalDate d = LocalDate.of(2026, 12, 9);
        assertThat(fee.calculate(FeeCategory.OTHER_BANK, 29_999, d)).isEqualTo(330);
        assertThat(fee.calculate(FeeCategory.OTHER_BANK, 30_000, d)).isEqualTo(550);
        assertThat(fee.calculate(FeeCategory.OWN_BANK_OTHER_BRANCH, 30_000, d)).isEqualTo(220);
        assertThat(fee.calculate(FeeCategory.SAME_BRANCH, 30_000, d)).isZero();
    }

    @Test
    void 承認基準額は設定値から読む() {
        assertThat(new SettingService(new MasterRepository(em)).approvalThreshold()).isEqualTo(1_000_000L);
    }

    @Test
    void 顧客を氏名カナの部分一致で検索し口座も読む() {
        List<Customer> found = new CustomerRepository(em).search("ヤマダ", null, null, 101);
        assertThat(found).isNotEmpty();
        assertThat(found.get(0).getAccounts()).isNotEmpty();
        assertThat(new CustomerRepository(em).search("%", null, null, 101)).isEmpty(); // LIKE のワイルドカードはエスケープ
    }

    @Test
    void 予約の検索条件と件数() {
        TransferReservationRepository repo = new TransferReservationRepository(em);
        var criteria = new TransferReservationRepository.Criteria(List.of(TransferStatus.EXECUTED), null, null, null,
                null);
        long count = repo.count(criteria);
        assertThat(count).isGreaterThanOrEqualTo(14);
        assertThat(repo.search(criteria, 0, 5)).hasSize(5)
                .allMatch(r -> r.getStatus() == TransferStatus.EXECUTED);
        assertThat(repo.find(1L)).get().satisfies(r -> assertThat(r.getFromAccount().getCustomer().getName()).isNotBlank());
    }

    @Test
    void 登録で承認基準額以上は承認待ちになり監査ログを同じトランザクションで記録する() {
        long from = TestData.account(em, "001", 2_000_000, AccountStatus.ACTIVE);
        // 2027-02-26（金）に登録し、翌営業日 2027-03-01（月）を指定
        SystemClock clock = new SystemClock(Clock.fixed(
                OffsetDateTime.parse("2027-02-26T10:00:00+09:00").toInstant(), SystemClock.ZONE));
        MasterRepository master = new MasterRepository(em);
        TransferRegistrationService service = new TransferRegistrationService(
                new TransferInputValidator(new BusinessCalendarService(master)), new AccountRepository(em),
                new BankRepository(em), new TransferReservationRepository(em), new FeeCalculator(master),
                new SettingService(master), new AuditLogger(new AuditLogRepository(em), clock), clock);
        TransferInput input = new TransferInput(from, "9103", "302", AccountType.ORDINARY, "7000001", "ウミ　ハナコ",
                1_000_000L, LocalDate.of(2027, 3, 1), null);

        var result = PostgresTestSupport.inTx(em, e -> service.register(input,
                new Operator("operator02", Set.of(Operator.ROLE_OPERATOR))));

        assertThat(result.status()).isEqualTo(TransferStatus.PENDING_APPROVAL);
        assertThat(TestData.findReservation(em, result.reservationId()).getFee()).isEqualTo(550);
        List<AuditLog> logs = new AuditLogRepository(em).findByTarget(String.valueOf(result.reservationId()),
                List.of(AuditAction.TRANSFER_REGISTER.name(), AuditAction.TRANSFER_APPROVAL_CHECK.name()));
        assertThat(logs).extracting(AuditLog::getAction)
                .containsExactly("TRANSFER_REGISTER", "TRANSFER_APPROVAL_CHECK");
        assertThat(logs.get(0).getDetail()).contains("\"fromAccount\":\"***").doesNotContain(
                TestData.findAccount(em, from).getAccountNumber());
    }
}
