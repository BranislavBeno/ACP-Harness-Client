package com.saach.agent.ui.fx;

import com.saach.agent.chat.api.StoredSession;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.function.Consumer;
import java.util.function.Function;
import javafx.application.Platform;
import javafx.beans.property.SimpleBooleanProperty;
import javafx.beans.property.SimpleStringProperty;
import javafx.collections.FXCollections;
import javafx.scene.control.Alert;
import javafx.scene.control.ButtonBar;
import javafx.scene.control.ButtonType;
import javafx.scene.control.Dialog;
import javafx.scene.control.Label;
import javafx.scene.control.TableColumn;
import javafx.scene.control.TableView;
import javafx.stage.Window;
import org.jspecify.annotations.NullMarked;
import org.jspecify.annotations.Nullable;

/**
 * Lists the conversations the agent has stored and resumes the chosen one.
 */
@NullMarked
final class SessionsDialog {

    private static final DateTimeFormatter WHEN =
            DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm").withZone(ZoneId.systemDefault());

    private SessionsDialog() {}

    /**
     * @param onResume called on the FX thread with the session id the person chose
     */
    static void show(Window owner, ChatSessionController controller, Consumer<String> onResume) {
        if (!controller.canList()) {
            showUnsupported(owner, controller);
            return;
        }
        TableView<StoredSession> table = createTable(controller.currentSessionId());
        Dialog<@Nullable String> dialog = createDialog(owner, controller, table, onResume);
        loadSessions(controller, table);
        dialog.show();
    }

    private static void showUnsupported(Window owner, ChatSessionController controller) {
        Alert alert = new Alert(
                Alert.AlertType.INFORMATION,
                controller.runtimeId() + " cannot list its conversations (no session/list).");
        alert.initOwner(owner);
        alert.setHeaderText("Stored sessions");
        alert.show();
    }

    private static TableView<StoredSession> createTable(@Nullable String current) {
        TableView<StoredSession> table = new TableView<>();
        table.setPlaceholder(new Label("Loading…"));
        table.getColumns()
                .add(column(
                        "Id", 260, session -> (session.sessionId().equals(current) ? "* " : "") + session.sessionId()));
        table.getColumns()
                .add(column(
                        "Updated",
                        130,
                        session -> session.updatedAt() == null ? "" : WHEN.format(session.updatedAt())));
        table.getColumns()
                .add(column(
                        "Title",
                        320,
                        session ->
                                session.title() == null ? "" : session.title().strip()));
        table.setPrefSize(740, 360);
        return table;
    }

    private static Dialog<@Nullable String> createDialog(
            Window owner, ChatSessionController controller, TableView<StoredSession> table, Consumer<String> onResume) {
        boolean canResume = controller.canResume();
        Dialog<@Nullable String> dialog = new Dialog<>();
        dialog.initOwner(owner);
        dialog.setTitle("Stored sessions");
        dialog.setHeaderText(
                canResume
                        ? "Choose a conversation to continue"
                        : controller.runtimeId() + " can neither resume nor load a conversation");
        dialog.setResizable(true);
        ButtonType resume = new ButtonType("Resume", ButtonBar.ButtonData.OK_DONE);
        dialog.getDialogPane().getButtonTypes().addAll(resume, ButtonType.CLOSE);
        dialog.getDialogPane().setContent(table);
        dialog.getDialogPane()
                .lookupButton(resume)
                .disableProperty()
                .bind(table.getSelectionModel()
                        .selectedItemProperty()
                        .isNull()
                        .or(new SimpleBooleanProperty(!canResume)));
        dialog.setResultConverter(button -> {
            StoredSession chosen = table.getSelectionModel().getSelectedItem();
            return button == resume ? chosen.sessionId() : null;
        });
        dialog.setOnHidden(_ -> {
            String chosen = dialog.getResult();
            if (chosen != null) {
                onResume.accept(chosen);
            }
        });
        return dialog;
    }

    private static void loadSessions(ChatSessionController controller, TableView<StoredSession> table) {
        controller
                .listSessions()
                .whenComplete((sessions, error) -> Platform.runLater(() -> {
                    if (error != null) {
                        Throwable cause = error.getCause() != null ? error.getCause() : error;
                        table.setPlaceholder(new Label("Could not list sessions: " + Texts.messageOf(cause)));
                    } else {
                        table.setPlaceholder(new Label("No stored conversations"));
                        table.setItems(FXCollections.observableArrayList(sessions == null ? List.of() : sessions));
                    }
                }));
    }

    private static TableColumn<StoredSession, String> column(
            String title, double width, Function<StoredSession, String> value) {
        TableColumn<StoredSession, String> column = new TableColumn<>(title);
        column.setPrefWidth(width);
        column.setCellValueFactory(cell -> new SimpleStringProperty(value.apply(cell.getValue())));
        return column;
    }
}
