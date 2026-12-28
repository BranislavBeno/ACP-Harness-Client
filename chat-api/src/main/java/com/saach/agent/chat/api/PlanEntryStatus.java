package com.saach.agent.chat.api;

import java.util.Objects;

/** Mirrors ACP's open {@code PlanEntryStatus}. */
public record PlanEntryStatus(String value) {

    public static final PlanEntryStatus PENDING = new PlanEntryStatus("pending");

    public static final PlanEntryStatus IN_PROGRESS = new PlanEntryStatus("in_progress");

    public static final PlanEntryStatus COMPLETED = new PlanEntryStatus("completed");

    public PlanEntryStatus {
        Objects.requireNonNull(value, "value");
    }

    @Override
    public String toString() {
        return value;
    }
}
