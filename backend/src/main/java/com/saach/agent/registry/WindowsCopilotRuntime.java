package com.saach.agent.registry;

import com.agentclientprotocol.sdk.spec.AcpSchema;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import org.jspecify.annotations.Nullable;
import org.springaicommunity.acp.harness.config.AcpHarnessSettings;
import org.springaicommunity.acp.harness.registry.AcpHarnessInstaller;
import org.springaicommunity.acp.harness.registry.AcpHarnessRegistry;
import org.springaicommunity.acp.harness.registry.RegistryAcpHarnessRuntime;
import org.springaicommunity.acp.harness.registry.RegistryEntry;
import org.springaicommunity.acp.harness.runtime.AcpHarnessLaunchSpec;
import org.springaicommunity.acp.harness.runtime.AcpHarnessRuntime;
import org.springframework.context.annotation.Bean;

/**
 * Registers GitHub Copilot as an adapter so it wins over the registry provider, and
 * launches {@code npx} through {@code cmd /c} on Windows, where Java cannot start the
 * {@code npx.cmd} shim directly.
 *
 * <p>
 * Imported into the harness context by {@code HarnessContextConfiguration}, where the
 * registry beans it needs live; not a {@code @Configuration}, so the application's
 * component scan leaves it alone.
 */
public class WindowsCopilotRuntime {

    static final String ID = "github-copilot-cli";

    @Bean
    AcpHarnessRuntime githubCopilotCliRuntime(AcpHarnessRegistry registry, AcpHarnessInstaller installer) {
        return new CopilotRuntime(registry, installer);
    }

    static final class CopilotRuntime implements AcpHarnessRuntime {

        private static final boolean WINDOWS =
                System.getProperty("os.name", "").toLowerCase(Locale.ROOT).contains("win");

        private final AcpHarnessRegistry registry;

        private final AcpHarnessInstaller installer;

        CopilotRuntime(AcpHarnessRegistry registry, AcpHarnessInstaller installer) {
            this.registry = registry;
            this.installer = installer;
        }

        @Override
        public String id() {
            return ID;
        }

        @Override
        public AcpHarnessLaunchSpec launch(AcpHarnessSettings settings) {
            AcpHarnessLaunchSpec spec = delegate().launch(settings);
            if (WINDOWS
                    && spec
                            instanceof
                            AcpHarnessLaunchSpec.Stdio(String command, List<String> args1, Map<String, String> env)
                    && command.equals("npx")) {
                List<String> args = new ArrayList<>(List.of("/c", "npx"));
                args.addAll(args1);
                return new AcpHarnessLaunchSpec.Stdio("cmd", args, env);
            }
            return spec;
        }

        @Override
        public @Nullable String toolNameOf(AcpSchema.@Nullable ToolCallUpdate toolCall) {
            return delegate().toolNameOf(toolCall);
        }

        @Override
        public boolean appliedOutOfBand(PortableOption option, AcpHarnessSettings settings) {
            return delegate().appliedOutOfBand(option, settings);
        }

        private RegistryAcpHarnessRuntime delegate() {
            RegistryEntry entry = registry.find(ID);
            if (entry == null) {
                throw new IllegalStateException("The ACP registry has no entry for '" + ID + "'");
            }
            return new RegistryAcpHarnessRuntime(entry, installer);
        }
    }
}
