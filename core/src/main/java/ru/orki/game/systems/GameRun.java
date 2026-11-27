package ru.orki.game.systems;

import com.badlogic.gdx.math.Circle;
import com.badlogic.gdx.math.Intersector;
import com.badlogic.gdx.math.MathUtils;
import com.badlogic.gdx.math.Rectangle;
import com.badlogic.gdx.utils.Array;
import ru.orki.game.entities.Bullet;
import ru.orki.game.entities.Enemy;
import ru.orki.game.entities.Enemy.Type;

/** Состояние одного заезда. Координаты и скорости заданы в игровых пикселях и пикселях в секунду. */
public class GameRun {
    public static final int WIDTH = 480, HEIGHT = 800;
    public static final int ROAD_LEFT = 60, ROAD_RIGHT = 420;
    public static final int MAX_HP = 5;
    public static final int MAX_ENEMIES = 5;
    public static final float PLAYER_SHOT_INTERVAL = 0.32f;
    public static final int BOSS_INTERVAL = 2000;
    public static final int ROAD_SPEED = 180;

    public final Rectangle player = new Rectangle(WIDTH / 2f - 16, 80, 32, 48);
    public final Array<Enemy> enemies = new Array<>();
    public final Array<Bullet> bullets = new Array<>();
    private Circle pothole;
    private float potholeTimer = 2.5f;

    private int hp = MAX_HP;
    private int killPoints;
    private float distance;
    private float shotTimer;
    private float damageTimer;
    private float spawnTimer = 0.5f;
    private Enemy boss;
    private int bossesDefeated;
    private int nextBossScore = BOSS_INTERVAL;

    public void update(float delta, int moveX, boolean shooting) {
        if (hp == 0) return;
        distance += ROAD_SPEED * delta;
        damageTimer = Math.max(0, damageTimer - delta);
        updatePlayer(delta, moveX, shooting);
        updateSpawning(delta);
        // После каждого фургона рядовые враги ускоряются на 20% от начальной скорости.
        float strength = 1f + 0.2f * bossesDefeated;
        for (int i = enemies.size - 1; i >= 0; i--) {
            Enemy enemy = enemies.get(i);
            enemy.update(delta, strength, player, bullets, ROAD_LEFT, ROAD_RIGHT, HEIGHT);
            if (enemy.bounds.y + enemy.bounds.height < 0) enemies.removeIndex(i);
        }
        updateBullets(delta);
        for (Enemy enemy : enemies) {
            if (player.overlaps(enemy.bounds)) damagePlayer();
        }
        updatePothole(delta);
    }

    private void updatePlayer(float delta, int moveX, boolean shooting) {
        player.x = MathUtils.clamp(player.x + moveX * 300 * delta, ROAD_LEFT, ROAD_RIGHT - player.width);

        shotTimer -= delta;
        if (shooting && shotTimer <= 0) {
            bullets.add(new Bullet(Bullet.Type.PLAYER_SHOT, player.x + player.width / 2, player.y + player.height, 8, 8, 0, 550));
            shotTimer = PLAYER_SHOT_INTERVAL;
        }
    }

    private void updatePothole(float delta) {
        if (pothole == null) {
            potholeTimer -= delta;
            if (potholeTimer <= 0) {
                int radius = 24;
                int x = MathUtils.random(ROAD_LEFT + radius, ROAD_RIGHT - radius);
                pothole = new Circle(x, HEIGHT + radius, radius);
            }
            return;
        }
        pothole.y -= ROAD_SPEED * delta;
        if (Intersector.overlaps(pothole, player)) damagePlayer();
        if (pothole.y + pothole.radius < 0) {
            pothole = null;
            potholeTimer = MathUtils.random(1.5f, 3f);
        }
    }

    private void updateSpawning(float delta) {
        if (boss != null) return;
        if (getScore() >= nextBossScore) {
            // При полной дороге фургон занимает место последнего прибывшего врага.
            if (enemies.size == MAX_ENEMIES) enemies.pop();
            boss = new Enemy(Type.BOSS_VAN, (WIDTH - Type.BOSS_VAN.width) / 2f, HEIGHT);
            enemies.add(boss);
            return;
        }

        spawnTimer -= delta;
        if (spawnTimer > 0 || enemies.size >= MAX_ENEMIES) return;
        spawnTimer = MathUtils.random(1.1f, 1.9f);
        Type type = MathUtils.randomBoolean(0.65f) ? Type.MOTORCYCLE : Type.PICKUP;
        int x = MathUtils.random(ROAD_LEFT, ROAD_RIGHT - type.width);
        // Проверяем свободный въезд сверху. Дальше машины выбирают цели независимо.
        for (Enemy enemy : enemies) {
            if (enemy.bounds.y + enemy.bounds.height > HEIGHT - 8
                    && x < enemy.bounds.x + enemy.bounds.width + 8 && x + type.width + 8 > enemy.bounds.x) return;
        }
        enemies.add(new Enemy(type, x, HEIGHT));
    }

    private void updateBullets(float delta) {
        for (Bullet bullet : bullets) bullet.move(delta);

        // Проверяем выстрелы игрока до урона машине: разбитая бочка уже безопасна.
        for (int i = bullets.size - 1; i >= 0; i--) {
            Bullet bullet = bullets.get(i);
            if (bullet.type == Bullet.Type.PLAYER_SHOT && (hitBarrel(bullet.bounds) || hitEnemy(bullet.bounds))) {
                bullets.removeIndex(i);
            }
        }
        for (int i = bullets.size - 1; i >= 0; i--) {
            Bullet bullet = bullets.get(i);
            Rectangle b = bullet.bounds;
            boolean broken = bullet.type == Bullet.Type.BARREL && bullet.getBarrelHp() == 0;
            if (broken || b.y > HEIGHT || b.y + b.height < 0 || b.x + b.width < ROAD_LEFT || b.x > ROAD_RIGHT) {
                bullets.removeIndex(i);
            } else if (bullet.type != Bullet.Type.PLAYER_SHOT && b.overlaps(player)) {
                damagePlayer();
                bullets.removeIndex(i);
            }
            if (hp == 0) return;
        }
    }

    private boolean hitBarrel(Rectangle shot) {
        for (Bullet bullet : bullets) {
            if (bullet.type == Bullet.Type.BARREL && bullet.getBarrelHp() > 0 && shot.overlaps(bullet.bounds)) {
                bullet.damageBarrel();
                return true;
            }
        }
        return false;
    }

    private boolean hitEnemy(Rectangle bullet) {
        for (int i = 0; i < enemies.size; i++) {
            Enemy enemy = enemies.get(i);
            if (bullet.overlaps(enemy.bounds)) {
                if (enemy.takeHit()) {
                    enemies.removeIndex(i);
                    killPoints += enemy.type.points;
                    if (enemy == boss) {
                        bossesDefeated++;
                        boss = null;
                        nextBossScore = getScore() + BOSS_INTERVAL;
                    }
                }
                return true;
            }
        }
        return false;
    }

    private void damagePlayer() {
        if (damageTimer > 0 || hp == 0) return;
        hp--;
        damageTimer = 0.8f;
    }

    public int getScore() {
        return (int) (distance / 18) + killPoints;
    }

    public int getHp() { return hp; }
    public float getDamageTimer() { return damageTimer; }
    public float getDistance() { return distance; }
    public Circle getPothole() { return pothole; }
    public int getNextBossScore() { return nextBossScore; }
    public Enemy getBoss() { return boss; }
}
