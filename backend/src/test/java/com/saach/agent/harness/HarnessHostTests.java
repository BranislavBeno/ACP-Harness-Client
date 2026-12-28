package com.saach.agent.harness;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatIllegalStateException;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.saach.agent.chat.api.HarnessProfile;
import com.saach.agent.chat.api.HarnessProfile.PermissionPolicy;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.core.env.MapPropertySource;
import org.springframework.core.env.StandardEnvironment;

class HarnessHostTests {

    @TempDir
    Path dir;

    private HarnessProfileStore store;

    private HarnessHost host;

    @BeforeEach
    void start() {
        StandardEnvironment application = new StandardEnvironment();
        application
                .getPropertySources()
                .addFirst(new MapPropertySource(
                        "application",
                        Map.of(
                                "spring.ai.acp.harness.runtime", "goose",
                                "spring.ai.acp.harness.permissions.policy", "deny",
                                "spring.ai.acp.harness.workspace", dir.toString())));
        store = new HarnessProfileStore(dir.resolve("harnesses.yaml"));
        store.save(new HarnessProfileStore.Stored(
                List.of(
                        profile("other", "goose", null),
                        profile("broken", "no-such-runtime", null),
                        profile("keyless", "goose", "NO_SUCH_VARIABLE_FOR_TESTS")),
                null));
        host = new HarnessHost(application, store, null);
        host.start();
    }

    @AfterEach
    void stop() {
        host.close();
    }

    @Test
    void startsOnTheApplicationsConfigurationAndSwitchesToAProfile() {
        assertThat(host.active()).isNull();
        assertThat(host.client().runtimeId()).isEqualTo("goose");

        host.activate("other");

        assertThat(host.active()).isEqualTo("other");
        assertThat(store.load().active()).isEqualTo("other");
        assertThat(host.knownRuntimes()).contains("goose", "github-copilot-cli");
    }

    @Test
    void profileThatCannotStartLeavesThePreviousOneRunning() {
        host.activate("other");

        assertThatThrownBy(() -> host.activate("broken")).hasStackTraceContaining("no-such-runtime");
        assertThatIllegalStateException()
                .isThrownBy(() -> host.activate("keyless"))
                .withMessageContaining("NO_SUCH_VARIABLE_FOR_TESTS");

        assertThat(host.active()).isEqualTo("other");
        assertThat(host.client().runtimeId()).isEqualTo("goose");
        assertThat(store.load().active()).isEqualTo("other");
    }

    private HarnessProfile profile(String name, String runtime, String apiKeyEnv) {
        return new HarnessProfile(
                name, runtime, null, null, null, null, null, apiKeyEnv, PermissionPolicy.DENY, dir.toString());
    }
}
