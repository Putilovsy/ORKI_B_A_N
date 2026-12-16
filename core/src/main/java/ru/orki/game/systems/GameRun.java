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
    private static final int FREEZE_TRUCK_LIMIT = 2;
    public static final float EMP_COOLDOWN = 14f, RAM_COOLDOWN = 9f;
    private static final float RAM_LEG_DURATION = 0.65f;
    private static final float RAM_DURATION = 2 * RAM_LEG_DURATION;
    public static final float EMP_WAVE_DURATION = 0.65f;
    private static final float PLAYER_START_Y = 80;
    public static final int WIDTH = 480, HEIGHT = 800;
    public static final int ROAD_TOP = 743;
    public static final float SLOW_DURATION = 1.8f;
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
    // После удаления машины остаются только координаты и возраст короткого взрыва.
    public static class Burst {
        public static final float LIFETIME = 0.24f;
        public final float x, y, radius;
        public float age;

        Burst(Rectangle bounds) {
            x = bounds.x + bounds.width / 2;
            y = Math.min(ROAD_TOP - 5, bounds.y + bounds.height / 2);
            radius = bounds.width * 0.7f;
        }
    }
    public final Array<Burst> bursts = new Array<>();
    private final Rectangle reservedLane = new Rectangle();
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
    private int freezeTrucksRemaining;
    private float freezeTruckTimer;
    private int bossesDefeated;
    private float districtStart;
    private int nextBossScore = BOSS_INTERVAL;

    public void update(float delta, int moveX, boolean shooting) {
        update(delta, moveX, shooting, false, false);
    }

    // Сначала обрабатывает попадания игрока, затем даёт выжившим врагам сделать ход.
    public void update(float delta, int moveX, boolean shooting, boolean empPressed, boolean ramPressed) {
        if (hp == 0) return;
        for (int i = bursts.size - 1; i >= 0; i--) {
            Burst burst = bursts.get(i);
            burst.age += delta;
            if (burst.age >= Burst.LIFETIME) bursts.removeIndex(i);
        }
        distance += ROAD_SPEED * delta;
        damageTimer = Math.max(0, damageTimer - delta);
        healTime = Math.max(0, healTime - delta);
        updateAbilities(delta, empPressed, ramPressed);
        updatePlayer(delta, moveX, shooting);
        updateSpawning(delta);
        updateBullets(delta);
        if (hp == 0) return;
        updateEnemies(delta);
        if (hp > 0) updatePothole(delta);
    }

    private void updateEnemies(float delta) {
        // После каждого босса рядовые враги ускоряются на 20% от начальной скорости.
        float strength = 1f + 0.2f * bossesDefeated;
        for (int i = enemies.size - 1; i >= 0; i--) {
            Enemy enemy = enemies.get(i);
            if (isRamming() && resolvePlayerContact(i, enemy)) continue;
            float previousX = enemy.bounds.x;
            float previousY = enemy.bounds.y;
            boolean clear = enemy.type != Type.BOSS_ARMORED || enemy.reservesLane() || laneIsClear(enemy);
            boolean canAttack = enemy.updateMovement(delta, strength, player, ROAD_LEFT, ROAD_RIGHT, clear);
            if (canAttack) keepClearOfTraffic(enemy, previousX, previousY, delta);
            if (enemy.bounds.y + enemy.bounds.height < 0) {
                enemies.removeIndex(i);
                continue;
            }
            if (resolvePlayerContact(i, enemy)) continue;
            if (hp == 0) return;
            if (canAttack) enemy.updateAttacks(delta, strength, player, bullets, ROAD_LEFT, ROAD_RIGHT, ROAD_TOP);
        }
    }

    // На время предупреждения, рывка и возврата другие машины объезжают весь коридор.
    private Rectangle lane(Enemy bane) {
        return reservedLane.set(bane.bounds.x, PLAYER_START_Y, bane.bounds.width,
                Enemy.BOSS_Y + bane.bounds.height - PLAYER_START_Y);
    }

    private boolean laneIsClear(Enemy bane) {
        Rectangle area = lane(bane);
        for (Enemy other : enemies) {
            if (other != bane && area.overlaps(other.bounds)) return false;
        }
        return true;
    }

    // Проверяем весь путь по каждой оси, чтобы машины тормозили у соседей и могли разъехаться.
    private void keepClearOfTraffic(Enemy enemy, float previousX, float previousY, float delta) {
        Rectangle bounds = enemy.bounds;
        // Ограничиваем догоняющее движение после того, как освободилась траектория.
        float targetX = previousX + MathUtils.clamp(bounds.x - previousX, -190 * delta, 190 * delta);
        float maxLongitudinalStep = (enemy.type == Type.BOSS_ARMORED ? 950 : 360) * delta;
        float targetY = previousY + MathUtils.clamp(bounds.y - previousY, -maxLongitudinalStep, maxLongitudinalStep);
        for (Enemy other : enemies) {
            if (other == enemy) continue;
            Rectangle neighbor = other.reservesLane() ? lane(other) : other.bounds;
            if (previousY >= neighbor.y + neighbor.height || previousY + bounds.height <= neighbor.y) continue;
            targetX = limitTravel(previousX, targetX, bounds.width, neighbor.x, neighbor.width);
        }
        bounds.x = targetX;

        for (Enemy other : enemies) {
            if (other == enemy) continue;
            Rectangle neighbor = other.reservesLane() ? lane(other) : other.bounds;
            if (bounds.x >= neighbor.x + neighbor.width || bounds.x + bounds.width <= neighbor.x) continue;
            targetY = limitTravel(previousY, targetY, bounds.height, neighbor.y, neighbor.height);
        }
        bounds.y = targetY;
    }

    private float limitTravel(float previous, float target, float size, float neighbor, float neighborSize) {
        if (target > previous && previous + size <= neighbor) {
            return Math.min(target, Math.max(previous, neighbor - size - 2));
        }
        if (target < previous && previous >= neighbor + neighborSize) {
            return Math.max(target, Math.min(previous, neighbor + neighborSize + 2));
        }
        return target;
    }

    // Возвращает true, если таран уничтожил врага и убрал его из списка.
    private boolean resolvePlayerContact(int index, Enemy enemy) {
        if (!player.overlaps(enemy.bounds)) return false;
        if (!isRamming()) {
            damagePlayer();
            return false;
        }
        if (ramHits.contains(enemy, true)) return false;
        ramHits.add(enemy);
        if (!enemy.takeDamage(12)) return false;
        destroyEnemy(index);
        return true;
    }

    private void updatePlayer(float delta, int moveX, boolean shooting) {
        float speed = !isRamming() && freezeTime > 0 ? 105 : 300;
        player.x = MathUtils.clamp(player.x + moveX * speed * delta, ROAD_LEFT, ROAD_RIGHT - player.width);

        // Переносим остаток времени только при непрерывной стрельбе.
        if (shotTimer > 0) shotTimer -= delta;
        if (!shooting) shotTimer = Math.max(0, shotTimer);
        if (shooting && shotTimer <= 0) {
            bullets.add(new Bullet(Bullet.Type.PLAYER_SHOT, player.x + player.width / 2, player.y + player.height, 8, 8, 0, 550));
            shotTimer += PLAYER_SHOT_INTERVAL;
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
            ramTime -= delta;
            if (ramTime <= MathUtils.FLOAT_ROUNDING_ERROR) ramTime = 0;
            // Косинус даёт одинаковый разгон и торможение на обоих участках.
            float progress = 1 - ramTime / RAM_DURATION;
            float reach = (1 - MathUtils.cosDeg(360 * progress)) / 2;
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
        if (boss != null) {
            if (boss.type == Type.BOSS_ROLLER) updateFreezeReinforcements(delta);
            return;
        }
        if (getScore() >= nextBossScore) {
            Type bossType = BOSSES[bossesDefeated % BOSSES.length];
            int spawnX = findOpenEntry(bossType, (WIDTH - bossType.width) / 2);
            if (spawnX < 0) return;
            boss = new Enemy(bossType, spawnX, HEIGHT);
            enemies.add(boss);
            if (bossType == Type.BOSS_ROLLER) {
                freezeTrucksRemaining = Math.max(0, FREEZE_TRUCK_LIMIT - countEnemies(Type.SMUGGLER));
                freezeTruckTimer = 0.8f;
            }
            soundCues.add(Cue.BOSS);
            return;
        }

        spawnTimer -= delta;
        // Оставляем место для босса, чтобы его появление не убирало живого врага.
        if (spawnTimer > 0 || enemies.size >= MAX_ENEMIES - 1) return;
        spawnTimer = MathUtils.random(1.1f, 1.9f);
        Type type = chooseRoadEnemy();
        int x = MathUtils.random(ROAD_LEFT, ROAD_RIGHT - type.width);
        if (isEntryClear(type, x)) enemies.add(new Enemy(type, x, HEIGHT));
    }

    private void updateFreezeReinforcements(float delta) {
        if (freezeTrucksRemaining == 0) return;
        freezeTruckTimer -= delta;
        if (freezeTruckTimer > 0 || enemies.size >= MAX_ENEMIES) return;
        Type type = Type.SMUGGLER;
        int preferredX = freezeTrucksRemaining == FREEZE_TRUCK_LIMIT ? ROAD_LEFT + 24 : ROAD_RIGHT - type.width - 24;
        int spawnX = findOpenEntry(type, preferredX);
        if (spawnX < 0) return;
        enemies.add(new Enemy(type, spawnX, HEIGHT));
        freezeTrucksRemaining--;
        freezeTruckTimer = 1.8f;
    }

    // Выбираем свободный въезд как можно ближе к желаемой полосе.
    private int findOpenEntry(Type type, int preferredX) {
        int rightmost = ROAD_RIGHT - type.width;
        for (int offset = 0; preferredX - offset >= ROAD_LEFT || preferredX + offset <= rightmost; offset++) {
            if (preferredX - offset >= ROAD_LEFT && isEntryClear(type, preferredX - offset)) return preferredX - offset;
            if (offset > 0 && preferredX + offset <= rightmost && isEntryClear(type, preferredX + offset)) {
                return preferredX + offset;
            }
        }
        return -1;
    }

    private boolean isEntryClear(Type type, int x) {
        for (Enemy enemy : enemies) {
            if (enemy.bounds.y + enemy.bounds.height > HEIGHT - 8
                    && x < enemy.bounds.x + enemy.bounds.width + 8 && x + type.width + 8 > enemy.bounds.x) return false;
        }
        return true;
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
                else if (bullet.getAge() >= 0.85f && b.overlaps(player) && !isRamming()) freezeTime = SLOW_DURATION;
                continue;
            }
            boolean broken = bullet.type == Bullet.Type.BARREL && bullet.getBarrelHp() == 0;
            if (broken || b.y >= ROAD_TOP || b.y + b.height < 0 || b.x + b.width < ROAD_LEFT || b.x > ROAD_RIGHT) {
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
            if (bullet.y < ROAD_TOP && enemy.bounds.y < ROAD_TOP && bullet.overlaps(enemy.bounds)) {
                if (enemy.takeHit()) destroyEnemy(i);
                return true;
            }
        }
        return false;
    }

    // Любой способ уничтожения даёт одинаковую награду и продвигает цикл боссов.
    private void destroyEnemy(int index) {
        Enemy enemy = enemies.removeIndex(index);
        bursts.add(new Burst(enemy.bounds));
        killPoints += enemy.type.points;
        soundCues.add(Cue.DESTROY);
        if (enemy == boss) {
            bossesDefeated++;
            districtStart = distance;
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
    public int getBossesDefeated() { return bossesDefeated; }
    public float getDistrictDistance() { return distance - districtStart; }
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
    public float getSlowTime() { return freezeTime; }
    public float getHealTime() { return healTime; }
    public boolean isFrozen() { return freezeTime > 0; }
}
