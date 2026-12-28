package com.saach.agent.harness;

import com.saach.agent.chat.api.HarnessProfile;
import com.saach.agent.chat.api.HarnessSettings;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.TreeSet;
import org.jspecify.annotations.NullMarked;
import org.jspecify.annotations.Nullable;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springaicommunity.acp.harness.client.AcpHarnessClient;
import org.springaicommunity.acp.harness.permission.PermissionPrompt;
import org.springaicommunity.acp.harness.runtime.AcpHarnessRuntime;
import org.springaicommunity.acp.harness.runtime.AcpHarnessRuntimeProvider;
import org.springframework.context.annotation.AnnotationConfigApplicationContext;
import org.springframework.core.env.ConfigurableEnvironment;

/**
 * Runs the ACP harness in a context of its own, so it can be restarted on another
 * configuration while the application, and its window, keep running.
 *
 * <p>
 * The harness context has no parent: the harness auto-configuration backs off from beans
 * it finds in ancestors, and nothing in the application is meant to stand in for its own.
 * With no profile active it runs on the application's configuration; with one, on the
 * profile's alone (see {@link HarnessEnvironment}).
 */
@NullMarked
public final class HarnessHost implements HarnessSettings, AutoCloseable {

    private static final Logger LOGGER = LoggerFactory.getLogger(HarnessHost.class);

    private final ConfigurableEnvironment environment;

    private final HarnessProfileStore store;

    private final @Nullable PermissionPrompt prompt;

    private @Nullable AnnotationConfigApplicationContext context;

    private volatile @Nullable AcpHarnessClient client;

    private @Nullable HarnessProfile running;

    /**
     * @param prompt who {@code permissions.policy: ask} asks, or null when nobody can be
     */
    public HarnessHost(
            ConfigurableEnvironment environment, HarnessProfileStore store, @Nullable PermissionPrompt prompt) {
        this.environment = environment;
        this.store = store;
        this.prompt = prompt;
    }

    /**
     * Starts the harness on the stored active profile, or on the application's
     * configuration when there is none or it cannot start.
     */
    public synchronized void start() {
        HarnessProfileStore.Stored stored = store.load();
        HarnessProfile profile = stored.find(stored.active());
        if (profile != null) {
            try {
                startOn(profile);
                return;
            } catch (RuntimeException ex) {
                LOGGER.error(
                        "Harness profile '{}' could not start, using the application's configuration instead",
                        profile.name(),
                        ex);
            }
        }
        startOn(null);
    }

    /** The running harness's client. */
    public AcpHarnessClient client() {
        AcpHarnessClient current = client;
        if (current == null) {
            throw new IllegalStateException("The harness is not running");
        }
        return current;
    }

    @Override
    public List<HarnessProfile> profiles() {
        return store.load().profiles();
    }

    @Override
    public synchronized @Nullable String active() {
        return running == null ? null : running.name();
    }

    @Override
    public synchronized void save(List<HarnessProfile> profiles) {
        HarnessProfileStore.Stored current = store.load();
        String active = current.active();
        boolean kept = profiles.stream().anyMatch(profile -> profile.name().equals(active));
        store.save(new HarnessProfileStore.Stored(profiles, kept ? active : null));
    }

    @Override
    public synchronized void activate(@Nullable String name) {
        HarnessProfileStore.Stored stored = store.load();
        HarnessProfile profile = null;
        if (name != null) {
            profile = stored.find(name);
            if (profile == null) {
                throw new IllegalArgumentException("There is no harness profile named '" + name + "'");
            }
        }
        HarnessProfile previous = running;
        try {
            startOn(profile);
        } catch (RuntimeException ex) {
            LOGGER.warn("Harness {} could not start, restoring {}", label(profile), label(previous), ex);
            try {
                startOn(previous);
            } catch (RuntimeException restoreFailure) {
                ex.addSuppressed(restoreFailure);
            }
            throw ex;
        }
        store.save(new HarnessProfileStore.Stored(stored.profiles(), name));
    }

    @Override
    public List<String> knownRuntimes() {
        AnnotationConfigApplicationContext current;
        synchronized (this) {
            current = context;
        }
        TreeSet<String> ids = new TreeSet<>();
        if (current == null) {
            return List.of();
        }
        current.getBeansOfType(AcpHarnessRuntime.class).values().forEach(runtime -> ids.add(runtime.id()));
        for (AcpHarnessRuntimeProvider provider :
                current.getBeansOfType(AcpHarnessRuntimeProvider.class).values()) {
            try {
                ids.addAll(provider.knownIds());
            } catch (RuntimeException ex) {
                LOGGER.debug("Could not list the runtimes {} knows: {}", provider, ex.getMessage());
            }
        }
        return List.copyOf(ids);
    }

    @Override
    public synchronized void close() {
        stop();
    }

    private void startOn(@Nullable HarnessProfile profile) {
        stop();
        Map<String, Object> properties = profile == null ? null : HarnessProperties.of(profile);
        ConfigurableEnvironment harness = HarnessEnvironment.of(environment, properties);
        if (profile != null && profile.apiKeyEnv() != null && !harness.containsProperty(profile.apiKeyEnv())) {
            throw new IllegalStateException("Harness profile '" + profile.name() + "' reads its API key from "
                    + profile.apiKeyEnv() + ", which is not set");
        }
        AnnotationConfigApplicationContext started = new AnnotationConfigApplicationContext();
        started.setDisplayName("ACP harness " + label(profile));
        started.setEnvironment(harness);
        if (prompt != null) {
            started.registerBean(PermissionPrompt.class, () -> prompt);
        }
        started.register(HarnessContextConfiguration.class);
        try {
            started.refresh();
        } catch (RuntimeException ex) {
            started.close();
            throw ex;
        }
        context = started;
        client = started.getBean(AcpHarnessClient.class);
        running = profile;
        LOGGER.info(
                "ACP harness {} started on runtime '{}'",
                label(profile),
                Objects.requireNonNull(client).runtimeId());
    }

    private void stop() {
        AnnotationConfigApplicationContext current = context;
        context = null;
        client = null;
        running = null;
        if (current != null) {
            current.close();
        }
    }

    private static String label(@Nullable HarnessProfile profile) {
        return profile == null ? "from the application's configuration" : "'" + profile.name() + "'";
    }
}
