package com.saach.agent.chat.api;

import org.jspecify.annotations.Nullable;

/**
 * Asks a person whether the agent may run a tool. Called on an agent thread, which blocks
 * until the answer; when the turn ends first, that thread is interrupted and the prompt
 * should give up, answering null.
 */
@FunctionalInterface
public interface PermissionPrompt {

    /** @return the chosen option, or null for canceled */
    @Nullable PermissionOption ask(PermissionQuestion question);
}
