package com.sigatec.ui.theme;

import java.net.URL;
import java.util.prefs.BackingStoreException;
import java.util.prefs.Preferences;

import javafx.beans.property.ObjectProperty;
import javafx.beans.property.ReadOnlyObjectProperty;
import javafx.beans.property.SimpleObjectProperty;
import javafx.collections.ListChangeListener;
import javafx.collections.ObservableList;
import javafx.scene.Scene;
import javafx.stage.PopupWindow;
import javafx.stage.Window;

/**
 * Switches the whole application between the light and the dark theme.
 *
 * <p>The light theme is the existing look: {@code app.css} plus {@code theme-base.css}, which only
 * styles the switch itself. The dark theme adds {@code dark.css} <b>after</b> them, so it overrides
 * on equal specificity. Nothing in {@code app.css} or in the views is modified.</p>
 *
 * <p>The stylesheet is applied to every window (main window and dialogs such as alerts), including
 * the ones opened later. The chosen theme is remembered between runs with
 * {@link Preferences}; it does not touch the {@code data/} folder or the database.</p>
 *
 * <p>Must be used from the JavaFX Application Thread.</p>
 */
public final class ThemeManager {

    private static final String BASE_CSS = "/com/sigatec/ui/theme-base.css";
    private static final String DARK_CSS = "/com/sigatec/ui/dark.css";
    private static final String PREFERENCE_KEY = "theme";

    private final Preferences preferences;
    private final String baseStylesheet;
    private final String darkStylesheet;
    private final ObjectProperty<Theme> theme = new SimpleObjectProperty<>(Theme.LIGHT);
    private boolean installed;

    public ThemeManager() {
        this(Preferences.userNodeForPackage(ThemeManager.class));
    }

    /** Package-private so tests can pass their own preferences node. */
    ThemeManager(Preferences preferences) {
        this.preferences = preferences;
        this.baseStylesheet = resource(BASE_CSS);
        this.darkStylesheet = resource(DARK_CSS);
    }

    /**
     * Loads the saved theme and starts applying it to {@code mainScene}, to every open window and to
     * any window opened later. Calling it more than once has no extra effect.
     */
    public void install(Scene mainScene) {
        if (installed) {
            return;
        }
        installed = true;
        theme.set(readSavedTheme());

        apply(mainScene);
        applyToOpenWindows();
        Window.getWindows().addListener((ListChangeListener<Window>) change -> {
            while (change.next()) {
                if (change.wasAdded()) {
                    change.getAddedSubList().forEach(this::track);
                }
            }
        });
    }

    public Theme getTheme() {
        return theme.get();
    }

    public ReadOnlyObjectProperty<Theme> themeProperty() {
        return theme;
    }

    public void toggle() {
        setTheme(theme.get().toggled());
    }

    public void setTheme(Theme newTheme) {
        theme.set(newTheme);
        save(newTheme);
        applyToOpenWindows();
    }

    // ----------------------------------------------------------------- private

    private void applyToOpenWindows() {
        Window.getWindows().forEach(window -> {
            if (window.getScene() != null) {
                apply(window.getScene());
            }
        });
    }

    /** Applies the current theme to a window now and whenever it gets a new scene. */
    private void track(Window window) {
        if (window instanceof PopupWindow) {
            return; // popups (combo boxes, date pickers) inherit the styles of their owner
        }
        if (window.getScene() != null) {
            apply(window.getScene());
        }
        window.sceneProperty().addListener((obs, oldScene, newScene) -> {
            if (newScene != null) {
                apply(newScene);
            }
        });
    }

    private void apply(Scene scene) {
        if (scene == null) {
            return;
        }
        ObservableList<String> stylesheets = scene.getStylesheets();
        stylesheets.removeAll(baseStylesheet, darkStylesheet);
        stylesheets.add(baseStylesheet); // theme switch styles: the same in both themes
        if (theme.get() == Theme.DARK) {
            stylesheets.add(darkStylesheet); // last one wins over app.css
        }
    }

    private static String resource(String path) {
        URL url = ThemeManager.class.getResource(path);
        if (url == null) {
            throw new IllegalStateException("No se encontró el recurso " + path);
        }
        return url.toExternalForm();
    }

    private Theme readSavedTheme() {
        try {
            return Theme.valueOf(preferences.get(PREFERENCE_KEY, Theme.LIGHT.name()));
        } catch (RuntimeException e) {
            return Theme.LIGHT; // unknown or unreadable value: keep the existing look
        }
    }

    private void save(Theme chosen) {
        try {
            preferences.put(PREFERENCE_KEY, chosen.name());
            preferences.flush();
        } catch (BackingStoreException | RuntimeException e) {
            // Remembering the choice is a convenience; the theme still changes for this run.
        }
    }
}
