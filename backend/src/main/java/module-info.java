/**
 * The Spring Boot application: harness configuration ({@code application.yaml}, or a
 * profile from {@code harnesses.yaml}) run in a restartable context, the Windows runtime
 * fix, the adapters from the harness to {@code com.saach.agent.chat.api},
 * and the wiring that plugs the desktop UI from {@code com.saach.agent.frontend} into the
 * application's lifecycle.
 *
 * <p>
 * Open, so Spring can reflect into its (mostly package-private) configuration classes.
 */
open module com.saach.agent.backend {
    requires com.saach.agent.chat.api;
    requires com.saach.agent.frontend;
    requires spring.boot;
    requires spring.boot.autoconfigure;
    requires spring.beans;
    requires spring.context;
    requires spring.core;
    // No module descriptors: automatic modules named after their jars.
    requires spring.ai.acp.harness.client;
    requires spring.ai.acp.harness.client.boot.autoconfigure;
    requires spring.ai.acp.harness.client.runtime.registry;
    requires org.slf4j;
    requires org.yaml.snakeyaml;
    requires acp.core;
    requires reactor.core;
    requires org.reactivestreams;
    requires static org.jspecify;
}
