package ru.orki.game.screens;

import com.badlogic.gdx.graphics.glutils.ShapeRenderer;
import com.badlogic.gdx.math.MathUtils;
import com.badlogic.gdx.math.Rectangle;

/** Эффекты тарана в координатах трассы. След повторяет реальный путь игрока. */
final class RamEffects {
    private static final int TRAIL_POINTS = 16;
    private static final float TRAIL_LIFE = 0.28f;
    private static final float FLASH_LIFE = 0.28f;

    private final float[] trailX = new float[TRAIL_POINTS];
    private final float[] trailY = new float[TRAIL_POINTS];
    private final float[] sampleTime = new float[TRAIL_POINTS];
    private int next;
    private int count;
    private float clock;
    private float nextSample;
    private float launchTime = -1;
    private float launchX, launchY;

    void update(float delta, boolean started, boolean ramming, Rectangle car, float oldX, float oldY) {
        clock += delta;
        if (started) {
            launchTime = clock;
            launchX = oldX + car.width / 2;
            launchY = oldY + car.height / 2;
            next = 0;
            count = 0;
            addPoint(launchX, launchY);
            nextSample = clock;
        }
        if (ramming && clock >= nextSample) {
            addPoint(car.x + car.width / 2, car.y + car.height / 2);
            nextSample = clock + 0.015f;
        }
    }

    private void addPoint(float x, float y) {
        trailX[next] = x;
        trailY[next] = y;
        sampleTime[next] = clock;
        next = (next + 1) % TRAIL_POINTS;
        count = Math.min(count + 1, TRAIL_POINTS);
    }

    void draw(ShapeRenderer shapes, Rectangle car, boolean ramming) {
        drawTrail(shapes);
        if (launchTime >= 0 && clock - launchTime < FLASH_LIFE) drawLaunch(shapes);
        if (ramming) drawShield(shapes, car);
    }

    private void drawTrail(ShapeRenderer shapes) {
        for (int i = 1; i < count; i++) {
            int from = (next - count + i - 1 + TRAIL_POINTS) % TRAIL_POINTS;
            int to = (from + 1) % TRAIL_POINTS;
            float age = clock - sampleTime[from];
            if (age >= TRAIL_LIFE) continue;
            float intensity = 1 - age / TRAIL_LIFE;
            if (Math.abs(trailX[to] - trailX[from]) + Math.abs(trailY[to] - trailY[from]) < 0.2f) continue;
            for (int sign = -1; sign <= 1; sign += 2) {
                float offset = 11 * sign;
                float x1 = trailX[from] + offset;
                float x2 = trailX[to] + offset;
                float y1 = trailY[from];
                float y2 = trailY[to];
                shapes.setColor(0.06f, 0.59f, 1, intensity * 0.27f);
                shapes.rectLine(x1, y1, x2, y2, 15 * intensity);
                shapes.setColor(0.7f, 0.97f, 1, intensity * 0.88f);
                shapes.rectLine(x1, y1, x2, y2, 1 + 3 * intensity);
                if (from % 3 == 0) {
                    float sparkX = x1 + sign * (9 + age * 165);
                    float sparkY = y1 + MathUtils.sin(from * 13f) * age * 110;
                    shapes.setColor(1f, 0.66f, 0.23f, intensity);
                    shapes.rectLine(sparkX, sparkY, sparkX + sign * 5, sparkY - 7, 1 + intensity);
                }
            }
        }
    }

    private void drawLaunch(ShapeRenderer shapes) {
        float progress = (clock - launchTime) / FLASH_LIFE;
        float radius = 20 + 105 * progress;
        float fade = 1 - progress;
        for (int i = 0; i < 36; i++) {
            float a = i * 10f;
            float b = a + 8;
            float x1 = launchX + radius * MathUtils.cosDeg(a);
            float y1 = launchY + radius * MathUtils.sinDeg(a) * 0.68f;
            float x2 = launchX + radius * MathUtils.cosDeg(b);
            float y2 = launchY + radius * MathUtils.sinDeg(b) * 0.68f;
            shapes.setColor(0.17f, 0.63f, 1, fade * 0.23f);
            shapes.rectLine(x1, y1, x2, y2, 8 * fade);
            shapes.setColor(0.8f, 0.98f, 1, fade * 0.91f);
            shapes.rectLine(x1, y1, x2, y2, 2 * fade);
        }
    }

    private void drawShield(ShapeRenderer shapes, Rectangle car) {
        float x = car.x + car.width / 2;
        float y = car.y + car.height / 2;
        float width = car.width / 2 + 9;
        float height = car.height / 2 + 14;
        for (int side = -1; side <= 1; side += 2) {
            float outer = x + width * side;
            float inner = x + width * 0.58f * side;
            shieldEdge(shapes, inner, y + height, outer, y + height * 0.48f);
            shieldEdge(shapes, outer, y + height * 0.48f, outer, y - height * 0.54f);
            shieldEdge(shapes, outer, y - height * 0.54f, inner, y - height);
        }
        shieldEdge(shapes, x - width * 0.58f, y + height, x + width * 0.58f, y + height);

        float sweep = (clock * 8) % 1;
        float yPulse = y + height * (1 - 2 * sweep);
        shapes.setColor(0.34f, 0.81f, 1, 0.26f * MathUtils.sinDeg(180 * sweep));
        shapes.rect(x - width + 3, yPulse, 2 * width - 6, 3);
    }

    private void shieldEdge(ShapeRenderer shapes, float x1, float y1, float x2, float y2) {
        shapes.setColor(0.08f, 0.59f, 1, 0.27f);
        shapes.rectLine(x1, y1, x2, y2, 8);
        shapes.setColor(0.68f, 0.95f, 1, 0.88f);
        shapes.rectLine(x1, y1, x2, y2, 2);
    }
}
