package com.saach.agent.chat;

import static org.assertj.core.api.Assertions.assertThat;

import com.agentclientprotocol.sdk.spec.AcpSchema;
import java.nio.file.Path;
import java.util.List;
import java.util.concurrent.atomic.AtomicReference;
import org.junit.jupiter.api.Test;
import org.springaicommunity.acp.harness.config.AcpHarnessSettings;

class PermissionCaptureTests {

    private static final AcpSchema.PermissionOption ALLOW =
            new AcpSchema.PermissionOption("allow", "Allow", AcpSchema.PermissionOptionKind.ALLOW_ONCE);

    @Test
    void rebuiltSettingsExposeTheRequestWhileDecidingAndKeepEverythingElse() {
        AtomicReference<AcpSchema.RequestPermissionRequest> seen = new AtomicReference<>();
        AcpHarnessSettings settings = AcpHarnessSettings.builder(
                        "goose", Path.of(".").toAbsolutePath())
                .permissions((toolName, options) -> {
                    seen.set(PermissionCapture.current());
                    return options.getFirst();
                })
                .build();
        AcpSchema.ToolCallUpdate call = new AcpSchema.ToolCallUpdate(
                "t1", "shell", null, AcpSchema.ToolKind.EXECUTE, null, null, null, null, null, null);
        AcpSchema.RequestPermissionRequest request = new AcpSchema.RequestPermissionRequest("s", call, List.of(ALLOW));

        AcpHarnessSettings wrapped = (AcpHarnessSettings)
                new PermissionCapture().postProcessAfterInitialization(settings, "acpHarnessSettings");

        assertThat(wrapped.permissions().decide(request, "shell")).isEqualTo(ALLOW);
        assertThat(seen.get()).isSameAs(request);
        assertThat(PermissionCapture.current()).isNull();
        assertThat(wrapped.workspace()).isEqualTo(settings.workspace());
    }
}
