package com.saach.agent.chat.api;

import java.util.Objects;

/**
 * A tool call's progress; mirrors ACP's {@code ToolCallStatus}, which is open, so values
 * beyond the constants are kept as sent.
 */
public record ToolCallStatus(String value) {

    public static final ToolCallStatus PENDING = new ToolCallStatus("pending");

    public static final ToolCallStatus IN_PROGRESS = new ToolCallStatus("in_progress");

    public static final ToolCallStatus COMPLETED = new ToolCallStatus("completed");

    public static final ToolCallStatus FAILED = new ToolCallStatus("failed");

    public ToolCallStatus {
        Objects.requireNonNull(value, "value");
    }

    @Override
    public String toString() {
        return value;
    }
}
