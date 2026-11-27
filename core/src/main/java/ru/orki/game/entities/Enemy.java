package ru.orki.game.entities;

import com.badlogic.gdx.math.MathUtils;
import com.badlogic.gdx.math.Rectangle;
import com.badlogic.gdx.math.Vector2;
import com.badlogic.gdx.utils.Array;

public class Enemy {
    public enum Type {
        MOTORCYCLE(18, 38, 1, 25),
        PICKUP(36, 52, 3, 60),
        BOSS_VAN(68, 86, 50, 200);

        public final int width, height, maxHp, points;

        Type(int width, int height, int maxHp, int points) {
            this.width = width;
            this.height = height;
            this.maxHp = maxHp;
            this.points = points;
        }
    }

    public final Type type;
    public final Rectangle bounds;
    private int hp;
    private float shotTimer = 0.6f;
    private float age;
    private int horizontalDirection = 1;
    private final Vector2 target;
    private final Vector2 start = new Vector2();
    private float maneuverTime;
    private float maneuverDuration;
    private float barrelTimer;

    public Enemy(Type type, float x, float y) {
        this.type = type;
        bounds = new Rectangle(x, y, type.width, type.height);
        target = new Vector2(x, y);
        hp = type.maxHp;
    }

    public int getHp() {
        return hp;
    }

    public boolean takeHit() {
        hp--;
        return hp == 0;
    }

    public void update(float delta, float strength, Rectangle player, Array<Bullet> bullets,
                       float roadLeft, float roadRight, float screenHeight) {
        age += delta;
        switch (type) {
            case MOTORCYCLE -> patrol(delta, strength, roadLeft, roadRight, 430, 630);
            case PICKUP -> {
                // Пикап маневрирует несколько секунд, затем проезжает мимо игрока.
                patrol(delta, strength, roadLeft, roadRight, 470, 600);
                if (age > 6) {
                    // Плавно набираем продольную скорость при выходе из боя.
                    float exitTime = age - 6;
                    float offset = exitTime < 2 ? 45 * exitTime * exitTime : 180 * (exitTime - 1);
                    bounds.y -= offset * strength;
                }
            }
            case BOSS_VAN -> {
                bounds.y = Math.max(610, bounds.y - 110 * delta);
                bounds.x += horizontalDirection * 90 * delta;
                if (bounds.x <= roadLeft || bounds.x + bounds.width >= roadRight) {
                    bounds.x = Math.max(roadLeft, Math.min(bounds.x, roadRight - bounds.width));
                    horizontalDirection = -horizontalDirection;
                }
            }
        }
        boolean onRoad = bounds.y + bounds.height <= screenHeight && bounds.y > 0;
        if (type != Type.BOSS_VAN || onRoad) shotTimer -= delta;
        if (onRoad) {
            if (type == Type.BOSS_VAN) {
                barrelTimer -= delta;
                if (barrelTimer <= 0) {
                    bullets.add(new Bullet(Bullet.Type.BARREL, bounds.x + bounds.width / 2, bounds.y, 22, 34, 0, -265));
                    barrelTimer += 2.2f;
                }
            }
            if (shotTimer <= 0) fire(player, bullets, strength);
        }
    }

    private void patrol(float delta, float strength, float roadLeft, float roadRight, float minY, float maxY) {
        if (maneuverTime >= maneuverDuration) {
            start.set(target);
            float sideStep = type == Type.MOTORCYCLE ? 78 : 54;
            float nextX = MathUtils.random(Math.max(roadLeft, start.x - sideStep),
                    Math.min(roadRight - bounds.width, start.x + sideStep));
            target.set(nextX, MathUtils.random(minY, maxY));
            maneuverTime = 0;
            maneuverDuration = MathUtils.random(3.2f, 4.4f) / Math.min(strength, 1.25f);
        }
        maneuverTime = Math.min(maneuverTime + delta, maneuverDuration);
        float t = maneuverTime / maneuverDuration;
        // У этой кривой нулевая скорость в начале и в конце перестроения.
        float progress = t * t * (3 - 2 * t);
        bounds.setPosition(MathUtils.lerp(start.x, target.x, progress), MathUtils.lerp(start.y, target.y, progress));
    }

    private void fireAimed(float x, float y, Rectangle player, Array<Bullet> bullets) {
        Vector2 aim = new Vector2(player.x + player.width / 2 - x, player.y + player.height / 2 - y);
        aim.nor().scl(235);
        bullets.add(new Bullet(Bullet.Type.ENEMY_SHOT, x, y, 9, 9, aim.x, aim.y));
    }

    private void fire(Rectangle player, Array<Bullet> bullets, float strength) {
        float x = bounds.x + bounds.width / 2;
        float y = bounds.y;
        switch (type) {
            case MOTORCYCLE -> {
                bullets.add(new Bullet(Bullet.Type.ENEMY_SHOT, x, y, 7, 7, 0, -320));
                shotTimer = 1.8f / strength;
            }
            case PICKUP -> {
                fireAimed(x, y, player, bullets);
                shotTimer = 1.35f / strength;
            }
            case BOSS_VAN -> {
                fireAimed(x, y, player, bullets);
                shotTimer = 1.1f;
            }
        }
    }
}
