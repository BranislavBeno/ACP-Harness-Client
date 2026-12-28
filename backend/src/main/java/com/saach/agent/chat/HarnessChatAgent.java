package com.saach.agent.chat;

import com.saach.agent.chat.api.Cancellable;
import com.saach.agent.chat.api.ChatAgent;
import com.saach.agent.chat.api.ChatEvent;
import com.saach.agent.chat.api.Notice;
import com.saach.agent.chat.api.OptionResolution;
import com.saach.agent.chat.api.StoredSession;
import com.saach.agent.chat.api.TurnListener;
import java.time.Duration;
import java.util.List;
import java.util.function.Consumer;
import java.util.function.Supplier;
import org.jspecify.annotations.NullMarked;
import org.jspecify.annotations.Nullable;
import org.springaicommunity.acp.harness.client.AcpHarnessClient;
import org.springaicommunity.acp.harness.event.AcpHarnessEvent;
import org.springaicommunity.acp.harness.session.AcpHarnessSession;
import org.springaicommunity.acp.harness.session.AcpHarnessSessions;
import reactor.core.Disposable;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;
import reactor.core.publisher.SignalType;

/** The ACP harness client as a {@link ChatAgent}. */
@NullMarked
public final class HarnessChatAgent implements ChatAgent {

    /** How long the agent must be quiet before what it said between turns is passed on. */
    private static final Duration QUIET = Duration.ofMillis(800);

    private final Supplier<AcpHarnessClient> client;

    /** @param client the harness's current client, asked for on every call as it changes when the harness restarts */
    public HarnessChatAgent(Supplier<AcpHarnessClient> client) {
        this.client = client;
    }

    private AcpHarnessClient client() {
        return client.get();
    }

    @Override
    public String runtimeId() {
        return client().runtimeId();
    }

    @Override
    public List<OptionResolution> openSession(String name) {
        return client().openSession(name).configuration().resolutions().values().stream()
                .map(HarnessMapping::resolution)
                .toList();
    }

    @Override
    public Cancellable prompt(String session, String text, TurnListener listener) {
        Disposable turn = client().prompt().session(session).user(text).stream()
                .events()
                .doFinally(signal -> listener.ended(signal == SignalType.CANCEL))
                .subscribe(
                        event -> {
                            ChatEvent mapped = HarnessMapping.event(event);
                            listener.event(mapped);
                        },
                        listener::error);
        return turn::dispose;
    }

    @Override
    public Cancellable unprompted(String session, Consumer<String> text, Consumer<Throwable> error) {
        Flux<String> said =
                client().unprompted(session).ofType(AcpHarnessEvent.Text.class).map(AcpHarnessEvent.Text::text);
        Disposable listening = said.publish(shared -> shared.buffer(shared.sampleTimeout(chunk -> Mono.delay(QUIET))))
                .map(chunks -> String.join("", chunks))
                .filter(chunk -> !chunk.isBlank())
                .subscribe(text, error);
        return listening::dispose;
    }

    @Override
    public boolean canClose() {
        return client().sessions().supports(AcpHarnessSessions.Operation.CLOSE);
    }

    @Override
    public boolean canList() {
        return client().sessions().supports(AcpHarnessSessions.Operation.LIST);
    }

    @Override
    public boolean canResume() {
        AcpHarnessSessions sessions = client().sessions();
        return sessions.supports(AcpHarnessSessions.Operation.RESUME)
                || sessions.supports(AcpHarnessSessions.Operation.LOAD);
    }

    @Override
    public void close(String session) {
        client().sessions().close(session);
    }

    @Override
    public List<StoredSession> list() {
        return client().sessions().list().stream()
                .map(HarnessMapping::storedSession)
                .toList();
    }

    @Override
    public void resume(String session, String sessionId) {
        AcpHarnessSessions sessions = client().sessions();
        if (sessions.supports(AcpHarnessSessions.Operation.RESUME)) {
            sessions.resume(session, sessionId);
        } else if (sessions.supports(AcpHarnessSessions.Operation.LOAD)) {
            sessions.load(session, sessionId);
        } else {
            throw new IllegalStateException(client().runtimeId() + " can neither resume nor load a conversation");
        }
    }

    @Override
    public @Nullable String sessionId(String session) {
        AcpHarnessSession open = client().session(session);
        return open == null ? null : open.sessionId();
    }

    @Override
    public List<Notice> notices() {
        return client().notices().stream().map(HarnessMapping::notice).toList();
    }
}
