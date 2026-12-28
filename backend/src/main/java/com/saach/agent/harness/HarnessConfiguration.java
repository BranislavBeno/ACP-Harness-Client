package com.saach.agent.harness;

import com.saach.agent.chat.HarnessChatAgent;
import java.nio.file.Path;
import org.jspecify.annotations.NullMarked;
import org.springaicommunity.acp.harness.permission.PermissionPrompt;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.env.ConfigurableEnvironment;

/**
 * The harness, whatever the UI: its profiles from {@code app.harnesses.file} (default
 * {@code ./harnesses.yaml}), the {@link HarnessHost} running it, and the chat agent on top.
 */
@Configuration(proxyBeanMethods = false)
@NullMarked
class HarnessConfiguration {

    @Bean
    HarnessProfileStore harnessProfileStore(@Value("${app.harnesses.file:harnesses.yaml}") Path file) {
        return new HarnessProfileStore(file);
    }

    @Bean(initMethod = "start", destroyMethod = "close")
    HarnessHost harnessHost(
            ConfigurableEnvironment environment, HarnessProfileStore store, ObjectProvider<PermissionPrompt> prompt) {
        return new HarnessHost(environment, store, prompt.getIfAvailable());
    }

    @Bean
    HarnessChatAgent harnessChatAgent(HarnessHost host) {
        return new HarnessChatAgent(host::client);
    }
}
