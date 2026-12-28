package com.saach.agent.chat;

import com.agentclientprotocol.sdk.spec.AcpSchema;
import com.saach.agent.chat.api.PermissionOption;
import org.jspecify.annotations.NullMarked;
import org.jspecify.annotations.Nullable;
import org.springaicommunity.acp.harness.permission.PermissionPrompt;
import org.springaicommunity.acp.harness.permission.PermissionQuestion;

/**
 * The harness's {@link PermissionPrompt}, asking a chat API prompt: hands it the question
 * together with the tool's full input (see {@link PermissionCapture}) and maps the chosen
 * option back to the agent's. Runs on the harness's thread, so interruption reaches the
 * delegate unchanged.
 */
@NullMarked
public final class HarnessPermissionPrompt implements PermissionPrompt {

    private final com.saach.agent.chat.api.PermissionPrompt delegate;

    public HarnessPermissionPrompt(com.saach.agent.chat.api.PermissionPrompt delegate) {
        this.delegate = delegate;
    }

    @Override
    public AcpSchema.@Nullable PermissionOption ask(PermissionQuestion question) {
        PermissionOption chosen = delegate.ask(HarnessMapping.question(question, PermissionCapture.current()));
        if (chosen == null) {
            return null;
        }
        return question.options().stream()
                .filter(option -> chosen.optionId().equals(option.optionId()))
                .findFirst()
                .orElse(null);
    }
}
