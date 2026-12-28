package com.saach.agent.ui.fx;

import com.saach.agent.chat.api.HarnessProfile;
import com.saach.agent.chat.api.HarnessProfile.PermissionPolicy;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;
import javafx.collections.FXCollections;
import javafx.collections.ObservableList;
import javafx.event.ActionEvent;
import javafx.geometry.Insets;
import javafx.scene.Node;
import javafx.scene.control.Button;
import javafx.scene.control.ButtonType;
import javafx.scene.control.ChoiceBox;
import javafx.scene.control.ComboBox;
import javafx.scene.control.Dialog;
import javafx.scene.control.Label;
import javafx.scene.control.ListCell;
import javafx.scene.control.ListView;
import javafx.scene.control.TextField;
import javafx.scene.layout.BorderPane;
import javafx.scene.layout.GridPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.VBox;
import javafx.stage.Window;
import org.jspecify.annotations.NullMarked;
import org.jspecify.annotations.Nullable;

/**
 * Sets up harness profiles: a list on the left, the selected one's settings on the right.
 * Saving hands the whole list back; switching is done from the Agent menu.
 */
@NullMarked
final class HarnessSettingsDialog {

    private final ObservableList<HarnessProfile> profiles;

    private final ListView<HarnessProfile> list;

    private final TextField name = new TextField();

    private final ComboBox<String> runtime = new ComboBox<>();

    private final TextField model = new TextField();

    private final TextField mode = new TextField();

    private final TextField providerId = new TextField();

    private final TextField providerApiType = new TextField();

    private final TextField providerBaseUrl = new TextField();

    private final TextField apiKeyEnv = new TextField();

    private final Label apiKeyWarning = new Label();

    private final ChoiceBox<PermissionPolicy> permissionPolicy =
            new ChoiceBox<>(FXCollections.observableArrayList(PermissionPolicy.values()));

    private final TextField workspace = new TextField();

    private final GridPane form = new GridPane();

    private final Label problems = new Label();

    /** Set while a profile is being shown, so the fields' listeners do not write it back. */
    private boolean loading;

    /** Set while the selected profile is replaced with the edited one, which may stir the selection. */
    private boolean storing;

    private HarnessSettingsDialog(List<HarnessProfile> initial, List<String> runtimes) {
        profiles = FXCollections.observableArrayList(initial);
        list = new ListView<>(profiles);
        runtime.getItems().setAll(runtimes.isEmpty() ? List.of(HarnessProfileForm.DEFAULT_RUNTIME) : runtimes);
    }

    /**
     * @param active the running profile's name, marked in the list
     * @param onSave called on the FX thread with all profiles when the person saves
     */
    static void show(
            Window owner,
            List<HarnessProfile> profiles,
            List<String> runtimes,
            @Nullable String active,
            Consumer<List<HarnessProfile>> onSave) {
        new HarnessSettingsDialog(profiles, runtimes).open(owner, active, onSave);
    }

    private void open(Window owner, @Nullable String active, Consumer<List<HarnessProfile>> onSave) {
        Dialog<ButtonType> dialog = new Dialog<>();
        dialog.initOwner(owner);
        dialog.setTitle("Harness settings");
        dialog.setHeaderText(
                "Harness profiles replace the application's spring.ai.acp.harness settings.\n"
                        + "Switch between them from Agent \u2192 Harness. Changes to the running one apply when you next switch to it.");
        dialog.setResizable(true);
        dialog.getDialogPane().getButtonTypes().setAll(ButtonType.OK, ButtonType.CANCEL);
        ((Button) dialog.getDialogPane().lookupButton(ButtonType.OK)).setText("Save");
        dialog.getDialogPane().lookupButton(ButtonType.OK).addEventFilter(ActionEvent.ACTION, event -> {
            List<String> found = HarnessProfileForm.problems(profiles);
            if (!found.isEmpty()) {
                problems.setText(String.join("\n", found));
                event.consume();
            }
        });

        list.setCellFactory(_ -> new ListCell<>() {
            @Override
            protected void updateItem(@Nullable HarnessProfile item, boolean empty) {
                super.updateItem(item, empty);
                setText(
                        empty || item == null
                                ? null
                                : item.name() + (item.name().equals(active) ? "  (running)" : ""));
            }
        });
        list.setPrefWidth(200);
        list.getSelectionModel().selectedIndexProperty().addListener((_, _, index) -> {
            if (!storing) {
                showProfile(index.intValue());
            }
        });

        BorderPane content = new BorderPane();
        content.setLeft(new VBox(6, list, listButtons()));
        VBox.setVgrow(list, Priority.ALWAYS);
        content.setCenter(form());
        problems.setStyle("-fx-text-fill: #cf222e;");
        problems.setWrapText(true);
        content.setBottom(problems);
        BorderPane.setMargin(problems, new Insets(8, 0, 0, 0));
        dialog.getDialogPane().setContent(content);
        dialog.getDialogPane().setPrefSize(760, 520);

        if (!profiles.isEmpty()) {
            int index = active == null ? 0 : Math.max(0, indexOf(active));
            list.getSelectionModel().select(index);
        } else {
            showProfile(-1);
        }
        dialog.showAndWait()
                .filter(button -> button == ButtonType.OK)
                .ifPresent(_ -> onSave.accept(List.copyOf(profiles)));
    }

    private HBox listButtons() {
        Button add = new Button("New");
        add.setOnAction(_ -> addProfile(HarnessProfileForm.newProfile(names())));
        Button copy = new Button("Duplicate");
        copy.setOnAction(_ -> {
            HarnessProfile selected = list.getSelectionModel().getSelectedItem();
            if (selected != null) {
                addProfile(HarnessProfileForm.copyOf(selected, names()));
            }
        });
        Button delete = new Button("Delete");
        delete.setOnAction(_ -> {
            int index = list.getSelectionModel().getSelectedIndex();
            if (index >= 0) {
                profiles.remove(index);
                list.getSelectionModel().select(Math.min(index, profiles.size() - 1));
            }
        });
        copy.disableProperty()
                .bind(list.getSelectionModel().selectedItemProperty().isNull());
        delete.disableProperty()
                .bind(list.getSelectionModel().selectedItemProperty().isNull());
        return new HBox(6, add, copy, delete);
    }

    private GridPane form() {
        form.setHgap(8);
        form.setVgap(6);
        form.setPadding(new Insets(0, 0, 0, 12));
        runtime.setEditable(true);
        runtime.setMaxWidth(Double.MAX_VALUE);
        model.setPromptText("the agent's default");
        mode.setPromptText("the agent's default");
        providerId.setPromptText("e.g. openai");
        providerApiType.setPromptText("e.g. openai");
        providerBaseUrl.setPromptText("e.g. https://api.example.com/v1");
        apiKeyEnv.setPromptText("environment variable, e.g. ACP_API_KEY");
        apiKeyWarning.setStyle("-fx-text-fill: #9a6700; -fx-font-size: 11px;");
        workspace.setPromptText("where the application runs");

        int row = 0;
        row = add(row, "Name", name);
        row = add(row, "Runtime", runtime);
        row = add(row, "Model", model);
        row = add(row, "Mode", mode);
        row = add(row, "Provider id", providerId);
        row = add(row, "Provider API type", providerApiType);
        row = add(row, "Provider base URL", providerBaseUrl);
        row = add(row, "API key from", new VBox(2, apiKeyEnv, apiKeyWarning));
        row = add(row, "Permissions", permissionPolicy);
        add(row, "Workspace", workspace);
        GridPane.setHgrow(name, Priority.ALWAYS);

        for (TextField field :
                List.of(name, model, mode, providerId, providerApiType, providerBaseUrl, apiKeyEnv, workspace)) {
            field.textProperty().addListener((_, _, _) -> storeFields());
        }
        runtime.getEditor().textProperty().addListener((_, _, _) -> storeFields());
        runtime.valueProperty().addListener((_, _, _) -> storeFields());
        permissionPolicy.valueProperty().addListener((_, _, _) -> storeFields());
        return form;
    }

    private int add(int row, String label, Node field) {
        form.add(new Label(label), 0, row);
        form.add(field, 1, row);
        if (field instanceof TextField || field instanceof VBox) {
            GridPane.setHgrow(field, Priority.ALWAYS);
        }
        return row + 1;
    }

    private void addProfile(HarnessProfile profile) {
        profiles.add(profile);
        list.getSelectionModel().select(profiles.size() - 1);
        name.requestFocus();
        name.selectAll();
    }

    private void showProfile(int index) {
        form.setDisable(index < 0);
        HarnessProfileForm.Fields fields = HarnessProfileForm.Fields.of(
                index < 0 ? HarnessProfileForm.newProfile(List.of()) : profiles.get(index));
        loading = true;
        try {
            name.setText(fields.name());
            runtime.getEditor().setText(fields.runtime());
            runtime.setValue(fields.runtime());
            model.setText(fields.model());
            mode.setText(fields.mode());
            providerId.setText(fields.providerId());
            providerApiType.setText(fields.providerApiType());
            providerBaseUrl.setText(fields.providerBaseUrl());
            apiKeyEnv.setText(fields.apiKeyEnv());
            permissionPolicy.setValue(fields.permissionPolicy());
            workspace.setText(fields.workspace());
        } finally {
            loading = false;
        }
        updateWarning();
    }

    /** Writes the fields back into the selected profile. */
    private void storeFields() {
        updateWarning();
        int index = list.getSelectionModel().getSelectedIndex();
        if (loading || index < 0) {
            return;
        }
        PermissionPolicy policy = permissionPolicy.getValue();
        HarnessProfile profile = new HarnessProfileForm.Fields(
                        name.getText(),
                        runtime.getEditor().getText(),
                        model.getText(),
                        mode.getText(),
                        providerId.getText(),
                        providerApiType.getText(),
                        providerBaseUrl.getText(),
                        apiKeyEnv.getText(),
                        policy == null ? PermissionPolicy.ASK : policy,
                        workspace.getText())
                .toProfile();
        storing = true;
        profiles.set(index, profile);
        if (list.getSelectionModel().getSelectedIndex() != index) {
            list.getSelectionModel().select(index);
        }
        storing = false;
        problems.setText("");
    }

    private void updateWarning() {
        String warning = HarnessProfileForm.apiKeyWarning(apiKeyEnv.getText());
        apiKeyWarning.setText(warning == null ? "" : warning);
    }

    private List<String> names() {
        List<String> names = new ArrayList<>();
        profiles.forEach(profile -> names.add(profile.name()));
        return names;
    }

    private int indexOf(String profileName) {
        for (int i = 0; i < profiles.size(); i++) {
            if (profiles.get(i).name().equals(profileName)) {
                return i;
            }
        }
        return -1;
    }
}
