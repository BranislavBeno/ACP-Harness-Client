package com.saach.agent.ui.fx;

import com.saach.agent.chat.api.HarnessProfile;
import com.saach.agent.chat.api.HarnessProfile.PermissionPolicy;
import java.net.URI;
import java.net.URISyntaxException;
import java.util.ArrayList;
import java.util.Collection;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import org.jspecify.annotations.NullMarked;
import org.jspecify.annotations.Nullable;

/** The harness settings form's logic, without JavaFX: reading fields, defaults and checks. */
@NullMarked
final class HarnessProfileForm {

    static final String DEFAULT_RUNTIME = "goose";

    static final String DEFAULT_WORKSPACE = "./workspace";

    private HarnessProfileForm() {}

    /** What the form's fields hold, as typed. */
    record Fields(
            String name,
            String runtime,
            String model,
            String mode,
            String providerId,
            String providerApiType,
            String providerBaseUrl,
            String apiKeyEnv,
            PermissionPolicy permissionPolicy,
            String workspace) {

        static Fields of(HarnessProfile profile) {
            return new Fields(
                    profile.name(),
                    profile.runtime(),
                    orEmpty(profile.model()),
                    orEmpty(profile.mode()),
                    orEmpty(profile.providerId()),
                    orEmpty(profile.providerApiType()),
                    orEmpty(profile.providerBaseUrl()),
                    orEmpty(profile.apiKeyEnv()),
                    profile.permissionPolicy(),
                    orEmpty(profile.workspace()));
        }

        /** The profile the fields describe, trimmed, with blank fields unset. */
        HarnessProfile toProfile() {
            return new HarnessProfile(
                    name.strip(),
                    runtime.strip(),
                    blankToNull(model),
                    blankToNull(mode),
                    blankToNull(providerId),
                    blankToNull(providerApiType),
                    blankToNull(providerBaseUrl),
                    blankToNull(apiKeyEnv),
                    permissionPolicy,
                    blankToNull(workspace));
        }
    }

    /** A new profile, named so it does not clash with any of {@code taken}. */
    static HarnessProfile newProfile(Collection<String> taken) {
        return new HarnessProfile(
                freeName("harness", taken),
                DEFAULT_RUNTIME,
                null,
                null,
                null,
                null,
                null,
                null,
                PermissionPolicy.ASK,
                DEFAULT_WORKSPACE);
    }

    /** A copy of {@code profile}, renamed so it does not clash with any of {@code taken}. */
    static HarnessProfile copyOf(HarnessProfile profile, Collection<String> taken) {
        return profile.withName(freeName(profile.name() + " copy", taken));
    }

    /** What is wrong with the profiles, one line per problem; empty when they can be saved. */
    static List<String> problems(List<HarnessProfile> profiles) {
        List<String> problems = new ArrayList<>();
        Set<String> names = new HashSet<>();
        for (HarnessProfile profile : profiles) {
            String name = profile.name();
            String label = name.isBlank() ? "A profile" : "'" + name + "'";
            if (name.isBlank()) {
                problems.add("A profile has no name");
            } else if (!names.add(name)) {
                problems.add("More than one profile is named '" + name + "'");
            }
            if (profile.runtime().isBlank()) {
                problems.add(label + " has no runtime");
            }
            String env = profile.apiKeyEnv();
            if (env != null && !HarnessProfile.isEnvName(env)) {
                problems.add(label + ": the API key must be an environment variable name, such as ACP_API_KEY");
            }
            String url = profile.providerBaseUrl();
            if (url != null && !isAbsoluteUrl(url)) {
                problems.add(label + ": '" + url + "' is not a valid URL");
            }
        }
        return problems;
    }

    /** A warning when the API key variable is named but not set here, otherwise null. */
    static @Nullable String apiKeyWarning(String apiKeyEnv) {
        String name = apiKeyEnv.strip();
        if (name.isEmpty() || !HarnessProfile.isEnvName(name)) {
            return null;
        }
        return System.getenv(name) == null ? name + " is not set in this environment" : null;
    }

    private static String freeName(String base, Collection<String> taken) {
        if (!taken.contains(base)) {
            return base;
        }
        int number = 2;
        while (taken.contains(base + " " + number)) {
            number++;
        }
        return base + " " + number;
    }

    private static boolean isAbsoluteUrl(String url) {
        try {
            return new URI(url).isAbsolute();
        } catch (URISyntaxException _) {
            return false;
        }
    }

    private static @Nullable String blankToNull(String value) {
        String stripped = value.strip();
        return stripped.isEmpty() ? null : stripped;
    }

    private static String orEmpty(@Nullable String value) {
        return value == null ? "" : value;
    }
}
