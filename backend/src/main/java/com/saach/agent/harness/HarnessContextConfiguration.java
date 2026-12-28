package com.saach.agent.harness;

import com.saach.agent.chat.PermissionCapture;
import com.saach.agent.registry.WindowsCopilotRuntime;
import org.springaicommunity.acp.harness.boot.AcpAutoConfiguration;
import org.springframework.boot.autoconfigure.ImportAutoConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;

/**
 * What runs in the harness context: the harness auto-configuration (which brings the
 * registry and the bundled runtimes along), the Windows Copilot runtime, and the
 * permission capture, which has to live where the settings bean is made.
 *
 * <p>
 * Deliberately not a {@code @Configuration}, so the application's component scan leaves
 * it to {@link HarnessHost}.
 */
@ImportAutoConfiguration(AcpAutoConfiguration.class)
@Import(WindowsCopilotRuntime.class)
class HarnessContextConfiguration {

    @Bean
    static PermissionCapture permissionCapture() {
        return new PermissionCapture();
    }
}
