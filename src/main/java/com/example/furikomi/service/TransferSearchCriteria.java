package com.example.furikomi.service;

import com.example.furikomi.domain.TransferStatus;
import com.example.furikomi.repository.TransferReservationRepository;

import java.io.Serializable;
import java.time.LocalDate;
import java.util.List;

/** 振込予約の検索条件（画面・API 共通）。null・空の項目は条件にしない。 */
public record TransferSearchCriteria(List<TransferStatus> statuses, LocalDate scheduledFrom, LocalDate scheduledTo,
                                     String fromAccountNumber, String createdBy) implements Serializable {

    public TransferSearchCriteria {
        statuses = statuses == null || statuses.isEmpty() ? null : List.copyOf(statuses);
        fromAccountNumber = blankToNull(fromAccountNumber);
        createdBy = blankToNull(createdBy);
    }

    TransferReservationRepository.Criteria toRepositoryCriteria() {
        return new TransferReservationRepository.Criteria(statuses, scheduledFrom, scheduledTo, fromAccountNumber,
                createdBy);
    }

    private static String blankToNull(String s) {
        return s == null || s.isBlank() ? null : s.strip();
    }
}
