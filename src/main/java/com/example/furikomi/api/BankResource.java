package com.example.furikomi.api;

import com.example.furikomi.api.ApiDtos.BankResponse;
import com.example.furikomi.api.ApiDtos.BranchResponse;
import com.example.furikomi.common.BusinessException;
import com.example.furikomi.common.MessageId;
import com.example.furikomi.service.BankQueryService;
import jakarta.enterprise.context.RequestScoped;
import jakarta.inject.Inject;
import jakarta.ws.rs.GET;
import jakarta.ws.rs.Path;
import jakarta.ws.rs.PathParam;
import jakarta.ws.rs.Produces;
import jakarta.ws.rs.QueryParam;
import jakarta.ws.rs.core.MediaType;

import java.util.List;

/** 銀行・支店マスタの照会 API（SPEC 8章）。 */
@Path("/banks")
@Produces(MediaType.APPLICATION_JSON)
@RequestScoped
public class BankResource {

    @Inject
    BankQueryService bankQueryService;

    @GET
    public List<BankResponse> search(@QueryParam("q") String q) {
        return bankQueryService.searchBanks(q).stream().map(BankResponse::of).toList();
    }

    @GET
    @Path("/{bankCode}/branches")
    public List<BranchResponse> branches(@PathParam("bankCode") String bankCode) {
        if (bankCode == null || !bankCode.matches("\\d{4}")) {
            throw new BusinessException(MessageId.INVALID_PARAMETER);
        }
        if (bankQueryService.findBank(bankCode).isEmpty()) {
            throw new BusinessException(MessageId.BANK_NOT_FOUND);
        }
        return bankQueryService.findBranches(bankCode).stream().map(BranchResponse::of).toList();
    }
}
