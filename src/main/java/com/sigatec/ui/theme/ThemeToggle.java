package com.sigatec.ui.theme;

import javafx.scene.control.Button;
import javafx.scene.control.ContentDisplay;
import javafx.scene.control.Tooltip;
import javafx.scene.layout.StackPane;
import javafx.scene.shape.SVGPath;

/**
 * Icon-only button that switches the theme: a moon (switch to dark) while the light theme is
 * active, and a sun (switch back to light) while the dark theme is active.
 *
 * <p>The icons are vector paths (Feather icon set, MIT license), so they do not depend on any font
 * or emoji support and stay sharp at any size. Their color and the hover effect come from
 * {@code theme-base.css}.</p>
 */
public final class ThemeToggle extends Button {

    private static final String MOON = "M21 12.79A9 9 0 1 1 11.21 3 7 7 0 0 0 21 12.79z";
    private static final String SUN = "M7 12a5 5 0 1 0 10 0a5 5 0 1 0-10 0z"
            + "M12 1v2M12 21v2M4.22 4.22l1.42 1.42M18.36 18.36l1.42 1.42"
            + "M1 12h2M21 12h2M4.22 19.78l1.42-1.42M18.36 5.64l1.42-1.42";
    // Alternative "light mode" icon, in case a star is preferred over a sun:
    // private static final String STAR = "M12 2l3.09 6.26L22 9.27l-5 4.87 1.18 6.88L12 17.77l-6.18 3.25L7 14.14 2 9.27l6.91-1.01L12 2z";

    private static final double ICON_BOX = 22;

    private final SVGPath icon = new SVGPath();
    private final Tooltip tooltip = new Tooltip();

    public ThemeToggle(ThemeManager themes) {
        getStyleClass().add("theme-toggle");
        icon.getStyleClass().add("theme-icon");

        StackPane box = new StackPane(icon);
        box.setPrefSize(ICON_BOX, ICON_BOX);
        box.setMinSize(ICON_BOX, ICON_BOX);
        box.setMaxSize(ICON_BOX, ICON_BOX);
        icon.setScaleX(0.85);
        icon.setScaleY(0.85);

        setGraphic(box);
        setContentDisplay(ContentDisplay.GRAPHIC_ONLY);
        setTooltip(tooltip);
        setFocusTraversable(false);
        setOnAction(event -> themes.toggle());

        refresh(themes.getTheme());
        themes.themeProperty().addListener((obs, oldTheme, newTheme) -> refresh(newTheme));
    }

    private void refresh(Theme theme) {
        boolean dark = theme == Theme.DARK;
        icon.setContent(dark ? SUN : MOON);
        tooltip.setText(dark ? "Cambiar a modo claro" : "Cambiar a modo oscuro");
        setAccessibleText(tooltip.getText());
    }
}
