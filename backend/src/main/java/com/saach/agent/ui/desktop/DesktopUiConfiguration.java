package com.saach.agent.ui.desktop;

import com.saach.agent.chat.HarnessChatAgent;
import com.saach.agent.chat.HarnessPermissionPrompt;
import com.saach.agent.harness.HarnessHost;
import com.saach.agent.ui.UiProperties;
import com.saach.agent.ui.fx.FxDesktop;
import com.saach.agent.ui.fx.FxPermissionPrompt;
import org.jspecify.annotations.NullMarked;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.ConfigurableApplicationContext;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.env.Environment;

/**
 * The desktop chat, active unless {@code app.ui.mode} picks another front end. Hands it
 * the chat agent and the harness settings, and registers the {@code PermissionPrompt}
 * that {@code permissions.policy: ask} needs, which asks through the desktop's dialog.
 */
@Configuration(proxyBeanMethods = false)
@ConditionalOnProperty(name = "app.ui.mode", havingValue = "fx", matchIfMissing = true)
@EnableConfigurationProperties(UiProperties.class)
@NullMarked
class DesktopUiConfiguration {

    @Bean
    FxPermissionPrompt fxPermissionPrompt() {
        return new FxPermissionPrompt();
    }

    @Bean
    HarnessPermissionPrompt harnessPermissionPrompt(FxPermissionPrompt prompt) {
        return new HarnessPermissionPrompt(prompt);
    }

    @Bean
    DesktopLauncher desktopLauncher(
            HarnessChatAgent agent,
            HarnessHost harness,
            FxPermissionPrompt permissions,
            UiProperties properties,
            Environment environment,
            ConfigurableApplicationContext context) {
        String title = properties.title() != null
                ? properties.title()
                : environment.getProperty("spring.application.name", "ACP harness client");
        FxDesktop.Options options = new FxDesktop.Options(title, properties.session(), properties.showThoughts());
        return new DesktopLauncher(desktop -> new FxDesktop(agent, harness, permissions, options, desktop), context);
    }
}
