package com.example.transfer.web;

import com.example.transfer.common.BusinessException;
import com.example.transfer.common.Exceptions;
import com.example.transfer.common.MessageId;
import com.example.transfer.common.Messages;
import jakarta.faces.application.FacesMessage;
import jakarta.faces.component.UIComponent;
import jakarta.faces.component.UIInput;
import jakarta.faces.context.FacesContext;

import java.util.logging.Level;
import java.util.logging.Logger;

/**
 * 画面メッセージの共通処理。エラーは画面上部にまとめて出し、該当項目を赤枠（valid=false）にする（SPEC 6章）。
 */
public final class FacesSupport {

    private static final Logger LOG = Logger.getLogger(FacesSupport.class.getName());

    private FacesSupport() {
    }

    public static void info(String key, Object... args) {
        add(null, FacesMessage.SEVERITY_INFO, Messages.format(key, args));
        keepMessagesForRedirect();
    }

    public static void warn(MessageId id, Object... args) {
        add(null, FacesMessage.SEVERITY_WARN, Messages.format(id, args));
    }

    public static void error(MessageId id, Object... args) {
        add(null, FacesMessage.SEVERITY_ERROR, Messages.format(id, args));
    }

    public static void error(String key, Object... args) {
        add(null, FacesMessage.SEVERITY_ERROR, Messages.format(key, args));
    }

    /** 業務エラーを表示する。項目名があれば formId:項目名 のコンポーネントを赤枠にする。 */
    public static void error(BusinessException e, String formId) {
        FacesContext fc = FacesContext.getCurrentInstance();
        for (BusinessException.Violation v : e.getViolations()) {
            String clientId = null;
            if (v.field() != null && formId != null) {
                UIComponent c = fc.getViewRoot().findComponent(formId + ":" + v.field());
                if (c != null) {
                    clientId = c.getClientId(fc);
                    if (c instanceof UIInput input) {
                        input.setValid(false);
                    }
                }
            }
            add(clientId, FacesMessage.SEVERITY_ERROR, v.message());
        }
        fc.validationFailed();
    }

    /**
     * service の呼び出しで起きた例外を画面に出す。業務エラー・更新競合以外はそのまま投げ直す。
     */
    public static void handle(RuntimeException e, String formId) {
        BusinessException be = Exceptions.findBusinessException(e);
        if (be != null) {
            error(be, formId);
            return;
        }
        if (Exceptions.isOptimisticLockFailure(e)) {
            error(MessageId.CONCURRENT_UPDATE);
            return;
        }
        LOG.log(Level.SEVERE, "予期しないエラー", e);
        throw e;
    }

    public static void keepMessagesForRedirect() {
        FacesContext.getCurrentInstance().getExternalContext().getFlash().setKeepMessages(true);
    }

    private static void add(String clientId, FacesMessage.Severity severity, String text) {
        FacesContext.getCurrentInstance().addMessage(clientId, new FacesMessage(severity, text, null));
    }
}
