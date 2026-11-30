package com.sigatec.ui.theme;

import com.sigatec.ui.MainApp;

import java.util.ArrayList;
import java.util.List;
import javafx.event.ActionEvent;
import javafx.scene.Node;
import javafx.application.Application;
import javafx.geometry.Pos;
import javafx.scene.Group;
import javafx.scene.Parent;
import javafx.scene.Scene;
import javafx.scene.layout.BorderPane;
import javafx.scene.layout.HBox;
import javafx.stage.Stage;

/**
 * {@link MainApp} plus a light/dark switch. It runs the original {@code start} untouched and then
 * adds a thin bar with the icon switch ({@link ThemeToggle}) on top of the window, so no existing
 * class is modified.
 */
public class ThemedMainApp extends MainApp {

    private static final String CURRENT = "nav-current";
    private final ThemeManager themes = new ThemeManager();

    @Override
    public void start(Stage stage) {
        super.start(stage);

        Scene scene = stage.getScene();
        if (scene == null) {
            return; // the original app did not create a scene: nothing to theme
        }
        themes.install(scene);
        attachToggle(scene);
        keepNavigationMarked(scene);
    }

    private void attachToggle(Scene scene) {
        HBox bar = new HBox(new ThemeToggle(themes));
        bar.setAlignment(Pos.CENTER_RIGHT);
        bar.getStyleClass().add("theme-bar");

        Parent root = scene.getRoot();
        if (root instanceof BorderPane border && border.getTop() == null) {
            border.setTop(bar); // the usual case: the free top area of the main layout
        } else {
            scene.setRoot(new Group()); // detach the old root so it can be wrapped
            BorderPane wrapper = new BorderPane(root);
            wrapper.setTop(bar);
            scene.setRoot(wrapper);
        }
    }

    /**
     * Keeps the clicked sidebar section visibly marked even when the focus moves to the right-hand
     * side. It does not depend on how MainApp marks sections: it adds its own handler to every
     * .nav-button and its own style class (nav-current, styled in theme-base.css).
     */
    private void keepNavigationMarked(Scene scene) {
        List<Node> buttons = new ArrayList<>(scene.getRoot().lookupAll(".nav-button"));
        if (buttons.isEmpty()) {
            return;
        }
        Node initial = buttons.stream()
                .filter(button -> button.getStyleClass().contains("nav-selected"))
                .findFirst()
                .orElse(buttons.get(0)); // the app opens on its first section
        mark(buttons, initial);
        buttons.forEach(button -> button.addEventHandler(ActionEvent.ACTION, event -> mark(buttons, button)));
    }

    private static void mark(List<Node> buttons, Node chosen) {
        buttons.forEach(button -> button.getStyleClass().remove(CURRENT));
        chosen.getStyleClass().add(CURRENT);
    }

    public static void main(String[] args) {
        Application.launch(ThemedMainApp.class, args);
    }
}
