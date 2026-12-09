package com.example.transfer.api;

import com.example.transfer.api.ApiDtos.Problem;
import com.example.transfer.common.BusinessException;
import com.example.transfer.common.Exceptions;
import com.example.transfer.common.MessageId;
import com.example.transfer.common.Messages;
import jakarta.ws.rs.WebApplicationException;
import jakarta.ws.rs.core.MediaType;
import jakarta.ws.rs.core.Response;
import jakarta.ws.rs.ext.ExceptionMapper;
import jakarta.ws.rs.ext.Provider;

import java.util.Set;
import java.util.logging.Level;
import java.util.logging.Logger;

/** API の例外を SPEC 8章のエラー形式（RFC 9457 の簡易版）に変換する。 */
public final class ApiExceptionMappers {

    private static final Logger LOG = Logger.getLogger(ApiExceptionMappers.class.getName());

    /** 404 にするメッセージ ID。 */
    static final Set<MessageId> NOT_FOUND = Set.of(MessageId.TRANSFER_NOT_FOUND, MessageId.BANK_NOT_FOUND,
            MessageId.ACCOUNT_NOT_FOUND);

    private ApiExceptionMappers() {
    }

    static Response problem(int status, String title, String detail, String code) {
        return Response.status(status)
                .type(MediaType.APPLICATION_JSON_TYPE)
                .entity(Problem.of(status, title, detail, code))
                .build();
    }

    static Response fromBusiness(BusinessException e) {
        MessageId id = e.getMessageId();
        if (NOT_FOUND.contains(id)) {
            return problem(404, "Not Found", e.getMessage(), id.code());
        }
        return problem(400, "Bad Request", e.getMessage(), id.code());
    }

    @Provider
    public static class BusinessExceptionMapper implements ExceptionMapper<BusinessException> {
        @Override
        public Response toResponse(BusinessException e) {
            return fromBusiness(e);
        }
    }

    /** JAX-RS 自体の 404・405 等。 */
    @Provider
    public static class WebApplicationExceptionMapper implements ExceptionMapper<WebApplicationException> {
        @Override
        public Response toResponse(WebApplicationException e) {
            int status = e.getResponse().getStatus();
            Response.Status s = Response.Status.fromStatusCode(status);
            String title = s == null ? "Error" : s.getReasonPhrase();
            String detail = status == 404 ? "リソースが見つかりません" : title;
            return problem(status, title, detail, "E-API-" + status);
        }
    }

    /** それ以外（EJB に包まれた業務エラーを含む）。 */
    @Provider
    public static class FallbackMapper implements ExceptionMapper<RuntimeException> {
        @Override
        public Response toResponse(RuntimeException e) {
            BusinessException be = Exceptions.findBusinessException(e);
            if (be != null) {
                return fromBusiness(be);
            }
            LOG.log(Level.SEVERE, "API で予期しないエラー", e);
            return problem(500, "Internal Server Error", Messages.format(MessageId.SYSTEM_ERROR),
                    MessageId.SYSTEM_ERROR.code());
        }
    }
}
