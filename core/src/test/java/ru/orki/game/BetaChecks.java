package ru.orki.game;

import com.badlogic.gdx.math.MathUtils;
import com.badlogic.gdx.math.Rectangle;
import com.badlogic.gdx.utils.Array;
import ru.orki.game.entities.Bullet;
import ru.orki.game.entities.Enemy;
import ru.orki.game.systems.GameRun;

import java.util.EnumSet;

public final class BetaChecks {
    private static final float STEP = 1f / 60;

    public static void main(String[] args) {
        MathUtils.random.setSeed(81072);
        bossRotation();
        abilities();
        enemyAttacks();
        enemyStaysOnRoad();
        bossTelegraphs();
        freezeAndGameOver();
        System.out.println("Beta checks passed: generation, caps, boss rotation, enemy attacks, EMP, ram, freeze, game over.");
    }

    private static void bossRotation() {
        GameRun run = new GameRun();
        // Здесь проверяем генерацию и счёт, а столкновения проверяем отдельно.
        run.player.y = -200;
        Enemy.Type[] order = {Enemy.Type.BOSS_VAN, Enemy.Type.BOSS_ARMORED, Enemy.Type.BOSS_ROLLER, Enemy.Type.BOSS_VAN};
        for (int victoryCount = 0; victoryCount < order.length; victoryCount++) {
            Enemy.Type expected = order[victoryCount];
            EnumSet<Enemy.Type> regulars = EnumSet.noneOf(Enemy.Type.class);
            EnumSet<Enemy.Type> unlocked = EnumSet.of(Enemy.Type.MOTORCYCLE, Enemy.Type.PICKUP);
            if (victoryCount >= 1) unlocked.add(Enemy.Type.ARMORED_VAN);
            if (victoryCount >= 2) unlocked.add(Enemy.Type.SMUGGLER);
            for (int i = 0; i < 13_000 && run.getBoss() == null; i++) {
                run.bullets.clear();
                run.soundCues.clear();
                if (run.getPothole() != null) run.getPothole().x = GameRun.ROAD_LEFT + 24;
                // Сохраняем естественную генерацию и периодически освобождаем одно место.
                if (i % 200 == 199 && run.enemies.notEmpty()) run.enemies.pop();
                run.update(STEP, 0, false, false, false);
                require(run.enemies.size <= GameRun.MAX_ENEMIES, "enemy cap");
                for (Enemy enemy : run.enemies) if (!enemy.type.isBoss()) regulars.add(enemy.type);
            }
            Enemy boss = run.getBoss();
            require(boss != null && boss.type == expected, "boss order " + expected);
            require(regulars.equals(unlocked), "stage roster " + unlocked + " vs " + regulars);
            run.enemies.clear();
            run.enemies.add(boss);
            run.bullets.clear();
            run.player.y = 95;
            run.bullets.add(projectile(Bullet.Type.ENEMY_SHOT, run.player.x + 16, run.player.y + 24));
            run.update(0, 0, false, false, false);
            require(run.getHp() == GameRun.MAX_HP - 1, "damage before boss reward");
            run.player.y = -200;
            for (int i = 0; i < boss.type.maxHp; i++) {
                run.bullets.add(projectile(Bullet.Type.PLAYER_SHOT, boss.bounds.x + 10, boss.bounds.y + 10));
                run.update(0, 0, false, false, false);
            }
            require(run.getBoss() == null, "destroy boss");
            require(run.getHp() == GameRun.MAX_HP, "boss victory heals up to cap");
            require(run.getNextBossScore() == run.getScore() + GameRun.BOSS_INTERVAL, "next threshold");
        }
    }

    private static void abilities() {
        GameRun run = new GameRun();
        Enemy target = new Enemy(Enemy.Type.ARMORED_VAN, 224, 370);
        run.enemies.add(target);
        run.bullets.add(projectile(Bullet.Type.ENEMY_SHOT, 240, 450));
        run.bullets.add(projectile(Bullet.Type.PLAYER_SHOT, 180, 400));
        run.update(STEP, 0, false, true, false);
        require(target.isDisabled() && target.bounds.y == 370, "EMP disables movement");
        require(run.bullets.size == 1 && run.bullets.first().type == Bullet.Type.PLAYER_SHOT, "EMP filters shots");
        float remaining = run.getEmpCooldown();
        run.update(STEP, 0, false, true, false);
        require(run.getEmpCooldown() < remaining, "EMP cannot restart on cooldown");

        run.bullets.add(projectile(Bullet.Type.ENEMY_SHOT, 240, 124));
        run.update(STEP, 0, false, false, true);
        require(run.getHp() == GameRun.MAX_HP && run.player.y > 80, "ram shield and forward movement");
        for (int i = 0; i < 78; i++) run.update(STEP, 0, false, false, false);
        require(!run.enemies.contains(target, true) && run.getScore() >= target.type.points, "ram destroys and rewards");
        require(!run.isRamming() && run.player.y == 80 && run.getRamCooldown() > 0, "ram ends and cools down");
    }

    private static void enemyAttacks() {
        Rectangle player = new Rectangle(70, 80, 32, 48);
        for (Enemy.Type type : EnumSet.of(Enemy.Type.SMUGGLER, Enemy.Type.BOSS_VAN, Enemy.Type.BOSS_ARMORED, Enemy.Type.BOSS_ROLLER)) {
            Enemy enemy = new Enemy(type, 200, 580);
            Array<Bullet> attacks = new Array<>();
            for (int i = 0; i < 220; i++) {
                enemy.update(STEP, 1, player, attacks, 60, 420, 800);
                for (Bullet attack : attacks) attack.move(STEP);
            }
            require(switch (type) {
                case SMUGGLER -> hasAttack(attacks, Bullet.Type.SPIKES) && !hasAttack(attacks, Bullet.Type.BARREL);
                case BOSS_VAN -> hasAttack(attacks, Bullet.Type.ROCKET);
                case BOSS_ARMORED -> attacks.size >= 5;
                case BOSS_ROLLER -> hasAttack(attacks, Bullet.Type.ICE_BEAM) && hasAttack(attacks, Bullet.Type.ICE_SHARD);
                default -> false;
            }, "attack for " + type);
        }
    }

    private static void enemyStaysOnRoad() {
        Rectangle player = new Rectangle(70, 80, 32, 48);
        for (Enemy.Type type : EnumSet.of(Enemy.Type.MOTORCYCLE, Enemy.Type.PICKUP,
                Enemy.Type.ARMORED_VAN, Enemy.Type.SMUGGLER)) {
            Enemy enemy = new Enemy(type, 200, 800);
            Array<Bullet> attacks = new Array<>();
            int duration = type == Enemy.Type.MOTORCYCLE ? 60 : 8;
            for (int i = 0; i < duration * 60; i++) enemy.update(STEP, 1, player, attacks, 60, 420, 800);
            require(enemy.bounds.y >= 430 && enemy.bounds.y + enemy.bounds.height <= 800, "retention " + type);
            require(!hasAttack(attacks, Bullet.Type.BARREL), "no regular enemy barrels");
        }
    }

    private static void bossTelegraphs() {
        Rectangle player = new Rectangle(70, 80, 32, 48);
        Enemy bane = new Enemy(Enemy.Type.BOSS_ARMORED, 200, 610);
        Array<Bullet> attacks = new Array<>();
        int warnings = 0;
        float bottom = 610;
        for (int i = 0; i < 440; i++) {
            float previousX = bane.bounds.x;
            bane.update(STEP, 1, player, attacks, 60, 420, 800);
            if (bane.isWarningOfRam()) {
                warnings++;
                require(bane.bounds.x == previousX && bane.bounds.y == 610, "stable warning lane");
            }
            bottom = Math.min(bottom, bane.bounds.y);
        }
        require(warnings >= 71 && bottom < 100, "Bane warns for 1.2 s then charges");

        Enemy freeze = new Enemy(Enemy.Type.BOSS_ROLLER, 200, 610);
        attacks.clear();
        int stopped = 0;
        for (int i = 0; i < 200; i++) {
            float x = freeze.bounds.x;
            float y = freeze.bounds.y;
            boolean casting = freeze.isCastingIceBeam();
            freeze.update(STEP, 1, player, attacks, 60, 420, 800);
            if (casting) {
                stopped++;
                require(freeze.bounds.x == x && freeze.bounds.y == y, "Freeze stands still during cast");
            }
            for (Bullet attack : attacks) attack.move(STEP);
        }
        require(stopped >= 82, "Freeze stops through warning and beam");
    }

    private static void freezeAndGameOver() {
        GameRun run = new GameRun();
        Bullet beam = new Bullet(Bullet.Type.ICE_BEAM, 240, 310, 92, 620, 0, 0);
        run.bullets.add(beam);
        for (int i = 0; i < 48; i++) run.update(STEP, 0, false, false, false);
        require(!run.isFrozen(), "warning phase");
        for (int i = 0; i < 8; i++) run.update(STEP, 0, false, false, false);
        require(run.isFrozen() && run.getHp() == GameRun.MAX_HP, "beam slows without damage");
        float x = run.player.x;
        run.update(STEP, 1, false, false, false);
        require(Math.abs(run.player.x - x - 105 * STEP) < 0.01f, "slow movement");
        for (int hit = 0; hit < GameRun.MAX_HP; hit++) {
            for (int frame = 0; frame < 50; frame++) {
                run.enemies.clear();
                run.bullets.clear();
                if (run.getPothole() != null) run.getPothole().x = GameRun.ROAD_LEFT + 24;
                run.update(STEP, 0, false, false, false);
            }
            run.bullets.add(projectile(Bullet.Type.ENEMY_SHOT, run.player.x + 16, 104));
            run.update(STEP, 0, false, false, false);
        }
        require(run.getHp() == 0, "game over");
        int score = run.getScore();
        run.update(0.05f, 0, true, true, true);
        require(run.getScore() == score && !run.isRamming(), "defeat freezes gameplay");
    }

    private static boolean hasAttack(Array<Bullet> attacks, Bullet.Type type) {
        for (Bullet attack : attacks) if (attack.type == type) return true;
        return false;
    }

    private static Bullet projectile(Bullet.Type type, float x, float y) {
        return new Bullet(type, x, y, 8, 8, 0, 0);
    }

    private static void require(boolean passed, String scenario) {
        if (!passed) throw new AssertionError(scenario);
    }
}

