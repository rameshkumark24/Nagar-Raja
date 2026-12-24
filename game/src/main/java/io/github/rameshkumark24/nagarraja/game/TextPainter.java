package io.github.rameshkumark24.nagarraja.game;

import com.badlogic.gdx.graphics.Pixmap;

/**
 * Draws a piece of text to a picture. libGDX's own text can't join Tamil and Hindi letters, so the phone's text
 * engine does it, and libGDX only shows the result.
 */
public interface TextPainter {

    /** The empty border on each side of the picture, as a share of the text size: no letter is ever cut off. */
    float BORDER = 0.25f;

    /**
     * @param sizePx the text size in pixels
     * @param argb the colour, as 0xAARRGGBB
     * @param maxWidthPx where lines wrap
     * @param center whether wrapped lines are centred
     * @return a new picture with premultiplied colours, as wide as its longest line plus the border. The caller
     *         disposes it.
     */
    Pixmap paint(String text, float sizePx, int argb, int maxWidthPx, boolean bold, boolean center);

    /** How wide this text would be on one line, without the border. */
    float measure(String text, float sizePx, boolean bold);

    static int border(float sizePx) {
        return (int) Math.ceil(sizePx * BORDER);
    }
}
