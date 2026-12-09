package com.example.furikomi.web;

import com.example.furikomi.common.Operator;
import com.example.furikomi.service.UserService;
import jakarta.enterprise.context.RequestScoped;
import jakarta.faces.context.ExternalContext;
import jakarta.faces.context.FacesContext;
import jakarta.inject.Inject;
import jakarta.inject.Named;
import jakarta.security.enterprise.AuthenticationStatus;
import jakarta.security.enterprise.SecurityContext;
import jakarta.security.enterprise.authentication.mechanism.http.AuthenticationParameters;
import jakarta.security.enterprise.credential.UsernamePasswordCredential;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

/** SC01 ログイン。 */
@Named
@RequestScoped
public class LoginBean {

    @Inject
    SecurityContext securityContext;

    @Inject
    UserService userService;

    private String userId;
    private String password;

    public String login() throws ServletException {
        FacesContext fc = FacesContext.getCurrentInstance();
        ExternalContext ec = fc.getExternalContext();
        HttpServletRequest request = (HttpServletRequest) ec.getRequest();
        String id = userId == null ? "" : userId.strip();
        AuthenticationStatus status = securityContext.authenticate(request, (HttpServletResponse) ec.getResponse(),
                AuthenticationParameters.withParams()
                        .credential(new UsernamePasswordCredential(id, password == null ? "" : password))
                        .newAuthentication(true));
        if (status == AuthenticationStatus.SEND_CONTINUE) {
            fc.responseComplete();
            return null;
        }
        if (status == AuthenticationStatus.SUCCESS && canUseScreens()) {
            userService.recordLoginSucceeded(id);
            return "/index.xhtml?faces-redirect=true";
        }
        if (status == AuthenticationStatus.SUCCESS) {
            // API 専用ユーザー等は画面にログインさせない
            request.logout();
            ec.invalidateSession();
        }
        userService.recordLoginFailed(id);
        password = null;
        FacesSupport.error("E-LOGIN-001");
        return null;
    }

    private boolean canUseScreens() {
        return securityContext.isCallerInRole(Operator.ROLE_OPERATOR)
                || securityContext.isCallerInRole(Operator.ROLE_APPROVER);
    }

    public String getUserId() {
        return userId;
    }

    public void setUserId(String userId) {
        this.userId = userId;
    }

    public String getPassword() {
        return password;
    }

    public void setPassword(String password) {
        this.password = password;
    }
}
