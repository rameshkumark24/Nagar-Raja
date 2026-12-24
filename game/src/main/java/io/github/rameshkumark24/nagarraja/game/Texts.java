package io.github.rameshkumark24.nagarraja.game;

import com.badlogic.gdx.graphics.Pixmap;
import com.badlogic.gdx.utils.Disposable;
import java.util.HashMap;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.Map;

/** Pictures of texts, painted once and kept while they are in use. */
final class Texts implements Disposable {

    private static final int KEEP = 260;
    private static final float SMALLEST = 6;

    static final class Picture {
        final PaintedTexture texture;
        /** The empty border around the letters. */
        final int border;

        Picture(PaintedTexture texture, int border) {
            this.texture = texture;
            this.border = border;
        }

        float width() {
            return texture.getWidth() - 2f * border;
        }

        float height() {
            return texture.getHeight() - 2f * border;
        }
    }

    private final TextPainter painter;
    private final Map<String, Picture> pictures = new LinkedHashMap<>(64, 0.75f, true);
    private final Map<String, Float> widths = new HashMap<>();

    Texts(TextPainter painter) {
        this.painter = painter;
    }

    /** How wide the text is on one line. Remembered, because Android takes long to measure and screens ask often. */
    float measure(String text, float size, boolean bold) {
        String key = (int) (size * 4) + (bold ? "b " : " ") + text;
        Float width = widths.get(key);
        if (width == null) {
            width = painter.measure(text, size, bold);
            widths.put(key, width);
        }
        return width;
    }

    /** The text at this size, or smaller if it doesn't fit the box. Lines wrap between words, never inside one. */
    Picture fit(String text, float size, int argb, float boxWidth, float boxHeight, boolean bold, boolean center) {
        String key = (int) boxWidth + "x" + (int) boxHeight + " " + (int) (size * 4) + " " + argb
                + (bold ? "b" : "") + (center ? "c" : "") + " " + text;
        Picture picture = pictures.get(key);
        if (picture == null) {
            picture = paint(text, size, argb, boxWidth, boxHeight, bold, center);
            pictures.put(key, picture);
        }
        return picture;
    }

    private Picture paint(String text, float wanted, int argb, float boxWidth, float boxHeight, boolean bold,
            boolean center) {
        float widest = 1;
        for (String word : text.split(" ")) {
            widest = Math.max(widest, measure(word, wanted, bold));
        }
        // A little room to spare, because a text's width doesn't shrink exactly in step with its size.
        float size = widest > boxWidth ? wanted * boxWidth / widest * 0.97f : wanted;
        while (true) {
            int border = TextPainter.border(size);
            int maxWidth = (int) Math.ceil(boxWidth) + 2 * border;
            Pixmap pixmap = painter.paint(text, size, argb, maxWidth, bold, center);
            boolean fits = pixmap.getHeight() - 2 * border <= boxHeight;
            pixmap.dispose();
            if (fits || size <= SMALLEST) {
                float finalSize = size;
                return new Picture(new PaintedTexture(
                        () -> painter.paint(text, finalSize, argb, maxWidth, bold, center)), border);
            }
            size *= 0.92f;
        }
    }

    /** Lets go of texts not used for a while. Call between frames, never while the batch still holds one. */
    void trim() {
        Iterator<Picture> oldest = pictures.values().iterator();
        while (pictures.size() > KEEP) {
            oldest.next().texture.dispose();
            oldest.remove();
        }
        if (widths.size() > 4 * KEEP) {
            widths.clear();
        }
    }

    @Override
    public void dispose() {
        for (Picture picture : pictures.values()) {
            picture.texture.dispose();
        }
        pictures.clear();
    }
}
