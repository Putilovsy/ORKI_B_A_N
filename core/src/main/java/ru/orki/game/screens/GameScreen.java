package ru.orki.game.screens;

import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.Input;
import com.badlogic.gdx.Preferences;
import com.badlogic.gdx.ScreenAdapter;
import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.graphics.GL20;
import com.badlogic.gdx.graphics.g2d.Sprite;
import com.badlogic.gdx.graphics.g2d.SpriteBatch;
import com.badlogic.gdx.graphics.Texture;
import com.badlogic.gdx.graphics.glutils.ShapeRenderer;
import com.badlogic.gdx.math.Circle;
import com.badlogic.gdx.math.MathUtils;
import com.badlogic.gdx.math.Rectangle;
import com.badlogic.gdx.math.Vector2;
import com.badlogic.gdx.utils.ScreenUtils;
import ru.orki.game.BetaAssets;
import ru.orki.game.MainGame;
import ru.orki.game.entities.Bullet;
import ru.orki.game.entities.Enemy;
import ru.orki.game.systems.GameRun;

public class GameScreen extends ScreenAdapter {
    private static final Color HEADLIGHT = new Color(1f, 0.79f, 0.44f, 0.25f);
    private final MainGame game;
    private final Sprite roadStrip = new Sprite();
    private static final float BLEND_LENGTH = 180;
    private final GameRun run = new GameRun();
    private final ShapeRenderer shapes;
    private final SpriteBatch batch;
    private final RunHud hud;
    private final Preferences records;
    private final BetaAssets assets;
    private final MenuSkin skin;
    private final PlayerEffects playerEffects = new PlayerEffects();
    private final RamEffects ramEffects = new RamEffects();
    private final Rectangle primaryButton = new Rectangle(60, 321, 174, 48);
    private final Rectangle menuButton = new Rectangle(246, 321, 174, 48);
    private final Vector2 pointer = new Vector2();
    private int bestScore;
    private boolean newRecord;
    private boolean paused;
    private float animationTime;

    public GameScreen(MainGame game) {
        this.game = game;
        shapes = game.getShapeRenderer();
        batch = game.getBatch();
        assets = game.getAssets();
        skin = new MenuSkin(game);
        hud = new RunHud(game, skin);
        records = Gdx.app.getPreferences("gotham-after-dark");
        bestScore = records.getInteger("bestScore", 0);
    }

    // Читает ввод, обновляет заезд и передаёт события звуковой системе.
    @Override
    public void render(float delta) {
        boolean escape = Gdx.input.isKeyJustPressed(Input.Keys.ESCAPE);
        boolean defeated = run.getHp() == 0;
        boolean menuClick = false;
        if (paused || defeated) {
            // Координаты мыши переводим в ту же систему, в которой рисуем кнопки.
            game.getViewport().unproject(pointer.set(Gdx.input.getX(), Gdx.input.getY()));
            menuClick = Gdx.input.isButtonJustPressed(Input.Buttons.LEFT);
        }
        if ((defeated && escape) || (paused && Gdx.input.isKeyJustPressed(Input.Keys.M))
                || (menuClick && menuButton.contains(pointer))) {
            game.setScreen(new MainMenuScreen(game));
            return;
        }
        boolean primaryClicked = menuClick && primaryButton.contains(pointer);
        if (defeated && (Gdx.input.isKeyJustPressed(Input.Keys.ENTER) || primaryClicked)) {
            game.setScreen(new GameScreen(game));
            return;
        }
        if (escape || primaryClicked) {
            paused = !paused;
            if (paused) game.getViewport().unproject(pointer.set(Gdx.input.getX(), Gdx.input.getY()));
        }
        if (!paused && run.getHp() > 0) {
            float step = Math.min(delta, 0.05f);
            int steer = 0;
            if (Gdx.input.isKeyPressed(Input.Keys.A)) steer--;
            if (Gdx.input.isKeyPressed(Input.Keys.D)) steer++;
            boolean wasRamming = run.isRamming();
            float oldX = run.player.x;
            float oldY = run.player.y;
            run.update(step, steer, Gdx.input.isKeyPressed(Input.Keys.SPACE),
                    Gdx.input.isKeyJustPressed(Input.Keys.Q), Gdx.input.isKeyJustPressed(Input.Keys.E));
            boolean ramming = run.isRamming();
            playerEffects.update(step, run, oldX);
            ramEffects.update(step, ramming && !wasRamming, ramming, run.player, oldX, oldY);
            animationTime += step;
            for (GameRun.Cue cue : run.soundCues) assets.play(cue);
            run.soundCues.clear();
            if (run.getHp() == 0 && run.getScore() > bestScore) {
                bestScore = run.getScore();
                newRecord = true;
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

    // Смещает плитку дороги и рисует анимированные объекты заезда.
    private void drawRoadAndTraffic() {
        int frame = (int) (animationTime * 10) % 2;
        batch.begin();
        drawDistrict();
        batch.end();
        drawHeadlights();
        batch.begin();
        Circle pit = run.getPothole();
        if (pit != null) assets.drawPothole(batch, pit);
        playerEffects.drawTrail(batch, assets, run);
        for (Enemy enemy : run.enemies) {
            if (enemy.isDisabled()) batch.setColor(0.48f, 0.78f, 1, 1);
            assets.drawEnemy(batch, enemy, animationTime);
            batch.setColor(Color.WHITE);
            if (enemy.isFlashing()) {
                // Второй проход подсвечивает только непрозрачные части спрайта.
                batch.setBlendFunction(GL20.GL_SRC_ALPHA, GL20.GL_ONE);
                assets.drawEnemy(batch, enemy, animationTime);
                batch.setBlendFunction(GL20.GL_SRC_ALPHA, GL20.GL_ONE_MINUS_SRC_ALPHA);
            }
        }
        for (Bullet bullet : run.bullets) {
            if (bullet.type != Bullet.Type.ICE_BEAM) assets.drawProjectile(batch, bullet, frame);
        }
        if (run.isFrozen()) batch.setColor(0.6f, 0.85f, 1, 1);
        else if (run.getDamageTimer() > 0 && frame == 0) batch.setColor(1, 0.46f, 0.55f, 0.62f);
        playerEffects.drawBody(batch, assets, run);
        batch.end();
    }

    // После победы граница районов проезжает по экрану с той же скоростью, что и разметка.
    private void drawDistrict() {
        int wins = run.getBossesDefeated();
        Texture[] roads = assets.roads;
        Texture current = roads[wins % roads.length];
        float edge = GameRun.ROAD_TOP - run.getDistrictDistance();
        if (wins == 0 || edge + BLEND_LENGTH <= 0) {
            drawStrip(current, 0, GameRun.HEIGHT, 1, 1);
            return;
        }
        drawStrip(roads[(wins - 1) % roads.length], 0, GameRun.HEIGHT, 1, 1);
        // Не рисуем переход за краями игровой области при изменении размера окна.
        float bottom = Math.max(0, edge);
        float top = Math.min(GameRun.HEIGHT, edge + BLEND_LENGTH);
        drawStrip(current, bottom, top, (bottom - edge) / BLEND_LENGTH, (top - edge) / BLEND_LENGTH);
        if (edge + BLEND_LENGTH < GameRun.HEIGHT) {
            drawStrip(current, edge + BLEND_LENGTH, GameRun.HEIGHT, 1, 1);
        }
    }

    // Одинаковая мировая координата текстуры на стыках сохраняет непрерывную прокрутку.
    private void drawStrip(Texture tile, float bottom, float top, float lowerAlpha, float upperAlpha) {
        float offset = run.getDistance() % tile.getHeight();
        roadStrip.setTexture(tile);
        roadStrip.setRegion(0f, 1 - (offset + top) / tile.getHeight(),
                1f, 1 - (offset + bottom) / tile.getHeight());
        roadStrip.setBounds(0, bottom, GameRun.WIDTH, top - bottom);
        float[] vertices = roadStrip.getVertices();
        vertices[SpriteBatch.C1] = vertices[SpriteBatch.C4] = Color.toFloatBits(1f, 1f, 1f, lowerAlpha);
        vertices[SpriteBatch.C2] = vertices[SpriteBatch.C3] = Color.toFloatBits(1f, 1f, 1f, upperAlpha);
        roadStrip.draw(batch);
    }

    private void drawHeadlights() {
        Rectangle player = run.player;
        Gdx.gl.glEnable(GL20.GL_BLEND);
        Gdx.gl.glBlendFunc(GL20.GL_SRC_ALPHA, GL20.GL_ONE_MINUS_SRC_ALPHA);
        shapes.begin(ShapeRenderer.ShapeType.Filled);
        for (int lamp = 0; lamp < 2; lamp++) {
            float dx = lamp == 0 ? -8 : 8;
            shapes.triangle(playerEffects.x(player, dx, 20), playerEffects.y(player, dx, 20),
                    playerEffects.x(player, dx - 27, 168), playerEffects.y(player, dx - 27, 168),
                    playerEffects.x(player, dx + 27, 168), playerEffects.y(player, dx + 27, 168),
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
        for (GameRun.Burst burst : run.bursts) drawBurst(burst);
        if (run.getDamageTimer() > 0) drawDamageGlow();
        ramEffects.draw(shapes, run.player, run.isRamming());
        if (run.getEmpWave() > 0) drawEmpWave();
        hud.drawPanels(run);
        if (paused || run.getHp() == 0) {
            drawOverlay();
        }
        shapes.end();
        Gdx.gl.glDisable(GL20.GL_BLEND);
    }

    // Вспышка, расширяющееся кольцо и искры не участвуют в столкновениях.
    private void drawBurst(GameRun.Burst burst) {
        float t = burst.age / GameRun.Burst.LIFETIME;
        float radius = burst.radius * (0.32f + t);
        shapes.setColor(1, 0.30f, 0.04f, 0.32f * (1 - t));
        shapes.circle(burst.x, burst.y, radius, 24);
        shapes.setColor(1, 0.85f, 0.45f, 1 - t);
        shapes.circle(burst.x, burst.y, burst.radius * 0.33f * (1 - t), 18);
        for (int i = 0; i < 16; i++) {
            float a = i * 22.5f;
            float dx = MathUtils.cosDeg(a), dy = MathUtils.sinDeg(a);
            float x = burst.x + dx * radius, y = burst.y + dy * radius;
            shapes.setColor(1, 0.55f, 0.13f, 1 - t);
            shapes.rectLine(x, y, burst.x + MathUtils.cosDeg(a + 22.5f) * radius,
                    burst.y + MathUtils.sinDeg(a + 22.5f) * radius, 2);
            float spark = radius * (1.1f + (i * 7 % 5) * 0.16f);
            float length = (1 - t) * (4 + i % 4 * 3);
            shapes.setColor(1, 0.83f, 0.42f, 1 - t);
            shapes.rectLine(burst.x + dx * spark, burst.y + dy * spark,
                    burst.x + dx * (spark + length), burst.y + dy * (spark + length), 1.6f);
        }
    }

    // Контур остаётся видимым даже при голубой окраске от луча Фриза.
    private void drawDamageGlow() {
        Rectangle car = run.player;
        float alpha = Math.min(1, run.getDamageTimer() * 2);
        for (int side = -1; side <= 1; side += 2) {
            float x = car.x + car.width / 2 + side * (car.width / 2 + 4);
            for (int end = -1; end <= 1; end += 2) {
                float y = car.y + car.height / 2 + end * (car.height / 2 + 4);
                shapes.setColor(1, 0.10f, 0.12f, 0.22f * alpha);
                shapes.rectLine(x, y, x, y - end * 17, 8);
                shapes.setColor(1, 0.25f, 0.25f, alpha);
                shapes.rectLine(x, y, x, y - end * 17, 2);
                shapes.rectLine(x, y, x - side * 10, y, 2);
            }
        }
    }

    private void drawOverlay() {
        Color accent = paused ? MenuSkin.GOLD : MenuSkin.DANGER;
        shapes.setColor(0.016f, 0.028f, 0.05f, 0.73f);
        shapes.rect(0, 53, GameRun.WIDTH, GameRun.ROAD_TOP - 53);
        shapes.setColor(0, 0, 0, 0.46f);
        shapes.rect(44, 293, 398, 252);
        shapes.setColor(MenuSkin.PANEL);
        shapes.rect(41, 301, 398, 252);
        shapes.setColor(MenuSkin.INK);
        shapes.rect(42, 302, 396, 250);
        shapes.setColor(accent);
        shapes.rect(41, 550, 398, 3);
        shapes.setColor(accent.r, accent.g, accent.b, 0.07f);
        shapes.rect(42, 483, 396, 67);
        shapes.setColor(MenuSkin.PANEL);
        shapes.rect(60, 388, 174, 79);
        shapes.rect(246, 388, 174, 79);
        skin.drawButton(primaryButton, primaryButton.contains(pointer), true);
        skin.drawButton(menuButton, menuButton.contains(pointer), false);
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

    private void drawText() {
        skin.updatePixelGrid();
        batch.begin();
        hud.drawText(run);
        if (paused || run.getHp() == 0) drawOverlayText();
        batch.end();
    }

    private void drawOverlayText() {
        skin.label(paused ? "RUN PAUSED" : "GAME OVER", 60, 531, 53, MenuSkin.PAPER);
        skin.label(paused ? "CURRENT SCORE" : "FINAL SCORE", 74, 453, 17, MenuSkin.MUTED);
        skin.label(Integer.toString(run.getScore()), 74, 427, 34, MenuSkin.PAPER);
        if (paused) {
            skin.label("ARMOR", 260, 453, 17, MenuSkin.MUTED);
            skin.label(run.getHp() + " / " + GameRun.MAX_HP, 260, 427, 34, MenuSkin.PAPER);
        } else {
            skin.label(newRecord ? "NEW BEST SCORE" : "BEST SCORE", 260, 453, 17,
                    newRecord ? MenuSkin.GOLD : MenuSkin.MUTED);
            skin.label(Integer.toString(bestScore), 260, 427, 34, MenuSkin.PAPER);
        }
        skin.buttonText(primaryButton, paused ? "RESUME" : "RETRY", paused ? "ESC" : "ENTER", true);
        skin.buttonText(menuButton, "MAIN MENU", paused ? "M" : "ESC", false);
    }
}
