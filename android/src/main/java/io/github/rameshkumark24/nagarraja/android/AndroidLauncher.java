package io.github.rameshkumark24.nagarraja.android;

import android.annotation.SuppressLint;
import android.content.pm.ApplicationInfo;
import android.content.pm.PackageManager;
import android.graphics.Insets;
import android.os.Build;
import android.os.Bundle;
import android.view.WindowInsets;
import android.view.WindowManager;
import com.badlogic.gdx.backends.android.AndroidApplication;
import com.badlogic.gdx.backends.android.AndroidApplicationConfiguration;
import io.github.rameshkumark24.nagarraja.game.NagarRajaGame;
import io.github.rameshkumark24.nagarraja.game.Platform;
import io.github.rameshkumark24.nagarraja.game.TextPainter;
import java.io.File;
import java.util.Locale;

/** Starts the game and gives it what only Android knows. */
public final class AndroidLauncher extends AndroidApplication implements Platform {

    private final TextPainter painter = new AndroidTextPainter();
    private NagarRajaGame game;
    private boolean catching;
    private BackGesture backGesture;
    private volatile int top;
    private volatile int bottom;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        AndroidApplicationConfiguration config = new AndroidApplicationConfiguration();
        config.useAccelerometer = false;
        config.useCompass = false;
        // Full screen makes Android cover the first screen with its own "Viewing full screen" notice.
        config.useImmersiveMode = false;
        game = new NagarRajaGame(this);
        initialize(game, config);
        watchBars();
    }

    /** From Android 15, the status and navigation bars lie over the game instead of beside it. */
    private void watchBars() {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.VANILLA_ICE_CREAM) {
            return;
        }
        getWindow().getDecorView().setOnApplyWindowInsetsListener((view, insets) -> {
            Insets bars = insets.getInsets(WindowInsets.Type.systemBars() | WindowInsets.Type.displayCutout());
            top = bars.top;
            bottom = bars.bottom;
            graphics.requestRendering();
            return view.onApplyWindowInsets(insets);
        });
    }

    @Override
    public TextPainter painter() {
        return painter;
    }

    @Override
    public File filesDir() {
        return getFilesDir();
    }

    @Override
    public String phoneLanguage() {
        return Locale.getDefault().getLanguage();
    }

    @Override
    public String version() {
        try {
            return getPackageManager().getPackageInfo(getPackageName(), 0).versionName;
        } catch (PackageManager.NameNotFoundException e) {
            throw new IllegalStateException("An app always finds itself", e);
        }
    }

    @Override
    public boolean isTestBuild() {
        return (getApplicationInfo().flags & ApplicationInfo.FLAG_DEBUGGABLE) != 0;
    }

    @Override
    public int insetTop() {
        return top;
    }

    @Override
    public int insetBottom() {
        return bottom;
    }

    @Override
    public void keepAwake(boolean on) {
        runOnUiThread(() -> {
            if (on) {
                getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
            } else {
                getWindow().clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
            }
        });
    }

    /**
     * Android 13 and later ask who wants the back gesture before it happens, and apps for Android 16 get it no other
     * way. We register only while the game wants it, so on Home the gesture leaves the app with Android's own
     * animation.
     */
    @Override
    public void catchBack(boolean on) {
        runOnUiThread(() -> {
            if (on == catching) {
                return;
            }
            catching = on;
            if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) {
                return;
            }
            if (backGesture == null) {
                backGesture = new BackGesture(getOnBackInvokedDispatcher(), this::sendBack);
            }
            backGesture.listen(on);
        });
    }

    private void sendBack() {
        postRunnable(game::back);
    }

    /** The back button on Android 12 and older. Newer phones never call this; they use {@link BackGesture}. */
    @SuppressLint("GestureBackNavigation")
    @SuppressWarnings("deprecation")
    @Override
    public void onBackPressed() {
        if (catching) {
            sendBack();
        } else {
            super.onBackPressed();
        }
    }
}
