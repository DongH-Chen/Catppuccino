package dev.cdh;

import dev.cdh.app.CatppuccinoApplication;

/**
 * Executable entry point. Application wiring lives in {@link CatppuccinoApplication}.
 */
public final class Main {
    private Main() {
    }

    static void main() {
        CatppuccinoApplication.launch();
    }
}
