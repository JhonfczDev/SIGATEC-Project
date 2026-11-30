package com.sigatec.ui.theme;

/** Visual themes of the graphical interface. LIGHT is the existing look (only {@code app.css}). */
public enum Theme {
    LIGHT,
    DARK;

    public Theme toggled() {
        return this == LIGHT ? DARK : LIGHT;
    }
}
