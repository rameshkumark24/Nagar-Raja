package io.github.rameshkumark24.nagarraja.game;

import com.badlogic.gdx.graphics.GL20;
import com.badlogic.gdx.graphics.Pixmap;
import com.badlogic.gdx.graphics.g2d.SpriteBatch;
import com.badlogic.gdx.graphics.g2d.TextureRegion;
import com.badlogic.gdx.math.Matrix4;
import com.badlogic.gdx.utils.Disposable;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * Draws shapes, texts and buttons. Everything is measured in pixels from the top left. A screen draws itself again
 * every frame, and its buttons are the ones drawn last.
 */
final class Ui implements Disposable {

    enum Align {
        LEFT, CENTER, RIGHT
    }

    static final class Button {
        final String id;
        final float x;
        final float y;
        final float w;
        final float h;
        final Runnable action;

        Button(String id, float x, float y, float w, float h, Runnable action) {
            this.id = id;
            this.x = x;
            this.y = y;
            this.w = w;
            this.h = h;
            this.action = action;
        }

        boolean contains(float px, float py) {
            return px >= x && px < x + w && py >= y && py < y + h;
        }
    }

    private static final int DOT = 128;
    private static final float NARROWEST = 0.82f;

    private final SpriteBatch batch = new SpriteBatch();
    private final Texts texts;
    private final PaintedTexture dot = new PaintedTexture(Ui::paintDot);
    private final TextureRegion[] quarters = new TextureRegion[4];
    private final TextureRegion solid;
    private final List<Button> buttons = new ArrayList<>();
    private String pressed;
    private float width;
    private float height;
    /** One "dp": the width of the screen is 360 of these, unless the screen is short and wide. */
    private float unit;

    Ui(TextPainter painter) {
        texts = new Texts(painter);
        int half = DOT / 2;
        for (int i = 0; i < 4; i++) {
            quarters[i] = new TextureRegion(dot, i % 2 * half, i / 2 * half, half, half);
        }
        solid = new TextureRegion(dot, half - 2, half - 2, 4, 4);
        // The pictures already have their colours multiplied by their opacity.
        batch.setBlendFunction(GL20.GL_ONE, GL20.GL_ONE_MINUS_SRC_ALPHA);
    }

    /** A white disc with a smooth edge. Its middle doubles as the plain white used for rectangles. */
    private static Pixmap paintDot() {
        Pixmap pixmap = new Pixmap(DOT, DOT, Pixmap.Format.RGBA8888);
        pixmap.setBlending(Pixmap.Blending.None);
        float middle = DOT / 2f;
        for (int y = 0; y < DOT; y++) {
            for (int x = 0; x < DOT; x++) {
                double distance = Math.hypot(x + 0.5 - middle, y + 0.5 - middle);
                int cover = (int) Math.round(255 * Math.max(0, Math.min(1, middle - distance)));
                pixmap.drawPixel(x, y, cover << 24 | cover << 16 | cover << 8 | cover);
            }
        }
        return pixmap;
    }

    void begin(int widthPx, int heightPx, int usableHeightPx) {
        width = widthPx;
        height = heightPx;
        unit = Math.min(widthPx / 360f, usableHeightPx / 560f);
        batch.setProjectionMatrix(new Matrix4().setToOrtho2D(0, 0, widthPx, heightPx));
        batch.begin();
        buttons.clear();
    }

    void end() {
        batch.end();
        texts.trim();
    }

    float unit() {
        return unit;
    }

    float width() {
        return width;
    }

    float height() {
        return height;
    }

    float measure(String text, float size, boolean bold) {
        return texts.measure(text, size, bold);
    }

    private void color(int argb) {
        float alpha = (argb >>> 24) / 255f;
        batch.setColor((argb >> 16 & 255) / 255f * alpha, (argb >> 8 & 255) / 255f * alpha,
                (argb & 255) / 255f * alpha, alpha);
    }

    void rect(float x, float y, float w, float h, int argb) {
        color(argb);
        batch.draw(solid, x, height - y - h, w, h);
    }

    /** A rectangle with round corners. Not for see-through colours. */
    void round(float x, float y, float w, float h, float radius, int argb) {
        float r = Math.min(radius, Math.min(w, h) / 2);
        rect(x + r, y, w - 2 * r, h, argb);
        rect(x, y + r, r, h - 2 * r, argb);
        rect(x + w - r, y + r, r, h - 2 * r, argb);
        for (int i = 0; i < 4; i++) {
            float cx = i % 2 == 0 ? x : x + w - r;
            float cy = i / 2 == 0 ? y : y + h - r;
            batch.draw(quarters[i], cx, height - cy - r, r, r);
        }
    }

    void circle(float cx, float cy, float radius, int argb) {
        color(argb);
        batch.draw(dot, cx - radius, height - cy - radius, 2 * radius, 2 * radius);
    }

    /** Text inside a box, in the middle of its height. It shrinks if it must, so nothing is ever cut off. */
    void text(String text, float x, float y, float w, float h, float size, int argb, boolean bold, Align align) {
        // A long word is first drawn a little narrower, and only then smaller. Long Tamil names stay readable.
        boolean longWord = text.indexOf(' ') < 0 && texts.measure(text, size, bold) > w;
        Texts.Picture picture = texts.fit(text, size, argb, longWord ? w / NARROWEST : w, h, bold,
                align == Align.CENTER);
        float narrow = longWord ? Math.min(1, w / picture.width()) : 1;
        float shown = picture.width() * narrow;
        float left = align == Align.LEFT ? x : align == Align.RIGHT ? x + w - shown : x + (w - shown) / 2;
        float top = y + (h - picture.height()) / 2;
        batch.setColor(1, 1, 1, 1);
        // Whole pixels keep the letters sharp.
        batch.draw(picture.texture, Math.round(left - picture.border * narrow),
                Math.round(height - top - picture.height() - picture.border), picture.texture.getWidth() * narrow,
                picture.texture.getHeight());
    }

    /** A number that changes often, drawn digit by digit so no new pictures are needed. */
    void number(String number, float x, float y, float h, float size, int argb) {
        float digit = texts.measure("0", size, true);
        float at = x;
        for (int i = 0; i < number.length(); i++) {
            String letter = number.substring(i, i + 1);
            float w = Character.isDigit(number.charAt(i)) ? digit : texts.measure(letter, size, true);
            text(letter, at, y, w + 1, h, size, argb, true, Align.CENTER);
            at += w;
        }
    }

    /** A button with a big label and, if it isn't null, a small line under it. */
    void button(String id, String label, String small, float x, float y, float w, float h, int argb, int ink,
            Runnable action) {
        boolean down = id.equals(pressed);
        float sink = down ? unit * 2 : 0;
        round(x, y + unit * 2, w, h, unit * 10, 0xFF0B1326);
        round(x, y + sink, w, h, unit * 10, argb);
        float pad = unit * 8;
        if (small == null) {
            text(label, x + pad, y + sink, w - 2 * pad, h, unit * 18, ink, true, Align.CENTER);
        } else {
            text(label, x + pad, y + sink + h * 0.08f, w - 2 * pad, h * 0.5f, unit * 18, ink, true, Align.CENTER);
            text(small, x + pad, y + sink + h * 0.56f, w - 2 * pad, h * 0.36f, unit * 12, ink, false, Align.CENTER);
        }
        area(id, x, y, w, h, action);
    }

    /** A place to tap that is already drawn. */
    void area(String id, float x, float y, float w, float h, Runnable action) {
        buttons.add(new Button(id, x, y, w, h, action));
    }

    /** Darkens everything drawn so far and switches its buttons off, for a dialog on top. */
    void cover() {
        buttons.clear();
        rect(0, 0, width, height, Colors.DIM);
    }

    private Button at(float x, float y) {
        for (int i = buttons.size() - 1; i >= 0; i--) {
            if (buttons.get(i).contains(x, y)) {
                return buttons.get(i);
            }
        }
        return null;
    }

    void touchDown(float x, float y) {
        Button button = at(x, y);
        pressed = button == null ? null : button.id;
    }

    /** Presses the button if the finger went down and came up on it. */
    void touchUp(float x, float y) {
        Button button = at(x, y);
        boolean same = button != null && button.id.equals(pressed);
        pressed = null;
        if (same) {
            // The screen is about to change, so a second tap must not reach the old buttons.
            buttons.clear();
            button.action.run();
        }
    }

    /** The button under the finger, or null. */
    String pressed() {
        return pressed;
    }

    void cancelTouch() {
        pressed = null;
    }

    /** Where the buttons are, for the automatic phone tests. */
    String describeButtons() {
        StringBuilder text = new StringBuilder();
        for (Button button : buttons) {
            text.append(String.format(Locale.ROOT, " %s@%d,%d", button.id, (int) (button.x + button.w / 2),
                    (int) (button.y + button.h / 2)));
        }
        return text.toString();
    }

    @Override
    public void dispose() {
        batch.dispose();
        dot.dispose();
        texts.dispose();
    }
}
