package ru.orki.game;

import com.badlogic.gdx.Game;
import com.badlogic.gdx.graphics.g2d.BitmapFont;
import com.badlogic.gdx.graphics.g2d.GlyphLayout;
import com.badlogic.gdx.graphics.g2d.SpriteBatch;
import com.badlogic.gdx.graphics.glutils.ShapeRenderer;
import com.badlogic.gdx.utils.viewport.FitViewport;
import ru.orki.game.systems.GameRun;
import ru.orki.game.screens.MainMenuScreen;

/**
 * Главный класс приложения Gotham: After Dark.
 * Наследует com.badlogic.gdx.Game для поддержки переключения экранов (Screen).
 * Хранит общие рендереры (ShapeRenderer, SpriteBatch, BitmapFont).
 */
public class MainGame extends Game {

    private ShapeRenderer shapeRenderer;
    private SpriteBatch batch;
    private BitmapFont font;
    private GlyphLayout glyphLayout;
    private FitViewport viewport;
    private BetaAssets assets;

    @Override
    public void create() {
        viewport = new FitViewport(GameRun.WIDTH, GameRun.HEIGHT);
        shapeRenderer = new ShapeRenderer();
        batch = new SpriteBatch();
        font = new BitmapFont(); // Встроенный шрифт LibGDX Arial
        glyphLayout = new GlyphLayout();
        assets = new BetaAssets();

        // Запуск с экрана главного меню
        setScreen(new MainMenuScreen(this));
    }

    public ShapeRenderer getShapeRenderer() {
        return shapeRenderer;
    }

    public SpriteBatch getBatch() {
        return batch;
    }

    public BitmapFont getFont() {
        return font;
    }

    public GlyphLayout getGlyphLayout() {
        return glyphLayout;
    }

    public FitViewport getViewport() {
        return viewport;
    }

    public BetaAssets getAssets() {
        return assets;
    }

    @Override
    public void resize(int width, int height) {
        viewport.update(width, height, true);
        batch.setProjectionMatrix(viewport.getCamera().combined);
        shapeRenderer.setProjectionMatrix(viewport.getCamera().combined);
        super.resize(width, height);
    }

    @Override
    public void dispose() {
        super.dispose();
        assets.dispose();
        if (shapeRenderer != null) {
            shapeRenderer.dispose();
        }
        if (batch != null) {
            batch.dispose();
        }
        if (font != null) {
            font.dispose();
        }
    }
}
