package com.example.furikomi.api;

import com.example.furikomi.api.ApiDtos.TransferResponse;
import com.example.furikomi.common.BusinessException;
import com.example.furikomi.common.MessageId;
import com.example.furikomi.domain.TransferStatus;
import com.example.furikomi.service.TransferQueryService;
import com.example.furikomi.service.TransferSearchCriteria;
import jakarta.enterprise.context.RequestScoped;
import jakarta.inject.Inject;
import jakarta.ws.rs.GET;
import jakarta.ws.rs.Path;
import jakarta.ws.rs.PathParam;
import jakarta.ws.rs.Produces;
import jakarta.ws.rs.QueryParam;
import jakarta.ws.rs.core.Context;
import jakarta.ws.rs.core.MediaType;
import jakarta.ws.rs.core.SecurityContext;

import java.time.LocalDate;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.List;

/** 振込予約の照会 API（SPEC 8章）。 */
@Path("/transfers")
@Produces(MediaType.APPLICATION_JSON)
@RequestScoped
public class TransferResource {

    @Inject
    TransferQueryService transferQueryService;

    @Context
    SecurityContext securityContext;

    @GET
    @Path("/{id}")
    public TransferResponse find(@PathParam("id") String id) {
        long reservationId = parseId(id);
        return transferQueryService.findForApi(reservationId, clientId())
                .map(TransferResponse::of)
                .orElseThrow(() -> new BusinessException(MessageId.TRANSFER_NOT_FOUND));
    }

    /**
     * 検索（最大 100 件）。status は複数指定可（status=A&amp;status=B、または status=A,B）。from/to は実行予定日の範囲。
     */
    @GET
    public List<TransferResponse> search(@QueryParam("accountNo") String accountNo,
                                         @QueryParam("status") List<String> status,
                                         @QueryParam("from") String from,
                                         @QueryParam("to") String to) {
        if (accountNo != null && !accountNo.isBlank() && !accountNo.strip().matches("\\d{7}")) {
            throw new BusinessException(MessageId.INVALID_PARAMETER);
        }
        TransferSearchCriteria criteria = new TransferSearchCriteria(parseStatuses(status), parseDate(from),
                parseDate(to), accountNo, null);
        return transferQueryService.searchForApi(criteria, clientId()).stream().map(TransferResponse::of).toList();
    }

    private String clientId() {
        return securityContext.getUserPrincipal() == null ? "API" : securityContext.getUserPrincipal().getName();
    }

    private static long parseId(String id) {
        try {
            long value = Long.parseLong(id);
            if (value <= 0) {
                throw new BusinessException(MessageId.INVALID_PARAMETER);
            }
            return value;
        } catch (NumberFormatException e) {
            throw new BusinessException(MessageId.INVALID_PARAMETER);
        }
    }

    private static List<TransferStatus> parseStatuses(List<String> values) {
        List<TransferStatus> statuses = new ArrayList<>();
        if (values == null) {
            return statuses;
        }
        for (String v : values) {
            for (String s : v.split(",")) {
                if (s.isBlank()) {
                    continue;
                }
                try {
                    statuses.add(TransferStatus.valueOf(s.strip()));
                } catch (IllegalArgumentException e) {
                    throw new BusinessException(MessageId.INVALID_PARAMETER);
                }
            }
        }
        return statuses;
    }

    private static LocalDate parseDate(String value) {
        if (value == null || value.isBlank()) {
            return null;
        }
        try {
            return LocalDate.parse(value.strip());
        } catch (DateTimeParseException e) {
            throw new BusinessException(MessageId.INVALID_PARAMETER);
        }
    }
}
