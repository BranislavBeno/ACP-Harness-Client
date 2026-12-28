package com.saach.agent.ui.fx;

import com.saach.agent.chat.api.ChatAgent;
import com.saach.agent.chat.api.ChatEvent;
import com.saach.agent.chat.api.HarnessProfile;
import com.saach.agent.chat.api.HarnessSettings;
import com.saach.agent.chat.api.Notice;
import com.saach.agent.chat.api.OptionResolution;
import java.util.List;
import java.util.Objects;
import java.util.stream.Collectors;
import javafx.application.Platform;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Scene;
import javafx.scene.control.Alert;
import javafx.scene.control.Button;
import javafx.scene.control.ButtonType;
import javafx.scene.control.Label;
import javafx.scene.control.Menu;
import javafx.scene.control.MenuBar;
import javafx.scene.control.MenuItem;
import javafx.scene.control.RadioMenuItem;
import javafx.scene.control.SeparatorMenuItem;
import javafx.scene.control.TextArea;
import javafx.scene.control.ToggleGroup;
import javafx.scene.input.KeyCode;
import javafx.scene.input.KeyCodeCombination;
import javafx.scene.input.KeyCombination;
import javafx.scene.input.KeyEvent;
import javafx.scene.layout.BorderPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.VBox;
import javafx.stage.Stage;
import org.jspecify.annotations.Nullable;

/**
 * The desktop chat window: transcript, input, menu and status bar. Lives on the FX
 * thread; everything the controller reports is handed over to it.
 */
final class ChatWindow implements ChatSessionController.Listener {

    private final Stage stage;

    private final ChatSessionController controller;

    private final TranscriptModel model;

    private final TextArea input = new TextArea();

    private final Button sendStop = new Button("Send");

    private final Label runtimeLabel = new Label();

    private final Label modelLabel = new Label();

    private final Label usageLabel = new Label();

    private final MenuItem newItem = new MenuItem("New conversation");

    private final MenuItem sessionsItem = new MenuItem("Sessions…");

    private final Menu harnessMenu = new Menu("Harness");

    private final MenuItem harnessSettingsItem = new MenuItem("Harness settings…");

    /** The profiles as last read, and the running one's name. */
    private ChatSessionController.HarnessState harnessState = new ChatSessionController.HarnessState(List.of(), null);

    private boolean running;

    private boolean switching;

    ChatWindow(
            Stage stage,
            ChatAgent agent,
            HarnessSettings harness,
            FxPermissionPrompt permissions,
            String title,
            String session,
            boolean showThoughts,
            Runnable onExit) {
        this.stage = stage;
        this.model = new TranscriptModel(showThoughts);
        this.controller = new ChatSessionController(agent, harness, session, this);

        TranscriptView transcript = new TranscriptView(
                new TranscriptHtml(new MarkdownRenderer()),
                "Ask the agent anything. Enter sends, Shift+Enter adds a line.");
        model.addListener(transcript);

        permissions.owner(() -> stage);
        permissions.onDecision((question, answer) -> Platform.runLater(() -> model.info(
                answer == null
                        ? "permission request cancelled: " + question.describe()
                        : "permission: " + question.describe() + " → " + Texts.labelOf(answer))));

        BorderPane root = new BorderPane();
        root.setTop(menuBar(onExit));
        root.setCenter(transcript.node());
        root.setBottom(new VBox(inputRow(), statusBar()));

        stage.setTitle(title);
        stage.setScene(new Scene(root, 960, 720));
        stage.setMinWidth(480);
        stage.setMinHeight(360);
        setRunning(false);
    }

    void show() {
        stage.show();
        input.requestFocus();
        controller.start();
        refreshHarnesses();
    }

    /** Cancels any turn and lets go of the session listener; the agent itself is the context's. */
    void dispose() {
        controller.close();
    }

    @Override
    public void sessionOpened(String name, List<OptionResolution> requested) {
        // Called on the controller's thread, where asking the agent may block.
        String runtimeId = controller.runtimeId();
        Platform.runLater(() -> {
            runtimeLabel.setText(runtimeId);
            requested.stream()
                    .filter(resolution -> "model".equalsIgnoreCase(String.valueOf(resolution.option())))
                    .findFirst()
                    .ifPresent(resolution -> modelLabel.setText(
                            Objects.toString(resolution.applied(), resolution.requested() + " (not applied)")));
            requested.stream()
                    .filter(resolution -> !resolution.isApplied())
                    .forEach(resolution -> model.error(resolution.option() + " " + resolution.requested()
                            + " was not applied" + (resolution.detail() == null ? "" : ": " + resolution.detail())));
        });
    }

    @Override
    public void event(ChatEvent event) {
        Platform.runLater(() -> model.apply(event));
    }

    @Override
    public void turnEnded(boolean cancelled) {
        Platform.runLater(() -> {
            if (cancelled) {
                model.cancelled();
            }
            setRunning(false);
        });
    }

    @Override
    public void unprompted(String text) {
        Platform.runLater(() -> model.unprompted(text));
    }

    @Override
    public void notice(Notice notice) {
        Platform.runLater(() -> model.notice(notice));
    }

    @Override
    public void error(String message) {
        Platform.runLater(() -> model.error(message));
    }

    private MenuBar menuBar(Runnable onExit) {
        newItem.setAccelerator(new KeyCodeCombination(KeyCode.N, KeyCombination.SHORTCUT_DOWN));
        newItem.setOnAction(_ -> newConversation());
        sessionsItem.setAccelerator(new KeyCodeCombination(KeyCode.O, KeyCombination.SHORTCUT_DOWN));
        sessionsItem.setOnAction(_ -> SessionsDialog.show(stage, controller, this::resume));
        MenuItem exit = new MenuItem("Exit");
        exit.setOnAction(_ -> onExit.run());
        Menu conversation = new Menu("Conversation", null, newItem, sessionsItem, new SeparatorMenuItem(), exit);

        MenuItem notices = new MenuItem("Notices…");
        notices.setOnAction(_ -> showNotices());
        harnessSettingsItem.setOnAction(_ -> showHarnessSettings());
        Menu agentMenu = new Menu("Agent", null, harnessMenu, harnessSettingsItem, new SeparatorMenuItem(), notices);
        return new MenuBar(conversation, agentMenu);
    }

    private HBox inputRow() {
        input.setPromptText("Message the agent…");
        input.setWrapText(true);
        input.setPrefRowCount(3);
        input.addEventFilter(KeyEvent.KEY_PRESSED, event -> {
            if (event.getCode() == KeyCode.ENTER) {
                event.consume();
                if (event.isShiftDown()) {
                    input.replaceSelection("\n");
                } else if (!controller.isRunning()) {
                    send();
                }
            } else if (event.getCode() == KeyCode.ESCAPE && controller.isRunning()) {
                event.consume();
                controller.cancel();
            }
        });
        sendStop.setMinWidth(80);
        sendStop.setMaxHeight(Double.MAX_VALUE);
        sendStop.setOnAction(_ -> {
            if (controller.isRunning()) {
                controller.cancel();
            } else {
                send();
            }
        });
        HBox row = new HBox(8, input, sendStop);
        HBox.setHgrow(input, Priority.ALWAYS);
        row.setPadding(new Insets(8));
        return row;
    }

    private HBox statusBar() {
        model.addListener(new TranscriptModel.Listener() {
            @Override
            public void added(TranscriptModel.Entry entry) {}

            @Override
            public void changed(TranscriptModel.Entry entry) {}

            @Override
            public void cleared() {
                usageLabel.setText("");
            }

            @Override
            public void usageChanged(ChatEvent.UsageUpdated usage) {
                usageLabel.setText(usageText(usage));
            }
        });
        HBox bar = new HBox(
                12,
                statusField("harness:", runtimeLabel),
                statusField("model:", modelLabel),
                statusField("tokens:", usageLabel));
        bar.setAlignment(Pos.CENTER_LEFT);
        bar.setPadding(new Insets(2, 8, 4, 8));
        bar.setStyle("-fx-font-size: 11px; -fx-text-fill: #59636e;");
        return bar;
    }

    private static String usageText(ChatEvent.UsageUpdated usage) {
        StringBuilder text = new StringBuilder(String.format("%,d", usage.contextUsed()));
        if (usage.contextSize() > 0) {
            text.append(String.format(
                    " / %,d (%.0f%%)", usage.contextSize(), 100.0 * usage.contextUsed() / usage.contextSize()));
        }
        if (usage.costAmount() != null) {
            text.append(String.format(
                    java.util.Locale.ROOT,
                    "  cost: %.4f %s",
                    usage.costAmount(),
                    usage.costCurrency() == null ? "" : usage.costCurrency()));
        }
        return text.toString();
    }

    private static HBox statusField(String name, Label value) {
        Label label = new Label(name);
        label.setStyle("-fx-font-weight: bold;");
        HBox field = new HBox(4, label, value);
        field.setAlignment(Pos.CENTER_LEFT);
        return field;
    }

    private void send() {
        String text = input.getText().strip();
        if (text.isEmpty()) {
            return;
        }
        // Events reach the model through Platform.runLater, so none can land before this
        // handler has added the question.
        if (controller.send(text)) {
            model.user(text);
            input.clear();
            setRunning(true);
        }
    }

    private void newConversation() {
        model.clear();
        controller.newConversation().thenRun(() -> Platform.runLater(() -> model.info("new conversation")));
    }

    private void resume(String sessionId) {
        model.clear();
        model.info("resuming " + sessionId + "…");
        controller.resume(sessionId).thenRun(() -> Platform.runLater(() -> model.info("continuing " + sessionId)));
    }

    private void showNotices() {
        List<Notice> notices = controller.notices();
        Alert alert = new Alert(Alert.AlertType.INFORMATION);
        alert.initOwner(stage);
        alert.setTitle("Agent notices");
        alert.setHeaderText(
                notices.isEmpty()
                        ? "No notices from the agent"
                        : notices.size() + " notice(s) the agent reported outside the protocol");
        if (!notices.isEmpty()) {
            TextArea text = new TextArea(notices.stream()
                    .map(notice -> notice.severity() + "  " + notice)
                    .collect(Collectors.joining("\n\n")));
            text.setEditable(false);
            text.setWrapText(true);
            alert.getDialogPane().setContent(text);
            alert.setResizable(true);
        }
        alert.show();
    }

    private void refreshHarnesses() {
        controller
                .harnessState()
                .thenAccept(state -> Platform.runLater(() -> {
                    harnessState = state;
                    rebuildHarnessMenu();
                }));
    }

    private void rebuildHarnessMenu() {
        ToggleGroup group = new ToggleGroup();
        harnessMenu.getItems().setAll(harnessItem("default", null, group));
        if (!harnessState.profiles().isEmpty()) {
            harnessMenu.getItems().add(new SeparatorMenuItem());
        }
        for (HarnessProfile profile : harnessState.profiles()) {
            harnessMenu.getItems().add(harnessItem(profile.name(), profile.name(), group));
        }
    }

    private RadioMenuItem harnessItem(String label, @Nullable String name, ToggleGroup group) {
        RadioMenuItem item = new RadioMenuItem(label);
        item.setToggleGroup(group);
        item.setSelected(Objects.equals(name, harnessState.active()));
        item.setOnAction(_ -> {
            // Keep showing the running harness until a switch has happened.
            rebuildHarnessMenu();
            if (!Objects.equals(name, harnessState.active())) {
                switchHarness(name, label);
            }
        });
        return item;
    }

    private void switchHarness(@Nullable String name, String label) {
        Alert confirm = new Alert(
                Alert.AlertType.CONFIRMATION,
                "Switching restarts the agent and ends the current conversation."
                        + (running ? " The turn in progress is cancelled." : ""));
        confirm.initOwner(stage);
        confirm.setTitle("Switch harness");
        confirm.setHeaderText("Switch to " + label + "?");
        if (confirm.showAndWait().filter(button -> button == ButtonType.OK).isEmpty()) {
            return;
        }
        switching = true;
        updateControls();
        model.clear();
        modelLabel.setText("");
        model.info("switching to " + label + "…");
        controller
                .switchHarness(name)
                .whenComplete((_, error) -> Platform.runLater(() -> {
                    switching = false;
                    updateControls();
                    if (error == null) {
                        model.info("now running on " + label);
                    }
                    refreshHarnesses();
                }));
    }

    private void showHarnessSettings() {
        controller
                .harnessState()
                .thenCombine(controller.knownRuntimes(), ChatWindow::settingsInput)
                .thenAccept(i -> Platform.runLater(() -> {
                    harnessState = i.state();
                    rebuildHarnessMenu();
                    HarnessSettingsDialog.show(
                            stage, i.state().profiles(), i.runtimes(), i.state().active(), profiles -> controller
                                    .saveProfiles(profiles)
                                    .whenComplete((_, _) -> refreshHarnesses()));
                }));
    }

    private static SettingsInput settingsInput(ChatSessionController.HarnessState state, List<String> runtimes) {
        return new SettingsInput(state, runtimes);
    }

    private record SettingsInput(ChatSessionController.HarnessState state, List<String> runtimes) {}

    private void setRunning(boolean running) {
        this.running = running;
        updateControls();
    }

    private void updateControls() {
        sendStop.setText(running ? "Stop" : "Send");
        sendStop.setDisable(switching);
        input.setDisable(switching);
        newItem.setDisable(running || switching);
        sessionsItem.setDisable(running || switching);
        harnessMenu.setDisable(switching);
        harnessSettingsItem.setDisable(switching);
    }
}
