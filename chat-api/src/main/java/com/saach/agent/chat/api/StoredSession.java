package com.saach.agent.chat.api;

import java.nio.file.Path;
import java.time.Instant;
import org.jspecify.annotations.Nullable;

/** A conversation the agent has stored; mirrors the harness's {@code StoredSession}. */
public record StoredSession(
        String sessionId,
        @Nullable Path cwd,
        @Nullable String title,
        @Nullable Instant updatedAt) {}
