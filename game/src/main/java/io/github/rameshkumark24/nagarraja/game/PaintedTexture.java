package io.github.rameshkumark24.nagarraja.game;

import com.badlogic.gdx.graphics.Pixmap;
import com.badlogic.gdx.graphics.Texture;
import com.badlogic.gdx.graphics.TextureData;
import com.badlogic.gdx.utils.GdxRuntimeException;

/**
 * A texture drawn by code. It remembers how to paint itself, so libGDX can paint it again when Android throws the
 * graphics memory away; a plain Pixmap texture would come back black. Adapted from CanvasTextureData in the owner's
 * Bazaar Boss game.
 */
final class PaintedTexture extends Texture {

    interface Recipe {
        Pixmap paint();
    }

    PaintedTexture(Recipe recipe) {
        super(new Data(recipe));
        setFilter(TextureFilter.Linear, TextureFilter.Linear);
    }

    private static final class Data implements TextureData {
        private final Recipe recipe;
        private final int width;
        private final int height;
        private Pixmap ready;

        Data(Recipe recipe) {
            this.recipe = recipe;
            this.ready = recipe.paint();
            this.width = ready.getWidth();
            this.height = ready.getHeight();
        }

        @Override
        public TextureDataType getType() {
            return TextureDataType.Pixmap;
        }

        @Override
        public boolean isPrepared() {
            return ready != null;
        }

        @Override
        public void prepare() {
            if (ready != null) {
                throw new GdxRuntimeException("Already painted");
            }
            ready = recipe.paint();
        }

        @Override
        public Pixmap consumePixmap() {
            if (ready == null) {
                throw new GdxRuntimeException("Not painted yet");
            }
            Pixmap pixmap = ready;
            ready = null;
            return pixmap;
        }

        @Override
        public boolean disposePixmap() {
            return true;
        }

        @Override
        public void consumeCustomData(int target) {
            throw new GdxRuntimeException("This is a Pixmap, not custom data");
        }

        @Override
        public int getWidth() {
            return width;
        }

        @Override
        public int getHeight() {
            return height;
        }

        @Override
        public Pixmap.Format getFormat() {
            return Pixmap.Format.RGBA8888;
        }

        @Override
        public boolean useMipMaps() {
            return false;
        }

        @Override
        public boolean isManaged() {
            return true;
        }
    }
}
