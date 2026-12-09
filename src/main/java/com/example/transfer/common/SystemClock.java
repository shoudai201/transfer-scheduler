package com.example.transfer.common;

import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;

import java.time.Clock;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.OffsetDateTime;
import java.time.ZoneId;

/**
 * 現在日時の取得口。{@code LocalDate.now()} 等を直接呼ばず、必ずここを経由する（テストで日時を固定するため）。
 */
@ApplicationScoped
public class SystemClock {

    public static final ZoneId ZONE = ZoneId.of("Asia/Tokyo");

    private Clock clock;

    protected SystemClock() {
        // CDI 用
    }

    @Inject
    public SystemClock(Clock clock) {
        this.clock = clock;
    }

    public LocalDate today() {
        return LocalDate.now(clock);
    }

    public LocalDateTime localNow() {
        return LocalDateTime.now(clock);
    }

    /** 現在日時（+09:00）。 */
    public OffsetDateTime now() {
        return OffsetDateTime.now(clock.withZone(ZONE));
    }

    public Clock clock() {
        return clock;
    }

    /** DB から読んだ日時を Asia/Tokyo（+09:00）に揃える。 */
    public static OffsetDateTime toLocalZone(OffsetDateTime value) {
        return value == null ? null : value.atZoneSameInstant(ZONE).toOffsetDateTime();
    }
}
