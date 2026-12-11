package ru.orki.game.screens;

import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.Input;
import com.badlogic.gdx.ScreenAdapter;
import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.graphics.GL20;
import com.badlogic.gdx.graphics.g2d.SpriteBatch;
import com.badlogic.gdx.graphics.glutils.ShapeRenderer;
import com.badlogic.gdx.math.Rectangle;
import com.badlogic.gdx.math.Vector2;
import com.badlogic.gdx.utils.ScreenUtils;
import ru.orki.game.MainGame;
import ru.orki.game.systems.GameRun;

public class MainMenuScreen extends ScreenAdapter {
    private static final Color VIGNETTE = new Color(0.018f, 0.026f, 0.045f, 0.98f);
    private final MainGame game;
    private final SpriteBatch batch;
    private final ShapeRenderer shapes;
    private final MenuSkin skin;
    private final Vector2 mouse = new Vector2();
    private final Rectangle playButton = new Rectangle(32, 132, 416, 52);
    private final Rectangle exitButton = new Rectangle(32, 77, 416, 43);
    private final int bestScore;

    public MainMenuScreen(MainGame game) {
        this.game = game;
        batch = game.getBatch();
        shapes = game.getShapeRenderer();
        skin = new MenuSkin(game);
        bestScore = Gdx.app.getPreferences("gotham-after-dark").getInteger("bestScore", 0);
    }

    @Override
    public void render(float delta) {
        game.getViewport().unproject(mouse.set(Gdx.input.getX(), Gdx.input.getY()));
        boolean click = Gdx.input.isButtonJustPressed(Input.Buttons.LEFT);
        boolean playHovered = playButton.contains(mouse);
        boolean exitHovered = exitButton.contains(mouse);
        if ((click && playHovered) || Gdx.input.isKeyJustPressed(Input.Keys.ENTER)
                || Gdx.input.isKeyJustPressed(Input.Keys.SPACE) || Gdx.input.isKeyJustPressed(Input.Keys.NUM_1)) {
            game.setScreen(new GameScreen(game));
            return;
        }
        if ((click && exitHovered) || Gdx.input.isKeyJustPressed(Input.Keys.ESCAPE)
                || Gdx.input.isKeyJustPressed(Input.Keys.NUM_2)) {
            Gdx.app.exit();
            return;
        }

        ScreenUtils.clear(0.018f, 0.026f, 0.045f, 1);
        batch.begin();
        batch.draw(game.getAssets().menuBackdrop, 0, 0, GameRun.WIDTH, GameRun.HEIGHT);
        batch.end();

        Gdx.gl.glEnable(GL20.GL_BLEND);
        Gdx.gl.glBlendFunc(GL20.GL_SRC_ALPHA, GL20.GL_ONE_MINUS_SRC_ALPHA);
        shapes.begin(ShapeRenderer.ShapeType.Filled);
        shapes.rect(0, 0, GameRun.WIDTH, 326, VIGNETTE, VIGNETTE, Color.CLEAR, Color.CLEAR);
        shapes.setColor(MenuSkin.GOLD);
        shapes.rect(32, 751, 32, 3);
        shapes.setColor(0.08f, 0.11f, 0.15f, 0.88f);
        shapes.rect(32, 202, 416, 46);
        shapes.setColor(MenuSkin.GOLD);
        shapes.rect(32, 202, 2, 46);
        shapes.setColor(MenuSkin.PANEL);
        shapes.rect(32, 64, 416, 1);
        skin.drawButton(playButton, playHovered, true);
        skin.drawButton(exitButton, exitHovered, false);
        skin.drawKeycap(32, 27, 38, MenuSkin.MUTED);
        skin.drawKeycap(139, 27, 48, MenuSkin.MUTED);
        skin.drawKeycap(273, 27, 24, MenuSkin.MUTED);
        skin.drawKeycap(390, 27, 24, MenuSkin.MUTED);
        shapes.end();
        Gdx.gl.glDisable(GL20.GL_BLEND);

        skin.updatePixelGrid();
        batch.begin();
        skin.label("GOTHAM", 32, 728, 105, MenuSkin.PAPER);
        skin.label("AFTER DARK", 34, 636, 51, MenuSkin.GOLD);
        skin.label("BEST SCORE", 47, 232, 19, MenuSkin.MUTED);
        skin.rightLabel(Integer.toString(bestScore), 434, 238, 33, MenuSkin.GOLD);
        skin.buttonText(playButton, "START RUN", "ENTER", true);
        skin.buttonText(exitButton, "EXIT GAME", "ESC", false);
        skin.keycapText("A / D", 32, 27, 38, MenuSkin.PAPER);
        skin.label("MOVE", 76, 42, 16, MenuSkin.MUTED);
        skin.keycapText("SPACE", 139, 27, 48, MenuSkin.PAPER);
        skin.label("FIRE", 193, 42, 16, MenuSkin.MUTED);
        skin.keycapText("Q", 273, 27, 24, MenuSkin.PAPER);
        skin.label("EMP", 303, 42, 16, MenuSkin.MUTED);
        skin.keycapText("E", 390, 27, 24, MenuSkin.PAPER);
        skin.label("RAM", 420, 42, 16, MenuSkin.MUTED);
        batch.end();
    }
}
