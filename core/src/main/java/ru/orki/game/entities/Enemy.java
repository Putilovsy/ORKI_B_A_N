package ru.orki.game.entities;

import com.badlogic.gdx.math.MathUtils;
import com.badlogic.gdx.math.Rectangle;
import com.badlogic.gdx.math.Vector2;
import com.badlogic.gdx.utils.Array;

public class Enemy {
    public static final float BOSS_Y = 610;
    public static final float BANE_WARNING = 1.2f;
    private static final float BANE_PATROL = 4f, BANE_OUTBOUND = 0.62f, BANE_RETURN = 0.95f;
    public static final float ICE_BEAM_DURATION = 1.4f;

    public enum Type {
        MOTORCYCLE(26, 52, 1, 25),
        PICKUP(38, 60, 3, 60),
        ARMORED_VAN(46, 70, 6, 105),
        SMUGGLER(58, 84, 10, 145),
        BOSS_VAN(68, 86, 50, 200),
        BOSS_ARMORED(78, 90, 80, 320),
        BOSS_ROLLER(85, 92, 60, 260);

        public final int width, height, maxHp, points;

        Type(int width, int height, int maxHp, int points) {
            this.width = width;
            this.height = height;
            this.maxHp = maxHp;
            this.points = points;
        }

        public boolean isBoss() {
            return this == BOSS_VAN || this == BOSS_ARMORED || this == BOSS_ROLLER;
        }
    }

    public final Type type;
    public final Rectangle bounds;
    private int hp;
    private float shotTimer = 0.6f;
    private static final float PICKUP_RETREAT = 12f;
    private float age;
    private int horizontalDirection = 1;
    private final Vector2 target;
    private final Vector2 start = new Vector2();
    private float maneuverTime;
    private float maneuverDuration;
    private float barrelTimer;
    private float empStun;
    private float chargePhase;
    private float hitFlash;

    public boolean isFlashing() { return hitFlash > 0; }

    public boolean reservesLane() {
        return type == Type.BOSS_ARMORED && chargePhase >= BANE_PATROL;
    }
    private boolean iceSalvoNext;
    private Bullet iceBeam;

    public Enemy(Type type, float x, float y) {
        this.type = type;
        bounds = new Rectangle(x, y, type.width, type.height);
        target = new Vector2(x, y);
        hp = type.maxHp;
    }

    public int getHp() {
        return hp;
    }

    public boolean isDisabled() { return empStun > 0; }
    public boolean isWarningOfRam() {
        return type == Type.BOSS_ARMORED && chargePhase >= BANE_PATROL && chargePhase < BANE_PATROL + BANE_WARNING;
    }

    public boolean isCastingIceBeam() {
        return iceBeam != null && iceBeam.getAge() < ICE_BEAM_DURATION;
    }

    // Джокер и Бэйн быстрее восстанавливаются после ЭМИ.
    public void disableByEmp() {
        empStun = type == Type.BOSS_VAN || type == Type.BOSS_ARMORED ? 0.6f : 2.4f;
        iceBeam = null;
    }

    public boolean takeHit() {
        return takeDamage(1);
    }

    public boolean takeDamage(int damage) {
        hp = Math.max(0, hp - damage);
        if (damage > 0) hitFlash = 0.08f;
        if (hp == 0 && iceBeam != null) iceBeam.expireIceBeam();
        return hp == 0;
    }

    // Возвращает готовность действовать в этом кадре после проверки ЭМИ.
    public boolean updateMovement(float delta, float strength, Rectangle player, float roadLeft, float roadRight) {
        return updateMovement(delta, strength, player, roadLeft, roadRight, true);
    }

    public boolean updateMovement(float delta, float strength, Rectangle player, float roadLeft, float roadRight,
                                  boolean laneClear) {
        hitFlash = Math.max(0, hitFlash - delta);
        if (empStun > 0) {
            empStun -= delta;
            return false;
        }
        age += delta;
        switch (type) {
            case MOTORCYCLE -> patrol(delta, strength, roadLeft, roadRight, 430, 630);
            case PICKUP -> {
                patrol(delta, strength, roadLeft, roadRight, 470, 600);
                float escape = Math.max(0, age - PICKUP_RETREAT);
                float offset = escape < 2 ? 45 * escape * escape : 180 * (escape - 1);
                bounds.y -= offset * strength;
            }
            case ARMORED_VAN -> {
                patrol(delta, strength, roadLeft, roadRight, 500, 610);
                // Боковой таран начинается после короткого сближения.
                float chaseTime = Math.max(0, age - 9);
                bounds.y -= 55 * chaseTime * chaseTime * strength;
                float charge = MathUtils.clamp((chaseTime - 2.1f) / 0.7f, 0, 1);
                bounds.x = MathUtils.clamp(MathUtils.lerp(bounds.x, player.x, charge),
                        roadLeft, roadRight - bounds.width);
            }
            case SMUGGLER -> {
                patrol(delta, strength, roadLeft, roadRight, 500, 610);
                bounds.y -= Math.max(0, age - 14) * 95 * strength;
            }
            case BOSS_VAN, BOSS_ARMORED, BOSS_ROLLER -> {
                if (!isCastingIceBeam()) bounds.y = Math.max(BOSS_Y, bounds.y - delta * 110);
                boolean canPatrol = !isCastingIceBeam();
                if (type == Type.BOSS_ARMORED && bounds.y <= BOSS_Y) {
                    // Сначала показываем полосу угрозы, затем таран идёт строго по ней.
                    // При занятой полосе продолжаем патруль и повторяем проверку на следующем кадре.
                    if (!reservesLane() && chargePhase + delta >= BANE_PATROL && !laneClear) {
                        chargePhase = BANE_PATROL - MathUtils.FLOAT_ROUNDING_ERROR;
                    } else {
                        chargePhase = (chargePhase + delta) % (BANE_PATROL + BANE_WARNING + BANE_OUTBOUND + BANE_RETURN);
                    }
                    canPatrol = chargePhase < BANE_PATROL;
                }
                float speed = switch (type) {
                    case BOSS_ARMORED -> 62;
                    case BOSS_ROLLER -> 53;
                    default -> 90;
                };
                if (canPatrol) bounds.x += horizontalDirection * speed * delta;
                if (type == Type.BOSS_ARMORED) {
                    float charge = chargePhase - BANE_PATROL - BANE_WARNING;
                    if (charge > 0) {
                        float reach = charge <= BANE_OUTBOUND ? charge / BANE_OUTBOUND
                                : 1 - (charge - BANE_OUTBOUND) / BANE_RETURN;
                        bounds.y = BOSS_Y - 530 * reach;
                    }
                }
                if (bounds.x <= roadLeft || bounds.x + bounds.width >= roadRight) {
                    bounds.x = Math.max(roadLeft, Math.min(bounds.x, roadRight - bounds.width));
                    horizontalDirection = -horizontalDirection;
                }
            }
        }
        return true;
    }

    // Выстрелы создаются после проверки попаданий и столкновений.
    public void updateAttacks(float delta, float strength, Rectangle player, Array<Bullet> bullets,
                              float roadLeft, float roadRight, float roadTop) {
        // Начав отъезд, пикап больше не стреляет, даже если его задержала другая машина.
        if (type == Type.PICKUP && age >= PICKUP_RETREAT) return;
        boolean onRoad = bounds.y + bounds.height / 2 <= roadTop && bounds.y > 0;
        if (!type.isBoss() || onRoad) shotTimer -= delta;
        if (onRoad) {
            if (type == Type.BOSS_VAN) {
                barrelTimer -= delta;
                if (barrelTimer <= 0) {
                    bullets.add(new Bullet(Bullet.Type.BARREL, bounds.x + bounds.width / 2, bounds.y, 25, 38, 0, -265));
                    barrelTimer += 2.2f;
                }
            }
            // Бэйн стреляет только на патруле. Подготовка, рывок и возврат занимают всю машину.
            boolean baneBusyRamming = reservesLane();
            if (shotTimer <= 0 && !baneBusyRamming && !isCastingIceBeam()) {
                fire(player, bullets, strength, roadLeft, roadRight);
            }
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

    private void fire(Rectangle player, Array<Bullet> bullets, float strength, float roadLeft, float roadRight) {
        float x = bounds.x + bounds.width / 2;
        float y = bounds.y;
        switch (type) {
            case MOTORCYCLE -> {
                bullets.add(new Bullet(Bullet.Type.ENEMY_SHOT, x, y, 7, 7, 0, -320));
                shotTimer = 1.8f / strength;
            }
            case PICKUP -> {
                Vector2 aim = new Vector2(player.x + player.width / 2 - x, player.y + player.height / 2 - y);
                aim.nor().scl(235);
                bullets.add(new Bullet(Bullet.Type.ENEMY_SHOT, x, y, 9, 9, aim.x, aim.y));
                shotTimer = 1.35f / strength;
            }
            case BOSS_VAN -> {
                bullets.add(new Bullet(Bullet.Type.ROCKET, x, y, 10, 20, 0, -235));
                shotTimer = 1.35f;
            }
            case ARMORED_VAN -> shotTimer = 1;
            case SMUGGLER -> {
                bullets.add(new Bullet(Bullet.Type.SPIKES, x, y, 28, 29 * 0.7f, 0, -180));
                shotTimer = 1.65f / strength;
            }
            case BOSS_ARMORED -> {
                for (int lane = -2; lane <= 2; lane++) {
                    bullets.add(new Bullet(Bullet.Type.ENEMY_SHOT, x + lane * 10, y, 8, 14, lane * 62, -305));
                }
                shotTimer = 1.55f;
            }
            case BOSS_ROLLER -> {
                if (iceSalvoNext) {
                    for (int spread = -1; spread <= 1; spread++) {
                        bullets.add(new Bullet(Bullet.Type.ICE_SHARD, x + spread * 17, y, 12, 21, spread * 73, -315));
                    }
                    shotTimer = 1.4f;
                } else {
                    float beamCenter = MathUtils.clamp(x, roadLeft + 46, roadRight - 46);
                    iceBeam = new Bullet(Bullet.Type.ICE_BEAM, beamCenter, y / 2, 92, y, 0, 0);
                    bullets.add(iceBeam);
                    shotTimer = 2.1f;
                }
                iceSalvoNext = !iceSalvoNext;
            }
        }
    }
}
