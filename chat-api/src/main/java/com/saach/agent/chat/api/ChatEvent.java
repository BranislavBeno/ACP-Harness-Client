package com.saach.agent.chat.api;

import java.util.List;
import org.jspecify.annotations.Nullable;

/** What happens during a turn; mirrors the harness's {@code AcpHarnessEvent}. */
public sealed interface ChatEvent {

    /** Whether the turn is over after this event. */
    default boolean terminal() {
        return this instanceof Completed || this instanceof Failed;
    }

    /** A piece of the answer. */
    record Text(String text) implements ChatEvent {}

    /** A piece of the agent's surfaced reasoning. */
    record Thought(String text) implements ChatEvent {}

    record ToolCallStarted(
            String id,
            @Nullable String title,
            @Nullable ToolKind kind,
            @Nullable ToolCallStatus status) implements ChatEvent {

        public ToolCallStarted(String id, @Nullable String title, @Nullable ToolKind kind) {
            this(id, title, kind, null);
        }
    }

    /** {@code status} and {@code content} are null when unchanged. */
    record ToolCallUpdated(
            String id,
            @Nullable ToolCallStatus status,
            @Nullable List<ToolCallContent> content) implements ChatEvent {}

    /** The agent's whole current plan. */
    record PlanUpdated(List<PlanEntry> entries) implements ChatEvent {}

    record UsageUpdated(
            long contextUsed,
            long contextSize,
            @Nullable Double costAmount,
            @Nullable String costCurrency) implements ChatEvent {

        /** The share of the context window in use, or null when its size is unknown. */
        public @Nullable Double contextFraction() {
            return contextSize > 0 ? (double) contextUsed / contextSize : null;
        }
    }

    record ModeChanged(String modeId) implements ChatEvent {}

    /** The session's configuration options changed; their values are not carried over. */
    record ConfigChanged() implements ChatEvent {}

    record Completed(@Nullable StopReason reason) implements ChatEvent {}

    record Failed(Throwable cause) implements ChatEvent {}
}
