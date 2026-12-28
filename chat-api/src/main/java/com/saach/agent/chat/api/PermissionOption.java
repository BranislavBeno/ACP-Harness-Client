package com.saach.agent.chat.api;

import org.jspecify.annotations.Nullable;

/** One answer the agent offers to a permission request; mirrors ACP's {@code PermissionOption}. */
public record PermissionOption(
        String optionId, @Nullable String name, @Nullable PermissionOptionKind kind) {}
