package com.saach.agent.chat.api;

import java.util.List;
import org.jspecify.annotations.Nullable;

/**
 * A permission request; mirrors the harness's {@code PermissionQuestion}, plus what the
 * tool call will actually do, since agents shorten its title (goose cuts a shell command
 * to its first few words).
 * @param rawInput the tool's input as the agent sent it (JSON as maps, lists and scalars)
 * @param content what the tool call carries, e.g. a diff
 */
public record PermissionQuestion(
        @Nullable String toolName,
        @Nullable String title,
        @Nullable ToolKind kind,
        List<PermissionOption> options,
        @Nullable Object rawInput,
        @Nullable List<ToolCallContent> content) {

    public PermissionQuestion {
        options = List.copyOf(options);
    }

    /** The agent's title, or else the tool's name. */
    public String describe() {
        if (title != null && !title.isBlank()) {
            return title.strip();
        }
        return toolName != null ? toolName : "an unnamed tool";
    }
}
