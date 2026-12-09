package com.example.transfer.common;

import jakarta.enterprise.context.ApplicationScoped;
import jakarta.enterprise.inject.Produces;

import java.time.Clock;

/**
 * {@link Clock} を CDI に提供する。本番はシステム時計（Asia/Tokyo）。
 */
@ApplicationScoped
public class ClockProducer {

    @Produces
    public Clock clock() {
        return Clock.system(SystemClock.ZONE);
    }
}
