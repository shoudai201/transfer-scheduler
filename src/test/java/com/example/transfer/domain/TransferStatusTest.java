package com.example.transfer.domain;

import com.example.transfer.common.BusinessException;
import com.example.transfer.common.MessageId;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;

import java.util.EnumSet;
import java.util.Set;
import java.util.stream.Stream;

import static com.example.transfer.domain.TransferStatus.APPROVED;
import static com.example.transfer.domain.TransferStatus.CANCELLED;
import static com.example.transfer.domain.TransferStatus.EXECUTED;
import static com.example.transfer.domain.TransferStatus.FAILED;
import static com.example.transfer.domain.TransferStatus.PENDING_APPROVAL;
import static com.example.transfer.domain.TransferStatus.REGISTERED;
import static com.example.transfer.domain.TransferStatus.REJECTED;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/** SPEC 4章 の全遷移と、許可されない遷移の拒否。 */
class TransferStatusTest {

    /** 仕様で許される遷移（SPEC 4章の表）。 */
    private static final Set<String> ALLOWED = Set.of(
            "REGISTERED>APPROVED", "REGISTERED>PENDING_APPROVAL",
            "PENDING_APPROVAL>APPROVED", "PENDING_APPROVAL>REJECTED", "PENDING_APPROVAL>CANCELLED",
            "APPROVED>CANCELLED", "APPROVED>EXECUTED", "APPROVED>FAILED");

    static Stream<Arguments> allPairs() {
        return Stream.of(TransferStatus.values())
                .flatMap(from -> Stream.of(TransferStatus.values()).map(to -> Arguments.of(from, to)));
    }

    @ParameterizedTest(name = "{0} → {1}")
    @MethodSource("allPairs")
    void 許可された遷移だけが通る(TransferStatus from, TransferStatus to) {
        if (ALLOWED.contains(from + ">" + to)) {
            assertThat(from.transitionTo(to)).isEqualTo(to);
        } else {
            assertThatThrownBy(() -> from.transitionTo(to))
                    .isInstanceOf(BusinessException.class)
                    .extracting(e -> ((BusinessException) e).getMessageId())
                    .isEqualTo(MessageId.INVALID_STATUS_TRANSITION);
        }
    }

    @Test
    void 終端状態() {
        assertThat(EnumSet.allOf(TransferStatus.class).stream().filter(TransferStatus::isTerminal))
                .containsExactlyInAnyOrder(REJECTED, CANCELLED, EXECUTED, FAILED);
    }

    @Test
    void 取消できるのは承認待ちと承認済() {
        assertThat(EnumSet.allOf(TransferStatus.class).stream().filter(TransferStatus::isCancellable))
                .containsExactlyInAnyOrder(PENDING_APPROVAL, APPROVED);
    }

    @Test
    void null_への遷移は拒否() {
        assertThatThrownBy(() -> REGISTERED.transitionTo(null)).isInstanceOf(BusinessException.class);
    }
}
