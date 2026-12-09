package com.example.transfer.web;

import com.example.transfer.common.Operator;
import com.example.transfer.service.UserService;
import jakarta.enterprise.context.RequestScoped;
import jakarta.faces.context.ExternalContext;
import jakarta.faces.context.FacesContext;
import jakarta.inject.Inject;
import jakarta.inject.Named;
import jakarta.security.enterprise.SecurityContext;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;

import java.io.IOException;
import java.security.Principal;
import java.util.HashSet;
import java.util.Set;

/** ログイン中の利用者（ヘッダー表示と service に渡す操作者）。 */
@Named
@RequestScoped
public class CurrentUser {

    @Inject
    SecurityContext securityContext;

    @Inject
    UserService userService;

    private String displayName;

    public String getUserId() {
        Principal p = securityContext.getCallerPrincipal();
        return p == null ? null : p.getName();
    }

    public boolean isLoggedIn() {
        return getUserId() != null;
    }

    public String getName() {
        if (displayName == null && isLoggedIn()) {
            displayName = userService.displayName(getUserId());
        }
        return displayName;
    }

    public boolean isApprover() {
        return securityContext.isCallerInRole(Operator.ROLE_APPROVER);
    }

    public String getRoleLabel() {
        return isApprover() ? "承認者（APPROVER）" : "窓口担当者（OPERATOR）";
    }

    /** service に渡す操作者。 */
    public Operator operator() {
        Set<String> roles = new HashSet<>();
        for (String r : new String[]{Operator.ROLE_OPERATOR, Operator.ROLE_APPROVER, Operator.ROLE_API_CLIENT}) {
            if (securityContext.isCallerInRole(r)) {
                roles.add(r);
            }
        }
        return new Operator(getUserId(), roles);
    }

    public void logout() throws IOException, ServletException {
        ExternalContext ec = FacesContext.getCurrentInstance().getExternalContext();
        ((HttpServletRequest) ec.getRequest()).logout();
        ec.invalidateSession();
        ec.redirect(ec.getRequestContextPath() + "/login.xhtml");
    }
}
