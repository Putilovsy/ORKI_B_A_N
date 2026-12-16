package ru.orki.game.screens;

import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.graphics.g2d.SpriteBatch;
import com.badlogic.gdx.graphics.g2d.TextureRegion;
import com.badlogic.gdx.math.MathUtils;
import com.badlogic.gdx.math.Rectangle;
import ru.orki.game.BetaAssets;
import ru.orki.game.systems.GameRun;

import java.util.Random;

/** Визуальное состояние машины. На движение и столкновения не влияет. */
final class PlayerEffects {
    private enum Kind { WATER, SMOKE, SPARK }

    private static class Particle {
        Kind kind;
        float x, y, vx, vy, age, lifetime, size;
    }

    // Отдельный генератор не меняет последовательность появления врагов.
    private final Random random = new Random();
    private final Particle[] particles = new Particle[96];
    private int next;
    private float angle, stateTime, bounce, turn;
    private float waterTimer, smokeTimer, sparkTimer;
    private float sin, cos = 1;

    PlayerEffects() {
        for (int i = 0; i < particles.length; i++) particles[i] = new Particle();
    }

    // Сглаживаем угол по фактической скорости, включая остановку у края дороги.
    void update(float delta, GameRun run, float oldX) {
        if (delta <= 0) return;
        stateTime += delta;
        Rectangle car = run.player;
        float speed = (car.x - oldX) / delta;
        float target = -11 * MathUtils.clamp(speed / 300, -1, 1);
        angle = MathUtils.lerp(angle, target, 1 - (float) Math.exp(-13 * delta));
        turn = Math.abs(angle) / 11;
        sin = MathUtils.sinDeg(angle);
        cos = MathUtils.cosDeg(angle);
        bounce = MathUtils.sin(stateTime * 15) * 0.55f;

        for (Particle p : particles) {
            if (p.age >= p.lifetime) continue;
            p.age += delta;
            p.x += p.vx * delta;
            p.y += p.vy * delta;
        }
        // Капли разлетаются наружу и остаются на трассе после поворота.
        waterTimer -= delta;
        while (waterTimer <= 0) {
            waterTimer += 0.041f - 0.023f * turn;
            for (int side = -1; side <= 1; side += 2) {
                emit(Kind.WATER, car, side * 13, -17, side * (28 + turn * 38 + random.nextFloat() * 45),
                        -95 - random.nextFloat() * 95, 0.12f + random.nextFloat() * 0.1f, 5 + turn * 3);
            }
        }
        int hp = run.getHp();
        boolean critical = hp <= 1;
        smokeTimer -= delta;
        if (hp <= 2 && smokeTimer <= 0) {
            smokeTimer = critical ? 0.038f : 0.09f;
            emit(Kind.SMOKE, car, critical && random.nextBoolean() ? 10 : -10, -15,
                    random.nextFloat() * 34 - 17, -86, 0.5f, critical ? 28 : 18);
        }
        sparkTimer -= delta;
        if ((hp <= 3 || run.isRamming()) && sparkTimer <= 0) {
            sparkTimer = run.isRamming() ? 0.035f : critical ? 0.07f : 0.36f;
            int side = random.nextBoolean() ? 1 : -1;
            emit(Kind.SPARK, car, side * (run.isRamming() ? 4 : 12), -19,
                    side * (35 + random.nextFloat() * 60), -145, 0.2f, 7);
        }
    }

    // Перевод координат креплений из системы машины в координаты дороги.
    float x(Rectangle car, float dx, float dy) {
        return car.x + car.width / 2 + dx * cos - dy * sin;
    }

    float y(Rectangle car, float dx, float dy) {
        return car.y + car.height / 2 + bounce + dx * sin + dy * cos;
    }

    private void emit(Kind kind, Rectangle car, float dx, float dy, float vx, float vy, float life, float size) {
        Particle p = particles[next];
        next = (next + 1) % particles.length;
        p.kind = kind;
        p.x = x(car, dx, dy);
        p.y = y(car, dx, dy);
        p.vx = vx;
        p.vy = vy;
        p.lifetime = life;
        p.age = 0;
        p.size = size;
    }

    // След и турбина рисуются под кузовом и снарядами.
    void drawTrail(SpriteBatch batch, BetaAssets assets, GameRun run) {
        for (Particle p : particles) {
            if (p.age >= p.lifetime) continue;
            float t = p.age / p.lifetime;
            if (p.kind == Kind.SMOKE) {
                batch.setColor(0.55f, 0.61f, 0.68f, 0.72f * (1 - t));
                glow(batch, assets.softSpot, p.x, p.y, p.size * (0.7f + t));
            } else {
                if (p.kind == Kind.WATER) batch.setColor(0.61f, 0.86f, 1, 0.96f * (1 - t));
                else batch.setColor(1, 0.67f, 0.19f, 1 - t);
                float w = p.kind == Kind.SPARK ? 3.5f : 2.6f;
                batch.draw(assets.softSpot, p.x - w / 2, p.y - p.size / 2, w / 2, p.size / 2,
                        w, p.size, 1, 1, MathUtils.atan2Deg(p.vx, -p.vy));
            }
        }
        Rectangle car = run.player;
        float w = run.isRamming() ? 26 : 15 + turn * 3;
        float h = run.isRamming() ? 55 : 20 + turn * 7;
        batch.setColor(Color.WHITE);
        TextureRegion frame = assets.turbine.getKeyFrame(stateTime);
        batch.draw(frame, x(car, 0, -21) - w / 2, y(car, 0, -21) - h, w / 2, h, w, h, 1, 1, angle);
    }

    void drawBody(SpriteBatch batch, BetaAssets assets, GameRun run) {
        Rectangle car = run.player;
        assets.drawPlayer(batch, car, bounce, angle);
        if (run.getHp() <= 1) {
            float pulse = 0.5f + 0.5f * MathUtils.sin(stateTime * 16);
            for (int side = -1; side <= 1; side += 2) {
                float x = x(car, side * 9, -20), y = y(car, side * 9, -20);
                batch.setColor(1, 0.05f, 0.02f, pulse);
                glow(batch, assets.softSpot, x, y, 15);
                batch.setColor(1, 0.45f, 0.19f, pulse);
                glow(batch, assets.softSpot, x, y, 5);
            }
        }
        batch.setColor(Color.WHITE);
    }

    private void glow(SpriteBatch batch, TextureRegion spot, float x, float y, float size) {
        batch.draw(spot, x - size / 2, y - size / 2, size, size);
    }
}
