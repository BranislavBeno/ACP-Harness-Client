package com.saach.agent.chat.api;

import org.jspecify.annotations.Nullable;

/**
 * How a portable option ({@code MODEL}, {@code PROVIDER}, {@code MODE}) was applied when a
 * session opened; mirrors the harness's {@code OptionResolution}.
 * @param option the option's name
 * @param requested the configured value, or null when none was
 * @param applied the value in effect, when known
 * @param detail why it was not applied, or how it was
 */
public record OptionResolution(
        String option,
        @Nullable String requested,
        @Nullable String applied,
        Mechanism mechanism,
        @Nullable String detail) {

    public enum Mechanism {
        NOT_REQUESTED(false),
        CONFIG_OPTION(true),
        ENDPOINT(true),
        SESSION_MODE(true),
        PROVIDERS_SET(true),
        OUT_OF_BAND(true),
        UNSUPPORTED(false);

        private final boolean applied;

        Mechanism(boolean applied) {
            this.applied = applied;
        }

        public boolean applied() {
            return applied;
        }
    }

    public boolean isApplied() {
        return mechanism.applied();
    }
}
