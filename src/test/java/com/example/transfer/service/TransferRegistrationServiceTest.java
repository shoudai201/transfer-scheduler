package com.example.transfer.service;

import com.example.transfer.common.AuditAction;
import com.example.transfer.common.AuditLogger;
import com.example.transfer.common.BusinessCalendarService;
import com.example.transfer.common.BusinessException;
import com.example.transfer.common.BusinessException.Violation;
import com.example.transfer.common.MessageId;
import com.example.transfer.common.Operator;
import com.example.transfer.common.SystemClock;
import com.example.transfer.domain.Account;
import com.example.transfer.domain.AccountStatus;
import com.example.transfer.domain.AccountType;
import com.example.transfer.domain.Bank;
import com.example.transfer.domain.Branch;
import com.example.transfer.domain.FeeCategory;
import com.example.transfer.domain.TransferReservation;
import com.example.transfer.domain.TransferStatus;
import com.example.transfer.repository.AccountRepository;
import com.example.transfer.repository.BankRepository;
import com.example.transfer.repository.TransferReservationRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import java.lang.reflect.Field;
import java.time.Clock;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.util.Optional;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.catchThrowableOfType;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.anyMap;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/** 予約登録（SPEC 3章・5章）。DB はモック。 */
class TransferRegistrationServiceTest {

    private static final Operator OPERATOR = new Operator("operator01", Set.of(Operator.ROLE_OPERATOR));
    private static final LocalDate NEXT_DAY = LocalDate.of(2026, 12, 10);

    private final AccountRepository accounts = mock(AccountRepository.class);
    private final BankRepository banks = mock(BankRepository.class);
    private final TransferReservationRepository reservations = mock(TransferReservationRepository.class);
    private final FeeCalculator feeCalculator = mock(FeeCalculator.class);
    private final SettingService settings = mock(SettingService.class);
    private final AuditLogger audit = mock(AuditLogger.class);
    private TransferRegistrationService service;
    private Account from;

    @BeforeEach
    void setUp() throws Exception {
        BusinessCalendarService calendar = mock(BusinessCalendarService.class);
        when(calendar.isBusinessDay(any())).thenReturn(true);
        Clock clock = Clock.fixed(OffsetDateTime.parse("2026-12-09T10:00:00+09:00").toInstant(), SystemClock.ZONE);
        service = new TransferRegistrationService(new TransferInputValidator(calendar), accounts, banks, reservations,
                feeCalculator, settings, audit, new SystemClock(clock));

        from = account(1L, "001", "1000001", 100_000, AccountStatus.ACTIVE);
        when(accounts.find(1L)).thenReturn(Optional.of(from));
        when(banks.find("9101")).thenReturn(Optional.of(new Bank("9101", "みなと架空銀行", "ミナト", true)));
        when(banks.find("9102")).thenReturn(Optional.of(new Bank("9102", "ヤマテ架空銀行", "ヤマテ", false)));
        when(banks.findBranch(any(), any())).thenAnswer(inv -> Optional.of(
                new Branch(inv.getArgument(0), inv.getArgument(1), "本店", "ホンテン")));
        when(feeCalculator.categorize(any(), any(), any())).thenReturn(FeeCategory.OTHER_BANK);
        when(feeCalculator.calculate(any(), anyLong(), any())).thenReturn(550L);
        when(settings.approvalThreshold()).thenReturn(1_000_000L);
        doAnswer(inv -> {
            setField(inv.getArgument(0), "reservationId", 100L);
            return null;
        }).when(reservations).persist(any());
    }

    private static Account account(long id, String branch, String number, long balance, AccountStatus status)
            throws Exception {
        Account a = new Account(null, branch, AccountType.ORDINARY, number, "ヤマダ　タロウ", balance, status);
        setField(a, "accountId", id);
        return a;
    }

    private static void setField(Object target, String name, Object value) throws Exception {
        Field f = target.getClass().getDeclaredField(name);
        f.setAccessible(true);
        f.set(target, value);
    }

    private static TransferInput otherBank(long amount) {
        return new TransferInput(1L, "9102", "210", AccountType.ORDINARY, "7654321", "ヤマダ　ジロウ", amount, NEXT_DAY,
                "メモ");
    }

    @Test
    void 承認基準額未満は登録と同時に承認済() {
        var result = service.register(otherBank(999_999), OPERATOR);
        assertThat(result.status()).isEqualTo(TransferStatus.APPROVED);
        assertThat(result.reservationId()).isEqualTo(100L);
        verify(audit).record(eq("operator01"), eq(AuditAction.TRANSFER_REGISTER), eq("100"), anyMap());
        verify(audit).record(eq("SYSTEM"), eq(AuditAction.TRANSFER_APPROVAL_CHECK), eq("100"), anyMap());
    }

    @Test
    void 承認基準額以上は承認待ち() {
        var result = service.register(otherBank(1_000_000), OPERATOR);
        assertThat(result.status()).isEqualTo(TransferStatus.PENDING_APPROVAL);
    }

    @Test
    void 手数料は登録時に計算して保存する() {
        service.register(otherBank(50_000), OPERATOR);
        ArgumentCaptor<TransferReservation> captor = ArgumentCaptor.forClass(TransferReservation.class);
        verify(reservations).persist(captor.capture());
        assertThat(captor.getValue().getFee()).isEqualTo(550L);
        assertThat(captor.getValue().getCreatedBy()).isEqualTo("operator01");
    }

    @Test
    void 残高を超える場合は警告するが登録はできる() {
        var preview = service.validate(otherBank(99_500));
        assertThat(preview.total()).isEqualTo(100_050L);
        assertThat(preview.balanceWarning()).isTrue();
        assertThat(service.validate(otherBank(99_450)).balanceWarning()).isFalse();
    }

    @Test
    void 自行宛ては振込先口座の実在と有効をチェックする() throws Exception {
        TransferInput in = new TransferInput(1L, "9101", "002", AccountType.ORDINARY, "2000001", "サトウ", 1000L,
                NEXT_DAY, null);
        when(accounts.findByNumber("002", AccountType.ORDINARY, "2000001")).thenReturn(Optional.empty());
        assertThat(errorIds(in)).containsExactly(MessageId.TO_ACCOUNT_NOT_FOUND);

        when(accounts.findByNumber("002", AccountType.ORDINARY, "2000001"))
                .thenReturn(Optional.of(account(2L, "002", "2000001", 0, AccountStatus.CLOSED)));
        assertThat(errorIds(in)).containsExactly(MessageId.TO_ACCOUNT_NOT_FOUND);

        when(accounts.findByNumber("002", AccountType.ORDINARY, "2000001"))
                .thenReturn(Optional.of(account(2L, "002", "2000001", 0, AccountStatus.ACTIVE)));
        assertThat(service.validate(in)).isNotNull();
    }

    @Test
    void 振込元と振込先が同じ口座はエラー() {
        TransferInput in = new TransferInput(1L, "9101", "001", AccountType.ORDINARY, "1000001", "ヤマダ", 1000L,
                NEXT_DAY, null);
        when(accounts.findByNumber("001", AccountType.ORDINARY, "1000001")).thenReturn(Optional.of(from));
        assertThat(errorIds(in)).containsExactly(MessageId.SAME_ACCOUNT);
    }

    @Test
    void 他行宛ては口座の実在チェックをしない() {
        service.validate(otherBank(1000));
        verify(accounts, org.mockito.Mockito.never()).findByNumber(any(), any(), any());
    }

    @Test
    void 銀行_支店がマスタにない() {
        when(banks.find("9199")).thenReturn(Optional.empty());
        TransferInput in = new TransferInput(1L, "9199", "210", AccountType.ORDINARY, "7654321", "ヤマダ", 1000L,
                NEXT_DAY, null);
        assertThat(errorIds(in)).containsExactly(MessageId.BANK_NOT_FOUND);

        when(banks.findBranch("9102", "999")).thenReturn(Optional.empty());
        TransferInput badBranch = new TransferInput(1L, "9102", "999", AccountType.ORDINARY, "7654321", "ヤマダ",
                1000L, NEXT_DAY, null);
        assertThat(errorIds(badBranch)).containsExactly(MessageId.BRANCH_NOT_FOUND);
    }

    @Test
    void 解約済の振込元口座からは登録できない() throws Exception {
        when(accounts.find(1L)).thenReturn(Optional.of(account(1L, "001", "1000001", 0, AccountStatus.CLOSED)));
        assertThat(errorIds(otherBank(1000))).containsExactly(MessageId.FROM_ACCOUNT_NOT_ACTIVE);
    }

    private java.util.List<MessageId> errorIds(TransferInput in) {
        BusinessException e = catchThrowableOfType(BusinessException.class, () -> service.validate(in));
        assertThat(e).isNotNull();
        return e.getViolations().stream().map(Violation::messageId).toList();
    }
}
