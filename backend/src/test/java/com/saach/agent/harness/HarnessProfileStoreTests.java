package com.saach.agent.harness;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatIllegalArgumentException;

import com.saach.agent.chat.api.HarnessProfile;
import com.saach.agent.chat.api.HarnessProfile.PermissionPolicy;
import java.nio.file.Path;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class HarnessProfileStoreTests {

    private static final HarnessProfile FULL = new HarnessProfile(
            "work",
            "goose",
            "glm-5.3-flash",
            "auto",
            "openai",
            "openai",
            "https://example.com/v1",
            "ACP_API_KEY",
            PermissionPolicy.AUTO_APPROVE,
            "./workspace");

    private static final HarnessProfile MINIMAL = new HarnessProfile(
            "copilot", "github-copilot-cli", null, null, null, null, null, null, PermissionPolicy.ASK, null);

    @TempDir
    Path dir;

    @Test
    void savedProfilesAndActiveOneReadBack() {
        HarnessProfileStore store = new HarnessProfileStore(dir.resolve("sub/harnesses.yaml"));

        store.save(new HarnessProfileStore.Stored(List.of(FULL, MINIMAL), "copilot"));

        HarnessProfileStore.Stored read = store.load();
        assertThat(read.profiles()).containsExactly(FULL, MINIMAL);
        assertThat(read.active()).isEqualTo("copilot");
    }

    @Test
    void missingFileHasNoProfiles() {
        assertThat(new HarnessProfileStore(dir.resolve("none.yaml")).load())
                .isEqualTo(HarnessProfileStore.Stored.EMPTY);
    }

    @Test
    void activeNameOfNoProfileIsDropped() {
        HarnessProfileStore store = new HarnessProfileStore(dir.resolve("harnesses.yaml"));
        store.save(new HarnessProfileStore.Stored(List.of(FULL), "gone"));

        assertThat(store.load().active()).isNull();
    }

    @Test
    void rejectsRepeatedNamesAndLiteralKeys() {
        assertThatIllegalArgumentException()
                .isThrownBy(() -> HarnessProfileStore.validate(List.of(FULL, FULL)))
                .withMessageContaining("more than one");
        assertThatIllegalArgumentException()
                .isThrownBy(() -> HarnessProfileStore.validate(List.of(new HarnessProfile(
                        "k", "goose", null, null, null, null, null, "sk-123-secret", PermissionPolicy.ASK, null))))
                .withMessageContaining("environment variable");
    }

    @Test
    void profileMapsToHarnessPropertiesWithTheKeyFromTheEnvironment() {
        assertThat(HarnessProperties.of(FULL))
                .containsEntry("spring.ai.acp.harness.runtime", "goose")
                .containsEntry("spring.ai.acp.harness.provider.base-url", "https://example.com/v1")
                .containsEntry("spring.ai.acp.harness.provider.api-key", "${ACP_API_KEY}")
                .containsEntry("spring.ai.acp.harness.permissions.policy", "auto-approve");
        assertThat(HarnessProperties.of(MINIMAL))
                .containsOnlyKeys("spring.ai.acp.harness.runtime", "spring.ai.acp.harness.permissions.policy");
    }
}
