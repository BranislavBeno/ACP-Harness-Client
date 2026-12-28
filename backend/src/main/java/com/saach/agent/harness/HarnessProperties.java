package com.saach.agent.harness;

import com.saach.agent.chat.api.HarnessProfile;
import com.saach.agent.chat.api.HarnessProfile.PermissionPolicy;
import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;
import org.jspecify.annotations.NullMarked;
import org.jspecify.annotations.Nullable;

/** A harness profile as the {@code spring.ai.acp.harness.*} properties it stands for. */
@NullMarked
final class HarnessProperties {

    static final String PREFIX = "spring.ai.acp.harness.";

    private HarnessProperties() {}

    static Map<String, Object> of(HarnessProfile profile) {
        Map<String, Object> properties = new LinkedHashMap<>();
        properties.put(PREFIX + "runtime", profile.runtime());
        putIfSet(properties, "model", profile.model());
        putIfSet(properties, "mode", profile.mode());
        putIfSet(properties, "provider.id", profile.providerId());
        putIfSet(properties, "provider.api-type", profile.providerApiType());
        putIfSet(properties, "provider.base-url", profile.providerBaseUrl());
        if (profile.apiKeyEnv() != null) {
            // Resolved from the environment when the harness binds it, never stored.
            properties.put(PREFIX + "provider.api-key", "${" + profile.apiKeyEnv() + "}");
        }
        properties.put(PREFIX + "permissions.policy", policyValue(profile.permissionPolicy()));
        putIfSet(properties, "workspace", profile.workspace());
        return properties;
    }

    static String policyValue(PermissionPolicy policy) {
        return policy.name().toLowerCase(Locale.ROOT).replace('_', '-');
    }

    /**
     * Whether a property, in any of the forms relaxed binding accepts (including
     * {@code SPRING_AI_ACP_HARNESS_MODEL}), configures the harness.
     */
    static boolean isHarnessKey(String name) {
        String normalized = name.toLowerCase(Locale.ROOT).replace('_', '.').replace("-", "");
        return normalized.equals("spring.ai.acp.harness") || normalized.startsWith(PREFIX);
    }

    private static void putIfSet(Map<String, Object> properties, String key, @Nullable String value) {
        if (value != null) {
            properties.put(PREFIX + key, value);
        }
    }
}
