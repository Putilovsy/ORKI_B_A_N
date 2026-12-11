package ru.orki.game.screens;

import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.graphics.g2d.BitmapFont;
import com.badlogic.gdx.graphics.g2d.GlyphLayout;
import com.badlogic.gdx.graphics.g2d.SpriteBatch;
import com.badlogic.gdx.graphics.glutils.ShapeRenderer;
import com.badlogic.gdx.math.Rectangle;
import com.badlogic.gdx.utils.viewport.Viewport;
import ru.orki.game.BetaAssets;
import ru.orki.game.MainGame;

/** Общие цвета, подписи и отрисовка кнопок меню. */
final class MenuSkin {
    static final Color PAPER = Color.valueOf("F5F1E8");
    static final Color MUTED = Color.valueOf("AEB8C2");
    static final Color GOLD = Color.valueOf("FFCA77");
    static final Color DANGER = Color.valueOf("FF7868");
    static final Color INK = Color.valueOf("10151D");
    static final Color PANEL = Color.valueOf("171F2A");
    private static final Color BORDER = Color.valueOf("465364");
    private static final Color PRIMARY_HOVER = Color.valueOf("FFE4AD");
    private static final Color SECONDARY_HOVER = Color.valueOf("293849");

    private final SpriteBatch batch;
    private final ShapeRenderer shapes;
    private final BetaAssets assets;
    private final GlyphLayout layout;
    private final Viewport viewport;
    private float pixelScaleX = 1, pixelScaleY = 1;
    private float pixelOffsetX, pixelOffsetY;

    MenuSkin(MainGame game) {
        batch = game.getBatch();
        shapes = game.getShapeRenderer();
        assets = game.getAssets();
        layout = game.getGlyphLayout();
        viewport = game.getViewport();
    }

    // Учитываем поля FitViewport и реальные пиксели экрана при разном DPI.
    void updatePixelGrid() {
        if (viewport.getScreenWidth() <= 0 || viewport.getScreenHeight() <= 0) return;
        float densityX = Gdx.graphics.getBackBufferWidth() / (float) Math.max(1, Gdx.graphics.getWidth());
        float densityY = Gdx.graphics.getBackBufferHeight() / (float) Math.max(1, Gdx.graphics.getHeight());
        pixelScaleX = viewport.getScreenWidth() * densityX / viewport.getWorldWidth();
        pixelScaleY = viewport.getScreenHeight() * densityY / viewport.getWorldHeight();
        pixelOffsetX = viewport.getScreenX() * densityX;
        pixelOffsetY = viewport.getScreenY() * densityY;
    }

    // Рисует фон и рамку в пределах той же области, которая принимает клики.
    void drawButton(Rectangle button, boolean hovered, boolean primary) {
        shapes.setColor(hovered || primary ? GOLD : BORDER);
        shapes.rect(button.x, button.y, button.width, button.height);
        shapes.setColor(primary ? (hovered ? PRIMARY_HOVER : GOLD) : (hovered ? SECONDARY_HOVER : INK));
        shapes.rect(button.x + 1, button.y + 1, button.width - 2, button.height - 2);
    }

    void buttonText(Rectangle button, String title, String key, boolean primary) {
        float center = button.y + button.height / 2;
        Color titleColor = primary ? INK : PAPER;
        label(title, button.x + 14, center + 8, 24, titleColor);
        rightLabel(key, button.x + button.width - 13, center + 6, 16, primary ? INK : MUTED);
    }

    void drawKeycap(float x, float y, float width, Color accent) {
        shapes.setColor(accent);
        shapes.rect(x, y, width, 20);
        shapes.setColor(INK);
        shapes.rect(x + 1, y + 2, width - 2, 17);
    }

    void keycapText(String key, float x, float y, float width, Color accent) {
        centerLabel(key, x + width / 2, y + 15, 15, accent);
    }

    void label(String text, float x, float top, float size, Color tint) {
        BitmapFont font = measure(text, size, tint);
        draw(font, x, top);
    }

    void rightLabel(String text, float x, float top, float size, Color tint) {
        BitmapFont font = measure(text, size, tint);
        draw(font, x - layout.width, top);
    }

    void centerLabel(String text, float centerX, float top, float size, Color tint) {
        BitmapFont font = measure(text, size, tint);
        draw(font, centerX - layout.width / 2, top);
    }

    private BitmapFont measure(String text, float size, Color tint) {
        float pixelSize = size * pixelScaleY;
        BitmapFont font;
        float atlasSize;
        if (pixelSize <= 32) {
            font = assets.menuFontSmall;
            atlasSize = 24;
        } else if (pixelSize <= 88) {
            font = assets.menuFont;
            atlasSize = 64;
        } else {
            font = assets.menuFontDisplay;
            atlasSize = 144;
        }
        font.getData().setScale(size / atlasSize);
        font.setColor(tint);
        layout.setText(font, text);
        return font;
    }

    private void draw(BitmapFont font, float x, float top) {
        float snappedX = (Math.round(x * pixelScaleX + pixelOffsetX) - pixelOffsetX) / pixelScaleX;
        float snappedY = (Math.round(top * pixelScaleY + pixelOffsetY) - pixelOffsetY) / pixelScaleY;
        font.draw(batch, layout, snappedX, snappedY);
    }
}
