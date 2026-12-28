package com.saach.agent.chat;

import com.agentclientprotocol.sdk.spec.AcpSchema;
import java.lang.reflect.Constructor;
import java.lang.reflect.RecordComponent;
import java.util.Arrays;
import java.util.List;
import org.jspecify.annotations.NullMarked;
import org.jspecify.annotations.Nullable;
import org.springaicommunity.acp.harness.config.AcpHarnessSettings;
import org.springaicommunity.acp.harness.permission.PermissionPolicy;
import org.springframework.beans.factory.config.BeanPostProcessor;

/**
 * Keeps the agent's raw permission request in view while a person is asked about it.
 *
 * <p>
 * The harness hands a {@code PermissionPrompt} only the tool call's title, which agents
 * shorten (goose cuts a shell command to its first few words). The full input is in the
 * request itself, so this wraps the configured policy with {@link #capturing} to expose
 * that request through {@link #current()} to the prompt, which the policy calls on the
 * same thread. {@link AcpHarnessSettings} is a record, so it is rebuilt with the wrapped
 * policy.
 */
@NullMarked
public final class PermissionCapture implements BeanPostProcessor {

    private static final ThreadLocal<AcpSchema.@Nullable RequestPermissionRequest> CURRENT = new ThreadLocal<>();

    /** The request being decided on this thread, if any. */
    static AcpSchema.@Nullable RequestPermissionRequest current() {
        return CURRENT.get();
    }

    /** The policy, exposing each request it decides through {@link #current()}. */
    static PermissionPolicy capturing(PermissionPolicy delegate) {
        return new PermissionPolicy() {
            @Override
            public AcpSchema.@Nullable PermissionOption decide(
                    @Nullable String toolName, List<AcpSchema.PermissionOption> options) {
                return delegate.decide(toolName, options);
            }

            @Override
            public AcpSchema.@Nullable PermissionOption decide(
                    AcpSchema.RequestPermissionRequest request, @Nullable String toolName) {
                CURRENT.set(request);
                try {
                    return delegate.decide(request, toolName);
                } finally {
                    CURRENT.remove();
                }
            }
        };
    }

    @Override
    public Object postProcessAfterInitialization(Object bean, String beanName) {
        return bean instanceof AcpHarnessSettings settings ? withCapturingPolicy(settings) : bean;
    }

    private static AcpHarnessSettings withCapturingPolicy(AcpHarnessSettings settings) {
        try {
            RecordComponent[] components = AcpHarnessSettings.class.getRecordComponents();
            Object[] values = new Object[components.length];
            for (int i = 0; i < components.length; i++) {
                Object value = components[i].getAccessor().invoke(settings);
                values[i] = value instanceof PermissionPolicy policy ? capturing(policy) : value;
            }
            Class<?>[] types =
                    Arrays.stream(components).map(RecordComponent::getType).toArray(Class<?>[]::new);
            Constructor<AcpHarnessSettings> constructor = AcpHarnessSettings.class.getDeclaredConstructor(types);
            return constructor.newInstance(values);
        } catch (ReflectiveOperationException ex) {
            throw new IllegalStateException("Cannot wrap the harness permission policy", ex);
        }
    }
}
