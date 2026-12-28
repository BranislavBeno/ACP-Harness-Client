package com.saach.agent;

import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.builder.SpringApplicationBuilder;

// The harness runs in a restartable context of its own (HarnessHost), not in this one.
@SpringBootApplication(
        excludeName = {
            "org.springaicommunity.acp.harness.boot.AcpAutoConfiguration",
            "org.springaicommunity.acp.harness.boot.AcpWebFluxAutoConfiguration",
            "org.springaicommunity.acp.harness.boot.AcpChatModelAutoConfiguration"
        })
public class AgentApplication {

    public static void main(String[] args) {
        // Not headless: the default UI is a desktop window.
        new SpringApplicationBuilder(AgentApplication.class).headless(false).run(args);
    }
}
