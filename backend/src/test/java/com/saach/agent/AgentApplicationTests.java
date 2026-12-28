package com.saach.agent;

import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;

// No window, no one to ask for permissions without one, and no stored harness profiles.
@SpringBootTest(
        properties = {
            "app.ui.mode=none",
            "spring.ai.acp.harness.permissions.policy=deny",
            "app.harnesses.file=target/no-harnesses.yaml"
        })
class AgentApplicationTests {

    @Test
    void contextLoads() {}
}
