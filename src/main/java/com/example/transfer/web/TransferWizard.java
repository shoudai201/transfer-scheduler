package com.example.transfer.web;

import com.example.transfer.common.BusinessException;
import com.example.transfer.common.BusinessException.Violation;
import com.example.transfer.common.MessageId;
import com.example.transfer.domain.Account;
import com.example.transfer.domain.AccountType;
import com.example.transfer.domain.Bank;
import com.example.transfer.domain.Branch;
import com.example.transfer.service.BankQueryService;
import com.example.transfer.service.CustomerQueryService;
import com.example.transfer.service.TransferInput;
import com.example.transfer.service.TransferInputValidator;
import com.example.transfer.service.TransferRegistrationService;
import com.example.transfer.service.TransferRegistrationService.Preview;
import com.example.transfer.service.TransferRegistrationService.Result;
import jakarta.enterprise.context.SessionScoped;
import jakarta.faces.context.FacesContext;
import jakarta.inject.Inject;
import jakarta.inject.Named;

import java.io.Serializable;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/**
 * SC05〜SC07 振込予約の入力・確認・完了。入力値は「戻る」で保持するためセッションに置く。
 * 確定は二重送信防止トークンを照合してから行う（DECISIONS.md D36）。
 */
@Named
@SessionScoped
public class TransferWizard implements Serializable {

    private static final long serialVersionUID = 1L;
    static final String FORM = "f";
    /** 確認画面の hidden 項目名（二重送信防止トークン）。 */
    public static final String TOKEN_PARAM = "transferToken";

    @Inject
    CustomerQueryService customerQueryService;
    @Inject
    BankQueryService bankQueryService;
    @Inject
    TransferRegistrationService registrationService;
    @Inject
    CurrentUser currentUser;

    // 振込元（SC04 から引継ぎ）
    private Long fromParam;
    private Long fromAccountId;
    private String fromDisplay;
    private String fromHolderName;
    private long fromBalance;

    // 入力
    private String bankQuery;
    private List<Bank> banks = new ArrayList<>();
    private List<Branch> branches = new ArrayList<>();
    private String toBankCode;
    private String toBranchCode;
    private AccountType toAccountType = AccountType.ORDINARY;
    private String toAccountNumber;
    private String toHolderName;
    private String amountText;
    private LocalDate scheduledDate;
    private String memo;

    // 確認・完了
    private Preview preview;
    private String token;
    private Result result;

    /** input.xhtml の表示前。?from=口座ID があれば新しい入力を始める。 */
    public void initInput() {
        if (fromParam != null && !fromParam.equals(fromAccountId)) {
            reset();
            try {
                Account a = customerQueryService.findAccount(fromParam);
                fromAccountId = a.getAccountId();
                fromDisplay = a.displayNumber();
                fromHolderName = a.getHolderNameKana();
                fromBalance = a.getBalance();
                if (!a.isActive()) {
                    FacesSupport.error(MessageId.FROM_ACCOUNT_NOT_ACTIVE);
                }
            } catch (BusinessException e) {
                FacesSupport.error(e, FORM);
            }
        }
        fromParam = null;
        if (banks.isEmpty()) {
            banks = bankQueryService.searchBanks(null);
        }
    }

    private void reset() {
        fromAccountId = null;
        fromDisplay = null;
        fromHolderName = null;
        fromBalance = 0;
        bankQuery = null;
        banks = new ArrayList<>();
        branches = new ArrayList<>();
        toBankCode = null;
        toBranchCode = null;
        toAccountType = AccountType.ORDINARY;
        toAccountNumber = null;
        toHolderName = null;
        amountText = null;
        scheduledDate = null;
        memo = null;
        preview = null;
        token = null;
        result = null;
    }

    /** 銀行名・カナで絞り込む。選択中の銀行が結果になければ選択を外す。 */
    public void searchBanks() {
        banks = bankQueryService.searchBanks(bankQuery);
        if (toBankCode != null && banks.stream().noneMatch(b -> b.getBankCode().equals(toBankCode))) {
            toBankCode = null;
            toBranchCode = null;
            branches = new ArrayList<>();
        }
    }

    public void bankChanged() {
        toBranchCode = null;
        branches = toBankCode == null ? new ArrayList<>() : bankQueryService.findBranches(toBankCode);
    }

    /** 「確認へ」: 全チェックと手数料計算。 */
    public String toConfirm() {
        Long amount = TransferInputValidator.parseAmount(amountText);
        boolean amountFormatError = amountText != null && !amountText.isBlank() && amount == null;
        TransferInput input = new TransferInput(fromAccountId, toBankCode, toBranchCode, toAccountType,
                toAccountNumber, toHolderName, amount, scheduledDate, memo);
        try {
            if (amountFormatError) {
                // 金額の形式エラーは他の項目のチェック結果とまとめて出す
                List<Violation> others = collectViolations(input);
                List<Violation> all = new ArrayList<>(others.stream()
                        .filter(v -> !TransferInputValidator.F_AMOUNT.equals(v.field())).toList());
                all.add(new Violation(TransferInputValidator.F_AMOUNT, MessageId.AMOUNT_FORMAT));
                throw new BusinessException(all);
            }
            preview = registrationService.validate(input);
        } catch (RuntimeException e) {
            FacesSupport.handle(e, FORM);
            return null;
        }
        token = UUID.randomUUID().toString();
        return "/reservation/confirm.xhtml?faces-redirect=true";
    }

    private List<Violation> collectViolations(TransferInput input) {
        try {
            registrationService.validate(input);
            return List.of();
        } catch (BusinessException e) {
            return e.getViolations();
        }
    }

    /** confirm.xhtml の表示前。確認内容がなければ入力へ戻す。 */
    public String initConfirm() {
        if (preview == null) {
            return "/reservation/input.xhtml?faces-redirect=true";
        }
        if (preview.balanceWarning()) {
            FacesSupport.warn(MessageId.BALANCE_WARNING);
        }
        return null;
    }

    public String back() {
        return "/reservation/input.xhtml?faces-redirect=true";
    }

    /** 「確定」: トークンを照合して登録する。 */
    public String confirm() {
        String submittedToken = FacesContext.getCurrentInstance().getExternalContext()
                .getRequestParameterMap().get(TOKEN_PARAM);
        synchronized (this) {
            if (preview == null || token == null || !token.equals(submittedToken)) {
                FacesSupport.error(MessageId.INVALID_TOKEN);
                return null;
            }
            token = null; // 二重送信防止: 照合したら捨てる
        }
        try {
            result = registrationService.register(preview.input(), currentUser.operator());
        } catch (RuntimeException e) {
            token = UUID.randomUUID().toString();
            FacesSupport.handle(e, FORM);
            return null;
        }
        preview = null;
        FacesSupport.info("I-TRF-001");
        return "/reservation/complete.xhtml?faces-redirect=true";
    }

    /** complete.xhtml の表示前。 */
    public String initComplete() {
        return result == null ? "/index.xhtml?faces-redirect=true" : null;
    }

    public AccountType[] getAccountTypes() {
        return AccountType.values();
    }

    // ---- getter / setter

    public Long getFromParam() {
        return fromParam;
    }

    public void setFromParam(Long fromParam) {
        this.fromParam = fromParam;
    }

    public Long getFromAccountId() {
        return fromAccountId;
    }

    public String getFromDisplay() {
        return fromDisplay;
    }

    public String getFromHolderName() {
        return fromHolderName;
    }

    public long getFromBalance() {
        return fromBalance;
    }

    public String getBankQuery() {
        return bankQuery;
    }

    public void setBankQuery(String bankQuery) {
        this.bankQuery = bankQuery;
    }

    public List<Bank> getBanks() {
        return banks;
    }

    public List<Branch> getBranches() {
        return branches;
    }

    public String getToBankCode() {
        return toBankCode;
    }

    public void setToBankCode(String toBankCode) {
        this.toBankCode = toBankCode;
    }

    public String getToBranchCode() {
        return toBranchCode;
    }

    public void setToBranchCode(String toBranchCode) {
        this.toBranchCode = toBranchCode;
    }

    public AccountType getToAccountType() {
        return toAccountType;
    }

    public void setToAccountType(AccountType toAccountType) {
        this.toAccountType = toAccountType;
    }

    public String getToAccountNumber() {
        return toAccountNumber;
    }

    public void setToAccountNumber(String toAccountNumber) {
        this.toAccountNumber = toAccountNumber == null ? null : toAccountNumber.strip();
    }

    public String getToHolderName() {
        return toHolderName;
    }

    public void setToHolderName(String toHolderName) {
        this.toHolderName = toHolderName;
    }

    public String getAmountText() {
        return amountText;
    }

    public void setAmountText(String amountText) {
        this.amountText = amountText;
    }

    public LocalDate getScheduledDate() {
        return scheduledDate;
    }

    public void setScheduledDate(LocalDate scheduledDate) {
        this.scheduledDate = scheduledDate;
    }

    public String getMemo() {
        return memo;
    }

    public void setMemo(String memo) {
        this.memo = memo;
    }

    public Preview getPreview() {
        return preview;
    }

    public String getToken() {
        return token;
    }

    public Result getResult() {
        return result;
    }
}
