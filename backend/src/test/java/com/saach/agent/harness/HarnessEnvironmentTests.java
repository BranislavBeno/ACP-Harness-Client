package com.saach.agent.harness;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.Map;
import org.junit.jupiter.api.Test;
import org.springframework.core.env.ConfigurableEnvironment;
import org.springframework.core.env.MapPropertySource;
import org.springframework.core.env.StandardEnvironment;
import org.springframework.core.env.SystemEnvironmentPropertySource;

class HarnessEnvironmentTests {

    private final StandardEnvironment application = new StandardEnvironment();

    HarnessEnvironmentTests() {
        application
                .getPropertySources()
                .addFirst(new MapPropertySource(
                        "application",
                        Map.of(
                                "spring.ai.acp.harness.runtime", "goose",
                                "spring.ai.acp.harness.provider.base-url", "https://app.example.com",
                                "app.ui.mode", "fx")));
        application
                .getPropertySources()
                .addLast(new SystemEnvironmentPropertySource(
                        "env",
                        Map.of(
                                "SPRING_AI_ACP_HARNESS_MODEL", "from-env",
                                "MY_KEY", "secret")));
    }

    @Test
    void withoutProfileTheApplicationsHarnessSettingsApply() {
        ConfigurableEnvironment harness = HarnessEnvironment.of(application, null);

        assertThat(harness.getProperty("spring.ai.acp.harness.runtime")).isEqualTo("goose");
        assertThat(harness.getProperty("spring.ai.acp.harness.provider.base-url"))
                .isEqualTo("https://app.example.com");
    }

    @Test
    void profileReplacesEveryHarnessSettingButKeepsTheRest() {
        ConfigurableEnvironment harness = HarnessEnvironment.of(
                application,
                Map.of(
                        "spring.ai.acp.harness.runtime", "github-copilot-cli",
                        "spring.ai.acp.harness.provider.api-key", "${MY_KEY}"));

        assertThat(harness.getProperty("spring.ai.acp.harness.runtime")).isEqualTo("github-copilot-cli");
        assertThat(harness.getProperty("spring.ai.acp.harness.provider.base-url"))
                .isNull();
        assertThat(harness.getProperty("SPRING_AI_ACP_HARNESS_MODEL")).isNull();
        assertThat(harness.getProperty("spring.ai.acp.harness.provider.api-key"))
                .isEqualTo("secret");
        assertThat(harness.getProperty("app.ui.mode")).isEqualTo("fx");
    }
}
