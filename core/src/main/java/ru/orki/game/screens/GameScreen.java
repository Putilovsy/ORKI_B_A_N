package ru.orki.game.screens;

import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.Input;
import com.badlogic.gdx.Preferences;
import com.badlogic.gdx.ScreenAdapter;
import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.graphics.g2d.BitmapFont;
import com.badlogic.gdx.graphics.g2d.SpriteBatch;
import com.badlogic.gdx.graphics.glutils.ShapeRenderer;
import com.badlogic.gdx.math.Circle;
import com.badlogic.gdx.math.Rectangle;
import com.badlogic.gdx.utils.ScreenUtils;
import ru.orki.game.MainGame;
import ru.orki.game.entities.Bullet;
import ru.orki.game.entities.Enemy;
import ru.orki.game.systems.GameRun;

public class GameScreen extends ScreenAdapter {
    private final MainGame game;
    private final GameRun run = new GameRun();
    private final ShapeRenderer shapes;
    private final SpriteBatch batch;
    private final BitmapFont font;
    private final Preferences records;
    private int bestScore;

    public GameScreen(MainGame game) {
        this.game = game;
        shapes = game.getShapeRenderer();
        batch = game.getBatch();
        font = game.getFont();
        records = Gdx.app.getPreferences("gotham-after-dark");
        bestScore = records.getInteger("bestScore", 0);
    }

    @Override
    public void render(float delta) {
        if (Gdx.input.isKeyJustPressed(Input.Keys.ESCAPE)) {
            game.setScreen(new MainMenuScreen(game));
            return;
        }
        if (run.getHp() > 0) {
            int moveX = 0;
            if (Gdx.input.isKeyPressed(Input.Keys.A)) moveX--;
            if (Gdx.input.isKeyPressed(Input.Keys.D)) moveX++;
            boolean shooting = Gdx.input.isKeyPressed(Input.Keys.SPACE);
            // Ограничиваем скачок времени, например после перетаскивания окна.
            run.update(Math.min(delta, 0.05f), moveX, shooting);
            if (run.getHp() == 0 && run.getScore() > bestScore) {
                bestScore = run.getScore();
                records.putInteger("bestScore", bestScore).flush();
            }
        } else if (Gdx.input.isKeyJustPressed(Input.Keys.ENTER)) {
            game.setScreen(new GameScreen(game));
            return;
        }

        ScreenUtils.clear(0.04f, 0.06f, 0.09f, 1);
        shapes.begin(ShapeRenderer.ShapeType.Filled);
        drawRoad();
        drawTraffic();
        drawPanel();
        shapes.end();
        drawText();
    }

    private void drawRoad() {
        shapes.setColor(0.12f, 0.14f, 0.18f, 1);
        shapes.rect(GameRun.ROAD_LEFT, 0, GameRun.ROAD_RIGHT - GameRun.ROAD_LEFT, GameRun.HEIGHT);
        shapes.setColor(Color.SLATE);
        shapes.rect(GameRun.ROAD_LEFT - 4, 0, 4, GameRun.HEIGHT);
        shapes.rect(GameRun.ROAD_RIGHT, 0, 4, GameRun.HEIGHT);
        float offset = run.getDistance() % 80;
        for (float y = -offset; y < GameRun.HEIGHT; y += 80) {
            shapes.rect(178, y, 4, 38);
            shapes.rect(298, y, 4, 38);
        }
        Circle pit = run.getPothole();
        if (pit != null) {
            shapes.setColor(0.48f, 0.44f, 0.39f, 1);
            shapes.circle(pit.x, pit.y, pit.radius, 9);
            shapes.setColor(0.045f, 0.04f, 0.05f, 1);
            shapes.circle(pit.x + 1, pit.y + 2, pit.radius - 4, 9);
        }
    }

    private void drawTraffic() {
        for (Enemy enemy : run.enemies) {
            Rectangle b = enemy.bounds;
            Color color = switch (enemy.type) {
                case MOTORCYCLE -> Color.ORANGE;
                case PICKUP -> Color.FIREBRICK;
                case BOSS_VAN -> Color.PURPLE;
            };
            shapes.setColor(color);
            shapes.rect(b.x, b.y, b.width, b.height);
            shapes.setColor(Color.LIGHT_GRAY);
            shapes.rect(b.x + 4, b.y + 7, b.width - 8, 5);
        }
        Rectangle p = run.player;
        shapes.setColor(Color.SLATE);
        shapes.rect(p.x - 1, p.y - 1, p.width + 2, p.height + 2);
        shapes.setColor(run.getDamageTimer() > 0 ? Color.WHITE : Color.BLACK);
        shapes.rect(p.x, p.y, p.width, p.height);
        shapes.setColor(Color.NAVY);
        shapes.rect(p.x + 4, p.y + p.height - 14, p.width - 8, 8);

        for (Bullet bullet : run.bullets) {
            Rectangle b = bullet.bounds;
            if (bullet.type == Bullet.Type.BARREL) {
                drawBarrel(b, bullet.getBarrelHp());
            } else {
                shapes.setColor(bullet.type == Bullet.Type.PLAYER_SHOT ? Color.LIME : Color.SCARLET);
                shapes.rect(b.x, b.y, b.width, b.height);
            }
        }
    }

    private void drawBarrel(Rectangle b, int hp) {
        shapes.setColor(Color.BROWN);
        shapes.ellipse(b.x, b.y, b.width, 8, 16);
        shapes.rect(b.x, b.y + 4, b.width, b.height - 8);
        shapes.setColor(Color.GOLD);
        shapes.ellipse(b.x, b.y + b.height - 8, b.width, 8, 16);
        shapes.setColor(Color.LIGHT_GRAY);
        shapes.rect(b.x, b.y + 7, b.width, 3);
        if (hp == 2) shapes.rect(b.x, b.y + 18, b.width, 3);
    }

    private void drawPanel() {
        shapes.setColor(Color.DARK_GRAY);
        shapes.rect(0, GameRun.HEIGHT - 44, GameRun.WIDTH, 44);
        shapes.setColor(Color.BLACK);
        shapes.rect(40, 773, 65, 10);
        shapes.setColor(Color.GREEN);
        shapes.rect(40, 773, 65f * run.getHp() / GameRun.MAX_HP, 10);
        if (run.getHp() == 0) {
            shapes.setColor(0.06f, 0.08f, 0.12f, 1);
            shapes.rect(55, 309, 370, 172);
        }
    }

    private void drawText() {
        batch.begin();
        font.getData().setScale(1);
        font.setColor(Color.WHITE);
        font.draw(batch, "HP", 12, 786);
        Enemy boss = run.getBoss();
        String target = boss == null ? "Boss at " + run.getNextBossScore() : "Van HP: " + boss.getHp();
        font.draw(batch, target, 130, 786);
        font.draw(batch, "Score: " + run.getScore(), 320, 786);
        if (run.getHp() == 0) {
            font.getData().setScale(1.6f);
            centerText("GAME OVER", 453);
            font.getData().setScale(1);
            centerText("Score: " + run.getScore() + "    Best: " + bestScore, 404);
            centerText("[ENTER] Retry     [ESC] Menu", 354);
        }
        batch.end();
    }

    private void centerText(String text, float y) {
        game.getGlyphLayout().setText(font, text);
        font.draw(batch, text, (GameRun.WIDTH - game.getGlyphLayout().width) / 2, y);
    }
}
