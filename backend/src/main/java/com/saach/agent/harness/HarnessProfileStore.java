package com.saach.agent.harness;

import com.saach.agent.chat.api.HarnessProfile;
import com.saach.agent.chat.api.HarnessProfile.PermissionPolicy;
import java.io.IOException;
import java.io.Reader;
import java.io.UncheckedIOException;
import java.io.Writer;
import java.net.URI;
import java.net.URISyntaxException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import org.jspecify.annotations.NullMarked;
import org.jspecify.annotations.Nullable;
import org.yaml.snakeyaml.DumperOptions;
import org.yaml.snakeyaml.LoaderOptions;
import org.yaml.snakeyaml.Yaml;
import org.yaml.snakeyaml.constructor.SafeConstructor;
import org.yaml.snakeyaml.representer.Representer;

/**
 * Reads and writes the harness profiles file, e.g.
 *
 * <pre>{@code
 * active: work
 * harnesses:
 *   - name: work
 *     runtime: goose
 *     model: glm-5.3-flash
 *     provider:
 *       id: openai
 *       api-type: openai
 *       base-url: https://example.com/v1
 *       api-key-env: ACP_API_KEY
 *     permissions: ask
 *     workspace: ./workspace
 * }</pre>
 *
 * A missing file means no profiles. API keys are only ever referenced by environment
 * variable name.
 */
@NullMarked
public final class HarnessProfileStore {

    /** What the file holds. */
    public record Stored(
            List<HarnessProfile> profiles, @Nullable String active) {

        public static final Stored EMPTY = new Stored(List.of(), null);

        public Stored {
            profiles = List.copyOf(profiles);
        }

        public @Nullable HarnessProfile find(@Nullable String name) {
            return profiles.stream()
                    .filter(profile -> profile.name().equals(name))
                    .findFirst()
                    .orElse(null);
        }
    }

    private final Path file;

    public HarnessProfileStore(Path file) {
        this.file = file;
    }

    public Path file() {
        return file;
    }

    public Stored load() {
        if (!Files.isRegularFile(file)) {
            return Stored.EMPTY;
        }
        try (Reader reader = Files.newBufferedReader(file, StandardCharsets.UTF_8)) {
            Object root = new Yaml(new SafeConstructor(new LoaderOptions())).load(reader);
            if (!(root instanceof Map<?, ?> map)) {
                return Stored.EMPTY;
            }
            List<HarnessProfile> profiles = new ArrayList<>();
            if (map.get("harnesses") instanceof List<?> entries) {
                for (Object entry : entries) {
                    if (entry instanceof Map<?, ?> values) {
                        profiles.add(profile(values));
                    }
                }
            }
            validate(profiles);
            String active = text(map.get("active"));
            return new Stored(
                    profiles, active != null && new Stored(profiles, null).find(active) != null ? active : null);
        } catch (IOException ex) {
            throw new UncheckedIOException("Cannot read " + file, ex);
        } catch (RuntimeException ex) {
            throw new IllegalStateException("Cannot read " + file + ": " + ex.getMessage(), ex);
        }
    }

    public void save(Stored stored) {
        validate(stored.profiles());
        Map<String, Object> root = new LinkedHashMap<>();
        if (stored.active() != null) {
            root.put("active", stored.active());
        }
        root.put(
                "harnesses",
                stored.profiles().stream().map(HarnessProfileStore::values).toList());
        DumperOptions options = new DumperOptions();
        options.setDefaultFlowStyle(DumperOptions.FlowStyle.BLOCK);
        options.setIndicatorIndent(2);
        options.setIndentWithIndicator(true);
        try {
            Path parent = file.toAbsolutePath().getParent();
            if (parent != null) {
                Files.createDirectories(parent);
            }
            try (Writer writer = Files.newBufferedWriter(file, StandardCharsets.UTF_8)) {
                new Yaml(new Representer(options), options).dump(root, writer);
            }
        } catch (IOException ex) {
            throw new UncheckedIOException("Cannot write " + file, ex);
        }
    }

    /**
     * Checks what the UI cannot be trusted to: names are present and unique, runtimes
     * set, API keys only referenced by environment variable, URLs absolute.
     * @throws IllegalArgumentException naming the first problem
     */
    public static void validate(List<HarnessProfile> profiles) {
        Set<String> names = new HashSet<>();
        for (HarnessProfile profile : profiles) {
            String name = profile.name();
            if (name.isBlank()) {
                throw new IllegalArgumentException("A harness profile has no name");
            }
            if (!names.add(name)) {
                throw new IllegalArgumentException("There is more than one harness profile named '" + name + "'");
            }
            if (profile.runtime().isBlank()) {
                throw new IllegalArgumentException("Harness profile '" + name + "' has no runtime");
            }
            String env = profile.apiKeyEnv();
            if (env != null && !HarnessProfile.isEnvName(env)) {
                throw new IllegalArgumentException("Harness profile '" + name + "': '" + env
                        + "' is not an environment variable name; API keys are only read from the environment");
            }
            String url = profile.providerBaseUrl();
            if (url != null) {
                try {
                    if (!new URI(url).isAbsolute()) {
                        throw new URISyntaxException(url, "not absolute");
                    }
                } catch (URISyntaxException ex) {
                    throw new IllegalArgumentException(
                            "Harness profile '" + name + "': '" + url + "' is not a valid URL", ex);
                }
            }
        }
    }

    private static HarnessProfile profile(Map<?, ?> values) {
        Map<?, ?> provider = values.get("provider") instanceof Map<?, ?> map ? map : Map.of();
        String policy = text(values.get("permissions"));
        return new HarnessProfile(
                orEmpty(text(values.get("name"))),
                orEmpty(text(values.get("runtime"))),
                text(values.get("model")),
                text(values.get("mode")),
                text(provider.get("id")),
                text(provider.get("api-type")),
                text(provider.get("base-url")),
                text(provider.get("api-key-env")),
                policy == null
                        ? PermissionPolicy.ASK
                        : PermissionPolicy.valueOf(
                                policy.strip().replace('-', '_').toUpperCase(Locale.ROOT)),
                text(values.get("workspace")));
    }

    private static Map<String, Object> values(HarnessProfile profile) {
        Map<String, Object> values = new LinkedHashMap<>();
        values.put("name", profile.name());
        values.put("runtime", profile.runtime());
        putIfSet(values, "model", profile.model());
        putIfSet(values, "mode", profile.mode());
        Map<String, Object> provider = new LinkedHashMap<>();
        putIfSet(provider, "id", profile.providerId());
        putIfSet(provider, "api-type", profile.providerApiType());
        putIfSet(provider, "base-url", profile.providerBaseUrl());
        putIfSet(provider, "api-key-env", profile.apiKeyEnv());
        if (!provider.isEmpty()) {
            values.put("provider", provider);
        }
        values.put("permissions", HarnessProperties.policyValue(profile.permissionPolicy()));
        putIfSet(values, "workspace", profile.workspace());
        return values;
    }

    private static void putIfSet(Map<String, Object> values, String key, @Nullable String value) {
        if (value != null) {
            values.put(key, value);
        }
    }

    private static @Nullable String text(@Nullable Object value) {
        if (value == null) {
            return null;
        }
        String text = value.toString().strip();
        return text.isEmpty() ? null : text;
    }

    private static String orEmpty(@Nullable String value) {
        return value == null ? "" : value;
    }
}
