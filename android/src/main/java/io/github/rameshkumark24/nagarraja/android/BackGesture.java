package io.github.rameshkumark24.nagarraja.android;

import android.annotation.SuppressLint;
import android.annotation.TargetApi;
import android.os.Build;
import android.window.OnBackInvokedCallback;
import android.window.OnBackInvokedDispatcher;

/** The back gesture from Android 13 on. It has its own file, so older phones never load classes they don't have. */
// AndroidX's @RequiresApi would need one more library.
@SuppressLint("UseRequiresApi")
@TargetApi(Build.VERSION_CODES.TIRAMISU)
final class BackGesture {

    private final OnBackInvokedDispatcher dispatcher;
    private final OnBackInvokedCallback callback;

    BackGesture(OnBackInvokedDispatcher dispatcher, Runnable back) {
        this.dispatcher = dispatcher;
        this.callback = back::run;
    }

    void listen(boolean on) {
        if (on) {
            dispatcher.registerOnBackInvokedCallback(OnBackInvokedDispatcher.PRIORITY_DEFAULT, callback);
        } else {
            dispatcher.unregisterOnBackInvokedCallback(callback);
        }
    }
}
