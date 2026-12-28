/**
 * What the desktop UI needs from an agent, in plain Java: the {@link com.saach.agent.chat.api.ChatAgent}
 * and {@link com.saach.agent.chat.api.PermissionPrompt} ports and the records they exchange,
 * which mirror the ACP harness types the UI shows. The backend adapts the harness to them.
 */
module com.saach.agent.chat.api {
    requires static org.jspecify;

    exports com.saach.agent.chat.api;
}
