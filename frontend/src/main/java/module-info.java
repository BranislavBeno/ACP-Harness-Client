/**
 * The JavaFX desktop chat, built on the chat API alone. It knows nothing of Spring or the
 * ACP harness: the application hands it a {@link com.saach.agent.chat.api.ChatAgent} and
 * starts an {@link com.saach.agent.ui.fx.FxDesktop}.
 */
module com.saach.agent.frontend {
    requires transitive com.saach.agent.chat.api;
    requires transitive javafx.controls;
    requires javafx.web;
    // Desktop.browse for links clicked in the transcript.
    requires java.desktop;
    requires org.commonmark;
    requires org.commonmark.ext.gfm.tables;
    requires org.commonmark.ext.gfm.strikethrough;
    requires org.commonmark.ext.autolink;
    requires org.slf4j;
    requires static org.jspecify;

    exports com.saach.agent.ui.fx;
}
