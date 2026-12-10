package ru.orki.game.screens;

import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.Input;
import com.badlogic.gdx.Preferences;
import com.badlogic.gdx.ScreenAdapter;
import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.graphics.GL20;
import com.badlogic.gdx.graphics.g2d.BitmapFont;
import com.badlogic.gdx.graphics.g2d.SpriteBatch;
import com.badlogic.gdx.graphics.glutils.ShapeRenderer;
import com.badlogic.gdx.math.Circle;
import com.badlogic.gdx.math.MathUtils;
import com.badlogic.gdx.math.Rectangle;
import com.badlogic.gdx.utils.ScreenUtils;
import ru.orki.game.BetaAssets;
import ru.orki.game.MainGame;
import ru.orki.game.entities.Bullet;
import ru.orki.game.entities.Enemy;
import ru.orki.game.systems.GameRun;

public class GameScreen extends ScreenAdapter {
    private static final Color HEADLIGHT = new Color(1f, 0.79f, 0.44f, 0.25f);
    private final MainGame game;
    private final GameRun run = new GameRun();
    private final ShapeRenderer shapes;
    private final SpriteBatch batch;
    private final BitmapFont font;
    private final Preferences records;
    private final BetaAssets assets;
    private int bestScore;
    private boolean paused;
    private float animationTime;

    public GameScreen(MainGame game) {
        this.game = game;
        shapes = game.getShapeRenderer();
        batch = game.getBatch();
        font = game.getFont();
        assets = game.getAssets();
        records = Gdx.app.getPreferences("gotham-after-dark");
        bestScore = records.getInteger("bestScore", 0);
    }

    // Читает ввод, обновляет заезд и передаёт события звуковой системе.
    @Override
    public void render(float delta) {
        boolean escape = Gdx.input.isKeyJustPressed(Input.Keys.ESCAPE);
        if ((run.getHp() == 0 && escape) || (paused && Gdx.input.isKeyJustPressed(Input.Keys.M))) {
            game.setScreen(new MainMenuScreen(game));
            return;
        }
        if (run.getHp() == 0 && Gdx.input.isKeyJustPressed(Input.Keys.ENTER)) {
            game.setScreen(new GameScreen(game));
            return;
        }
        if (escape) paused = !paused;
        if (!paused && run.getHp() > 0) {
            float step = Math.min(delta, 0.05f);
            int steer = 0;
            if (Gdx.input.isKeyPressed(Input.Keys.A)) steer--;
            if (Gdx.input.isKeyPressed(Input.Keys.D)) steer++;
            run.update(step, steer, Gdx.input.isKeyPressed(Input.Keys.SPACE),
                    Gdx.input.isKeyJustPressed(Input.Keys.Q), Gdx.input.isKeyJustPressed(Input.Keys.E));
            animationTime += step;
            for (GameRun.Cue cue : run.soundCues) assets.play(cue);
            run.soundCues.clear();
            if (run.getHp() == 0 && run.getScore() > bestScore) {
                bestScore = run.getScore();
                records.putInteger("bestScore", bestScore).flush();
            }
        }

        ScreenUtils.clear(0.035f, 0.045f, 0.075f, 1);
        drawRoadAndTraffic();
        drawEffectsAndPanel();
        drawText();
    }

    @Override
    public void pause() {
        if (run.getHp() > 0) paused = true;
    }

    // Смещает плитку дороги и переключает кадры спрайтов.
    private void drawRoadAndTraffic() {
        int frame = (int) (animationTime * 10) % 2;
        batch.begin();
        int tileHeight = assets.road.getHeight();
        for (float y = -(run.getDistance() % tileHeight); y < GameRun.HEIGHT; y += tileHeight) {
            batch.draw(assets.road, 0, y, GameRun.WIDTH, tileHeight);
        }
        batch.end();
        drawHeadlights();
        batch.begin();
        Circle pit = run.getPothole();
        if (pit != null) batch.draw(assets.pit[frame], pit.x - pit.radius, pit.y - pit.radius, pit.radius * 2, pit.radius * 2);
        for (Enemy enemy : run.enemies) {
            if (enemy.isDisabled()) batch.setColor(0.48f, 0.78f, 1, 1);
            assets.drawEnemy(batch, enemy, enemy.isDisabled() ? 0 : frame);
            batch.setColor(Color.WHITE);
        }
        for (Bullet bullet : run.bullets) {
            if (bullet.type != Bullet.Type.ICE_BEAM) assets.drawProjectile(batch, bullet, frame);
        }
        if (run.isFrozen()) batch.setColor(0.6f, 0.85f, 1, 1);
        else if (run.getDamageTimer() > 0 && frame == 0) batch.setColor(1, 0.46f, 0.55f, 0.62f);
        assets.draw(batch, assets.player[frame], run.player);
        batch.setColor(Color.WHITE);
        batch.end();
    }

    private void drawHeadlights() {
        Rectangle player = run.player;
        Gdx.gl.glEnable(GL20.GL_BLEND);
        Gdx.gl.glBlendFunc(GL20.GL_SRC_ALPHA, GL20.GL_ONE_MINUS_SRC_ALPHA);
        shapes.begin(ShapeRenderer.ShapeType.Filled);
        for (int lamp = 0; lamp < 2; lamp++) {
            float x = player.x + 8 + lamp * (player.width - 16);
            float y = player.y + player.height - 4;
            shapes.triangle(x, y, x - 27, y + 148, x + 27, y + 148,
                    HEADLIGHT, Color.CLEAR, Color.CLEAR);
        }
        shapes.end();
        Gdx.gl.glDisable(GL20.GL_BLEND);
    }

    // Рисует предупреждение о луче, щит, волну ЭМИ и состояние заезда.
    private void drawEffectsAndPanel() {
        Gdx.gl.glEnable(GL20.GL_BLEND);
        Gdx.gl.glBlendFunc(GL20.GL_SRC_ALPHA, GL20.GL_ONE_MINUS_SRC_ALPHA);
        shapes.begin(ShapeRenderer.ShapeType.Filled);
        shapes.setColor(0.52f, 0.65f, 0.78f, 0.30f);
        for (int i = 0; i < 104; i++) {
            float x = (i * 73 + i * i * 19) % GameRun.WIDTH;
            float y = GameRun.HEIGHT - (i * 127 + animationTime * (430 + i % 4 * 90)) % GameRun.HEIGHT;
            shapes.rectLine(x, y, x - 5, y - 16, 0.8f);
        }
        Enemy boss = run.getBoss();
        if (boss != null && boss.isWarningOfRam()) drawRamWarning(boss.bounds);
        for (Bullet bullet : run.bullets) {
            if (bullet.type != Bullet.Type.ICE_BEAM) continue;
            Rectangle b = bullet.bounds;
            float left = Math.max(GameRun.ROAD_LEFT, b.x);
            float right = Math.min(GameRun.ROAD_RIGHT, b.x + b.width);
            boolean firing = bullet.getAge() >= 0.85f;
            float pulse = (float) Math.sin(animationTime * 35) * 0.07f;
            shapes.setColor(0.32f, 0.8f, 1, firing ? 0.34f + pulse : 0.12f + pulse);
            shapes.rect(left, b.y, right - left, b.height);
            shapes.setColor(0.65f, 0.91f, 1, firing ? 0.9f : 0.55f);
            shapes.rect(left, b.y, 2, b.height);
            shapes.rect(right - 2, b.y, 2, b.height);
        }
        Rectangle p = run.player;
        if (run.isRamming()) {
            shapes.setColor(0.34f, 0.74f, 1, 0.33f);
            shapes.ellipse(p.x - 10, p.y - 12, p.width + 20, p.height + 24);
        }
        if (run.getEmpWave() > 0) drawEmpWave();
        shapes.setColor(0.045f, 0.07f, 0.13f, 0.96f);
        shapes.rect(0, 743, GameRun.WIDTH, 57);
        shapes.rect(0, 0, GameRun.WIDTH, 53);
        shapes.setColor(0.18f, 0.26f, 0.37f, 1);
        shapes.rect(20, 757, 99, 5);
        shapes.rect(148, 757, 166, 5);
        shapes.setColor(0.27f, 0.90f, 0.74f, 1);
        shapes.rect(20, 757, 99f * run.getHp() / GameRun.MAX_HP, 5);
        if (boss != null) {
            shapes.setColor(0.99f, 0.38f, 0.54f, 1);
            shapes.rect(148, 757, 166f * boss.getHp() / boss.type.maxHp, 5);
        }
        drawCooldown(20, run.getEmpCooldown(), GameRun.EMP_COOLDOWN);
        drawCooldown(132, run.getRamCooldown(), GameRun.RAM_COOLDOWN);
        if (paused || run.getHp() == 0) {
            shapes.setColor(0.02f, 0.03f, 0.07f, 0.76f);
            shapes.rect(0, 53, GameRun.WIDTH, 690);
            shapes.setColor(0.07f, 0.11f, 0.19f, 1);
            shapes.rect(50, 306, 380, 169);
        }
        shapes.end();
        Gdx.gl.glDisable(GL20.GL_BLEND);
    }

    private void drawRamWarning(Rectangle lane) {
        float pulse = 0.5f + 0.5f * MathUtils.sin(animationTime * 28);
        shapes.setColor(1f, 0.14f, 0.12f, 0.14f + pulse * 0.18f);
        shapes.rect(lane.x, 79, lane.width, lane.y - 79);
        shapes.setColor(1f, 0.41f, 0.2f, 0.91f);
        shapes.rect(lane.x, 79, 3, lane.y - 79);
        shapes.rect(lane.x + lane.width - 3, 79, 3, lane.y - 79);
        for (int y = 152; y < lane.y - 24; y += 84) {
            float center = lane.x + lane.width / 2;
            shapes.triangle(center - 9, y + 9, center + 9, y + 9, center, y - 5);
        }
    }

    private void drawEmpWave() {
        float remaining = run.getEmpWave() / GameRun.EMP_WAVE_DURATION;
        float radius = 14 + (1 - remaining) * 780;
        float x = run.getEmpX();
        float y = run.getEmpY();
        for (int ring = 0; ring < 3; ring++) {
            float r = radius - ring * 22;
            if (r <= 0) continue;
            for (int i = 0; i < 72; i++) {
                float a = i * 5f;
                float b = a + 5;
                float wave = MathUtils.sinDeg(a * 7 + animationTime * 300) * 4;
                float x1 = x + r * MathUtils.cosDeg(a);
                float y1 = y + r * MathUtils.sinDeg(a);
                float x2 = x + r * MathUtils.cosDeg(b);
                float y2 = y + r * MathUtils.sinDeg(b);
                shapes.setColor(0.15f, 0.57f, 1f, remaining * 0.27f);
                shapes.rectLine(x1, y1, x2, y2, 14 - ring * 3);
                shapes.setColor(0.65f, 0.94f, 1f, remaining * (0.95f - ring * 0.24f));
                shapes.rectLine(x1, y1, x2, y2, 3 - ring);
                if (ring == 0 && i % 4 == 0) {
                    shapes.rectLine(x1, y1, x2 + wave * 2, y2 - wave * 3, 1.6f);
                }
            }
        }
    }

    private void drawCooldown(float x, float remaining, float duration) {
        shapes.setColor(0.18f, 0.26f, 0.37f, 1);
        shapes.rect(x, 12, 88, 4);
        shapes.setColor(0.32f, 0.75f, 0.98f, 1);
        shapes.rect(x, 12, 88 * (1 - remaining / duration), 4);
    }

    private void drawText() {
        batch.begin();
        font.getData().setScale(1);
        font.setColor(Color.WHITE);
        font.draw(batch, "ARMOR", 20, 782);
        if (run.getHealedHp() > 0) {
            font.setColor(0.4f, 1, 0.65f, 1);
            font.draw(batch, "+" + run.getHealedHp(), 88, 782);
            font.setColor(Color.WHITE);
        }
        Enemy boss = run.getBoss();
        String target = boss == null ? "NEXT BOSS  " + run.getNextBossScore() : switch (boss.type) {
            case BOSS_VAN -> "JOKER VAN";
            case BOSS_ARMORED -> "BANE APC";
            case BOSS_ROLLER -> "FREEZE ROLLER";
            default -> throw new IllegalStateException("Unsupported boss");
        };
        font.draw(batch, target, 148, 782);
        if (boss != null && boss.isWarningOfRam()) {
            font.setColor(1f, 0.44f, 0.29f, 1);
            centerText("RAM INCOMING", 716);
            font.setColor(Color.WHITE);
        }
        font.draw(batch, "SCORE  " + run.getScore(), 325, 782);
        font.draw(batch, "Q  EMP" + cooldownLabel(run.getEmpCooldown()), 20, 38);
        font.draw(batch, "E  RAM" + cooldownLabel(run.getRamCooldown()), 132, 38);
        font.draw(batch, run.isFrozen() ? "FROZEN" : "A/D  MOVE     SPACE  FIRE", 248, 38);
        if (paused || run.getHp() == 0) {
            font.getData().setScale(1.7f);
            centerText(paused ? "PAUSED" : "GAME OVER", 435);
            font.getData().setScale(1);
            if (!paused) centerText("Score " + run.getScore() + "     Best " + bestScore, 387);
            centerText(paused ? "[ESC] Resume       [M] Menu" : "[ENTER] Retry       [ESC] Menu", 342);
        }
        batch.end();
    }

    private String cooldownLabel(float remaining) {
        return remaining == 0 ? "" : " " + (int) Math.ceil(remaining);
    }

    private void centerText(String text, float y) {
        game.getGlyphLayout().setText(font, text);
        font.draw(batch, text, (GameRun.WIDTH - game.getGlyphLayout().width) / 2, y);
    }
}
