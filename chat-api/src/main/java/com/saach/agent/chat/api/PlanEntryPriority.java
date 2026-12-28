package com.saach.agent.chat.api;

import java.util.Objects;

/** Mirrors ACP's open {@code PlanEntryPriority}. */
public record PlanEntryPriority(String value) {

    public static final PlanEntryPriority HIGH = new PlanEntryPriority("high");

    public static final PlanEntryPriority MEDIUM = new PlanEntryPriority("medium");

    public static final PlanEntryPriority LOW = new PlanEntryPriority("low");

    public PlanEntryPriority {
        Objects.requireNonNull(value, "value");
    }

    @Override
    public String toString() {
        return value;
    }
}
