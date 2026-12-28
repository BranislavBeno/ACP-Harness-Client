package com.saach.agent.chat.api;

import java.util.Objects;

/** Mirrors ACP's open {@code PermissionOptionKind}. */
public record PermissionOptionKind(String value) {

    public static final PermissionOptionKind ALLOW_ONCE = new PermissionOptionKind("allow_once");

    public static final PermissionOptionKind ALLOW_ALWAYS = new PermissionOptionKind("allow_always");

    public static final PermissionOptionKind REJECT_ONCE = new PermissionOptionKind("reject_once");

    public static final PermissionOptionKind REJECT_ALWAYS = new PermissionOptionKind("reject_always");

    public PermissionOptionKind {
        Objects.requireNonNull(value, "value");
    }

    @Override
    public String toString() {
        return value;
    }
}
