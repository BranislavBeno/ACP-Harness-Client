package com.saach.agent.chat.api;

import java.util.List;
import org.jspecify.annotations.Nullable;

/**
 * The harness profiles the person has set up, and which one the agent runs on. No active
 * profile means the application's own configuration.
 *
 * <p>
 * All methods may block, so callers keep them off the UI thread.
 */
public interface HarnessSettings {

    List<HarnessProfile> profiles();

    /** The name of the active profile, or null when the application's configuration is used. */
    @Nullable String active();

    /**
     * Replaces all profiles and stores them. The active profile keeps running as it was
     * started until it is activated again.
     * @throws IllegalArgumentException when the profiles are invalid, e.g. names repeat
     * @throws java.io.UncheckedIOException when they cannot be stored
     */
    void save(List<HarnessProfile> profiles);

    /**
     * Restarts the agent on a profile, ending every open session. When the agent cannot
     * start on it, the previous configuration is restored and the error rethrown.
     * @param name a saved profile's name, or null for the application's configuration
     */
    void activate(@Nullable String name);

    /** Runtime ids the agent can run on, for suggestions; others may work too. */
    List<String> knownRuntimes();
}
