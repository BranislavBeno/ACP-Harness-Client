package com.saach.agent.ui;

import org.jspecify.annotations.Nullable;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;

/**
 * Which front end talks to the agent, and how the desktop one looks.
 *
 * @param mode {@code fx} for the desktop window, {@code none} for no UI
 * @param title the desktop window title; {@code spring.application.name} when unset
 * @param session the name of the desktop chat's first session; later ones are numbered
 * @param showThoughts whether the agent's surfaced reasoning appears in the transcript
 */
@ConfigurationProperties("app.ui")
public record UiProperties(
        @DefaultValue("fx") Mode mode,
        @Nullable String title,
        @DefaultValue("desktop") String session,
        @DefaultValue("true") boolean showThoughts) {

    public enum Mode {
        FX,
        NONE
    }
}
