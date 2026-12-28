package com.saach.agent.chat.api;

import java.util.Objects;

/**
 * Why a turn ended; mirrors ACP's {@code StopReason}, which is open, so values beyond the
 * constants are kept as sent.
 */
public record StopReason(String value) {

    public static final StopReason END_TURN = new StopReason("end_turn");

    public static final StopReason MAX_TOKENS = new StopReason("max_tokens");

    public static final StopReason MAX_TURN_REQUESTS = new StopReason("max_turn_requests");

    public static final StopReason REFUSAL = new StopReason("refusal");

    public static final StopReason CANCELLED = new StopReason("cancelled");

    public StopReason {
        Objects.requireNonNull(value, "value");
    }

    @Override
    public String toString() {
        return value;
    }
}
