package com.saach.agent.chat.api;

import java.util.Objects;
import java.util.regex.Pattern;
import org.jspecify.annotations.Nullable;

/**
 * A named harness configuration the person can switch to. When active it replaces the
 * application's whole harness configuration; unset values fall back to the harness's own
 * defaults, not to the application's.
 *
 * <p>
 * The API key is never held here, only the name of the environment variable that has it.
 *
 * @param name unique, shown in the UI
 * @param runtime the agent runtime id, e.g. {@code goose} or {@code github-copilot-cli}
 * @param model the model to ask the agent for
 * @param mode the session mode to ask the agent for
 * @param providerId the model provider, e.g. {@code openai}
 * @param providerApiType the provider's API flavour, e.g. {@code openai}
 * @param providerBaseUrl the provider's endpoint
 * @param apiKeyEnv the environment variable holding the provider's API key
 * @param permissionPolicy how the agent's permission requests are answered
 * @param workspace the agent's working directory, relative to where the application runs
 */
public record HarnessProfile(
        String name,
        String runtime,
        @Nullable String model,
        @Nullable String mode,
        @Nullable String providerId,
        @Nullable String providerApiType,
        @Nullable String providerBaseUrl,
        @Nullable String apiKeyEnv,
        PermissionPolicy permissionPolicy,
        @Nullable String workspace) {

    private static final Pattern ENV_NAME = Pattern.compile("[A-Za-z_][A-Za-z0-9_]*");

    public HarnessProfile {
        Objects.requireNonNull(name, "name");
        Objects.requireNonNull(runtime, "runtime");
        Objects.requireNonNull(permissionPolicy, "permissionPolicy");
    }

    /** Whether {@code name} can name an environment variable. */
    public static boolean isEnvName(String name) {
        return ENV_NAME.matcher(name).matches();
    }

    public HarnessProfile withName(String newName) {
        return new HarnessProfile(
                newName,
                runtime,
                model,
                mode,
                providerId,
                providerApiType,
                providerBaseUrl,
                apiKeyEnv,
                permissionPolicy,
                workspace);
    }

    /** How the agent's permission requests are answered, as in the harness's {@code permissions.policy}. */
    public enum PermissionPolicy {
        /** Ask the person, in a dialog. */
        ASK,
        DENY,
        ALLOWLIST,
        AUTO_APPROVE
    }
}
