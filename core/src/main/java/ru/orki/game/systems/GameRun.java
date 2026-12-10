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
    public enum Cue { SHOT, HIT, DESTROY, EMP, RAM, BOSS, DEFEAT }

    private static final Type[] BOSSES = {Type.BOSS_VAN, Type.BOSS_ARMORED, Type.BOSS_ROLLER};
    public static final float EMP_COOLDOWN = 14f, RAM_COOLDOWN = 9f;
    private static final float RAM_OUTBOUND = 0.43f, RAM_RETURN = 0.8f;
    private static final float RAM_DURATION = RAM_OUTBOUND + RAM_RETURN;
    public static final float EMP_WAVE_DURATION = 0.65f;
    private static final float PLAYER_START_Y = 80;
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
    public final Array<Cue> soundCues = new Array<>();
    private final Array<Enemy> ramHits = new Array<>();
    private float empCooldown, ramCooldown, ramTime, freezeTime, empWave;
    private float empX, empY;
    private float healTime;
    private int healedHp;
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
        update(delta, moveX, shooting, false, false);
    }

    // Активирует способности, затем обновляет движение и попадания за кадр.
    public void update(float delta, int moveX, boolean shooting, boolean empPressed, boolean ramPressed) {
        if (hp == 0) return;
        distance += ROAD_SPEED * delta;
        damageTimer = Math.max(0, damageTimer - delta);
        healTime = Math.max(0, healTime - delta);
        updateAbilities(delta, empPressed, ramPressed);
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
        for (int i = enemies.size - 1; i >= 0; i--) {
            Enemy enemy = enemies.get(i);
            if (!player.overlaps(enemy.bounds)) continue;
            if (isRamming()) {
                if (!ramHits.contains(enemy, true)) {
                    ramHits.add(enemy);
                    if (enemy.takeDamage(12)) destroyEnemy(i);
                }
            } else {
                damagePlayer();
            }
        }
        updatePothole(delta);
    }

    private void updatePlayer(float delta, int moveX, boolean shooting) {
        float speed = !isRamming() && freezeTime > 0 ? 105 : 300;
        player.x = MathUtils.clamp(player.x + moveX * speed * delta, ROAD_LEFT, ROAD_RIGHT - player.width);

        shotTimer -= delta;
        if (shooting && shotTimer <= 0) {
            bullets.add(new Bullet(Bullet.Type.PLAYER_SHOT, player.x + player.width / 2, player.y + player.height, 8, 8, 0, 550));
            shotTimer = PLAYER_SHOT_INTERVAL;
            soundCues.add(Cue.SHOT);
        }
    }

    // ЭМИ останавливает врагов и гасит выстрелы, таран временно защищает машину.
    private void updateAbilities(float delta, boolean empPressed, boolean ramPressed) {
        empCooldown = Math.max(0, empCooldown - delta);
        ramCooldown = Math.max(0, ramCooldown - delta);
        freezeTime = Math.max(0, freezeTime - delta);
        empWave = Math.max(0, empWave - delta);
        if (empPressed && empCooldown == 0) {
            empCooldown = EMP_COOLDOWN;
            empWave = EMP_WAVE_DURATION;
            empX = player.x + player.width / 2;
            empY = player.y + player.height / 2;
            for (Enemy enemy : enemies) enemy.disableByEmp();
            for (int i = bullets.size - 1; i >= 0; i--) {
                Bullet.Type type = bullets.get(i).type;
                if (type != Bullet.Type.PLAYER_SHOT && type != Bullet.Type.SPIKES) bullets.removeIndex(i);
            }
            soundCues.add(Cue.EMP);
        }
        if (ramPressed && ramCooldown == 0) {
            ramCooldown = RAM_COOLDOWN;
            ramTime = RAM_DURATION;
            ramHits.clear();
            soundCues.add(Cue.RAM);
        }
        if (isRamming()) {
            ramTime = Math.max(0, ramTime - delta);
            float elapsed = RAM_DURATION - ramTime;
            float reach = elapsed <= RAM_OUTBOUND ? elapsed / RAM_OUTBOUND : ramTime / RAM_RETURN;
            player.y = PLAYER_START_Y + 530 * reach;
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
            Type bossType = BOSSES[bossesDefeated % BOSSES.length];
            boss = new Enemy(bossType, (WIDTH - bossType.width) / 2f, HEIGHT);
            enemies.add(boss);
            soundCues.add(Cue.BOSS);
            return;
        }

        spawnTimer -= delta;
        // Оставляем место для босса, чтобы его появление не убирало живого врага.
        if (spawnTimer > 0 || enemies.size >= MAX_ENEMIES - 1) return;
        spawnTimer = MathUtils.random(1.1f, 1.9f);
        Type type = chooseRoadEnemy();
        int x = MathUtils.random(ROAD_LEFT, ROAD_RIGHT - type.width);
        // Проверяем свободный въезд сверху. Дальше машины выбирают цели независимо.
        for (Enemy enemy : enemies) {
            if (enemy.bounds.y + enemy.bounds.height > HEIGHT - 8
                    && x < enemy.bounds.x + enemy.bounds.width + 8 && x + type.width + 8 > enemy.bounds.x) return;
        }
        enemies.add(new Enemy(type, x, HEIGHT));
    }

    // Тяжёлые машины появляются после побед и занимают не больше одного места каждого типа.
    private Type chooseRoadEnemy() {
        int roll = MathUtils.random(99);
        if (bossesDefeated >= 2 && roll < 8 && countEnemies(Type.SMUGGLER) == 0) return Type.SMUGGLER;
        if (bossesDefeated >= 1 && roll >= 8 && roll < 22 && countEnemies(Type.ARMORED_VAN) == 0) {
            return Type.ARMORED_VAN;
        }
        return roll < 62 && countEnemies(Type.MOTORCYCLE) < 2 ? Type.MOTORCYCLE : Type.PICKUP;
    }

    private int countEnemies(Type type) {
        int count = 0;
        for (Enemy enemy : enemies) if (enemy.type == type) count++;
        return count;
    }
    private void updateBullets(float delta) {
        for (Bullet bullet : bullets) {
            bullet.steerRocket(delta, player);
            bullet.move(delta);
        }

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
            if (bullet.type == Bullet.Type.ICE_BEAM) {
                if (bullet.getAge() >= Enemy.ICE_BEAM_DURATION) bullets.removeIndex(i);
                else if (bullet.getAge() >= 0.85f && b.overlaps(player) && !isRamming()) freezeTime = 1.8f;
                continue;
            }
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
                if (enemy.takeHit()) destroyEnemy(i);
                return true;
            }
        }
        return false;
    }

    // Любой способ уничтожения даёт одинаковую награду и продвигает цикл боссов.
    private void destroyEnemy(int index) {
        Enemy enemy = enemies.removeIndex(index);
        killPoints += enemy.type.points;
        soundCues.add(Cue.DESTROY);
        if (enemy == boss) {
            bossesDefeated++;
            boss = null;
            nextBossScore = getScore() + BOSS_INTERVAL;
            healedHp = hp == 0 ? 0 : Math.min(2, MAX_HP - hp);
            hp += healedHp;
            healTime = healedHp > 0 ? 1.4f : 0;
        }
    }

    private void damagePlayer() {
        if (damageTimer > 0 || hp == 0 || isRamming()) return;
        hp--;
        damageTimer = 0.8f;
        soundCues.add(hp == 0 ? Cue.DEFEAT : Cue.HIT);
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
    public boolean isRamming() { return ramTime > 0; }
    public float getEmpCooldown() { return empCooldown; }
    public float getRamCooldown() { return ramCooldown; }
    public float getEmpWave() { return empWave; }
    public float getEmpX() { return empX; }
    public float getEmpY() { return empY; }
    public int getHealedHp() { return healTime > 0 ? healedHp : 0; }
    public boolean isFrozen() { return freezeTime > 0; }
}
