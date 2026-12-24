package io.github.rameshkumark24.nagarraja.game;

import java.io.File;

/** What the game needs from Android. */
public interface Platform {

    TextPainter painter();

    /** The app's private folder. */
    File filesDir();

    /** The phone's language, such as "ta". */
    String phoneLanguage();

    String version();

    /** A test build writes button positions to the log, so the automatic phone tests can press them. */
    boolean isTestBuild();

    /** How far the status bar and camera cut-out reach over the game, in pixels. */
    int insetTop();

    /** How far the navigation bar reaches over the game, in pixels. */
    int insetBottom();

    /** While this is on, the back gesture goes to the game. While it is off, Android leaves the app. */
    void catchBack(boolean on);

    /** Keeps the screen from going dark while a game is being played. */
    void keepAwake(boolean on);
}
