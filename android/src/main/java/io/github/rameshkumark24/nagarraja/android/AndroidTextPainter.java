package io.github.rameshkumark24.nagarraja.android;

import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Typeface;
import android.os.Build;
import android.text.Layout;
import android.text.StaticLayout;
import android.text.TextPaint;
import com.badlogic.gdx.graphics.Pixmap;
import io.github.rameshkumark24.nagarraja.game.TextPainter;

/** Paints text with Android's own engine, which joins and reorders Tamil and Hindi letters correctly. */
final class AndroidTextPainter implements TextPainter {

    @Override
    @SuppressWarnings("deprecation") // setElegantTextHeight: always on from Android 16, still needed before it
    public Pixmap paint(String text, float sizePx, int argb, int maxWidthPx, boolean bold, boolean center) {
        TextPaint paint = paint(sizePx, bold);
        paint.setColor(argb);

        // Tamil and Hindi letters reach further down than the English font says, so Android 16 cut them off. Lines
        // are spaced for the font really used, and every picture gets an empty border.
        int border = TextPainter.border(sizePx);
        int room = Math.max(1, maxWidthPx - 2 * border);
        StaticLayout.Builder builder = StaticLayout.Builder.obtain(text, 0, text.length(), paint, room)
                .setAlignment(center ? Layout.Alignment.ALIGN_CENTER : Layout.Alignment.ALIGN_NORMAL)
                .setIncludePad(true);
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            builder.setUseLineSpacingFromFallbacks(true);
        }
        StaticLayout layout = builder.build();
        float widest = 1;
        for (int line = 0; line < layout.getLineCount(); line++) {
            widest = Math.max(widest, layout.getLineWidth(line));
        }
        int width = Math.min(room, (int) Math.ceil(widest)) + 2 * border;
        int height = Math.max(1, layout.getHeight()) + 2 * border;

        Bitmap bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888);
        Canvas canvas = new Canvas(bitmap);
        // Centred lines sit in the middle of the whole room, but the picture is only as wide as the widest line.
        canvas.translate(center ? (width - room) / 2f : border, border);
        layout.draw(canvas);
        Pixmap pixmap = new Pixmap(width, height, Pixmap.Format.RGBA8888);
        // Android's ARGB_8888 is stored as R, G, B, A bytes: the same order as libGDX's RGBA8888.
        bitmap.copyPixelsToBuffer(pixmap.getPixels());
        pixmap.getPixels().position(0);
        bitmap.recycle();
        return pixmap;
    }

    @Override
    public float measure(String text, float sizePx, boolean bold) {
        return paint(sizePx, bold).measureText(text);
    }

    private static TextPaint paint(float sizePx, boolean bold) {
        TextPaint paint = new TextPaint(TextPaint.ANTI_ALIAS_FLAG | TextPaint.SUBPIXEL_TEXT_FLAG);
        paint.setTypeface(bold ? Typeface.DEFAULT_BOLD : Typeface.DEFAULT);
        paint.setTextSize(sizePx);
        // The same letter shapes on every Android version: 15 and later use the tall ones, older ones don't.
        paint.setElegantTextHeight(true);
        return paint;
    }
}
